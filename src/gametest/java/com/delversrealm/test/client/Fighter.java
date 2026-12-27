package com.delversrealm.test.client;

import com.delversrealm.dungeon.ClockCannon;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.dungeon.VoidCannon;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.VoidBlade;
import com.delversrealm.enemy.VoidBoulder;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidLord;
import com.delversrealm.enemy.VoidMark;
import com.delversrealm.enemy.VoidPart;
import com.delversrealm.enemy.VoidShade;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.enemy.VoidTrack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Plays against the Void King: looks at what he does and at the marks on the floor, tries many ways to run in its head, and takes the best.
 * It only ever says which keys to press and where to look; everything that happens to the player is up to the game.
 */
final class Fighter {
	/** What to do in the next tick. {@code way} is where to run, in degrees, or NaN. */
	record Order(double way, boolean sprint, boolean jump, float yaw, float pitch, boolean attack, int press, boolean use, boolean hold, boolean sneak, int slot, String why) {}

	/** What the client knows about its player. */
	record Me(Vec3 at, Vec3 speed, boolean ground, float yaw, float pitch, int slot, float above) {
		/** While he stares the player is seen from behind, and the keys mean the directions on the screen: that is the way to the top of it. */
		boolean up() {
			return !Float.isNaN(above);
		}
	}

	static final int AXE = 0;
	static final int TWIN = 1;
	static final int POTIONS = 2;
	static final int POTIONS_TO = 6;
	static final int APPLE = 7;
	static final int FOOD = 8;
	static final int SKILL = 1;
	static final int SECOND = 2;
	static final int THIRD = 3;

	private static final int FAR = 40;
	private static final int[] FOR = {3, 6, 10, 15, 22, 40};

	private interface Danger {
		/** How deep in it one is at that place so many ticks from now; less than 0 is that far away from it. */
		double depth(int t, double x, double z);

		default double weight() {
			return 1.0;
		}
	}

	private record Wave(Vec3 at, double now, double step, double to) {
		/** Ticks until it gets to somebody so far away; negative when it has passed. */
		double comes(double x, double z, double t) {
			double r = now + step * t;
			double away = Math.hypot(x - at.x, z - at.z);
			return away > to + 0.5 ? 1000.0 : (away - 0.4 - r) / step;
		}
	}

	private ServerLevel level;
	private Hollow hollow;
	private Vec3 zero;
	private double floor;
	private final List<Danger> dangers = new ArrayList<>();
	private final List<Wave> waves = new ArrayList<>();
	private final Map<Long, Integer> blocks = new HashMap<>();
	private double lastWay = Double.NaN;
	private int eating;
	private int eats;
	private int throwing;
	private int beamSide = 1;
	private float lastSpin;
	private float spins;
	private int fired = -1;
	private int firedAt = -100;
	private int now;
	private boolean narrow;
	private boolean pit;
	private double fast = 1.0;

	private static double wrap(double d) {
		return Mth.wrapDegrees(d);
	}

	private static double yawTo(Vec3 from, Vec3 to) {
		return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	private static double off(double x, double z, Vec3 a, Vec3 b) {
		double wx = b.x - a.x;
		double wz = b.z - a.z;
		double l = wx * wx + wz * wz;
		double t = l < 1.0e-6 ? 0.0 : Math.clamp(((x - a.x) * wx + (z - a.z) * wz) / l, 0.0, 1.0);
		return Math.hypot(x - a.x - wx * t, z - a.z - wz * t);
	}

	// ---------------------------------------------------------------- what is coming

	private void add(double from, double to, double weight, DepthAt depth) {
		dangers.add(new Danger() {
			@Override
			public double depth(int t, double x, double z) {
				return t < from - 1.0 || t > to + 1.0 ? -100.0 : depth.at(t, x, z);
			}

			@Override
			public double weight() {
				return weight;
			}
		});
	}

	private interface DepthAt {
		double at(int t, double x, double z);
	}

	private void look(MinecraftServer s, ServerPlayer p, VoidGiant giant, VoidTitan titan, VoidLord lord) {
		dangers.clear();
		waves.clear();
		blocks.clear();
		AABB all = hollow.bounds();
		List<VoidMark> marks = level.getEntitiesOfClass(VoidMark.class, all, m -> true);
		long bands = marks.stream().filter(m -> m.shape() == VoidMark.Shape.BAND).count();
		for (VoidMark mark : marks) {
			Vec3 at = mark.position();
			double left = -mark.since(0.0f);
			switch (mark.shape()) {
				case CIRCLE -> {
					if (mark.a() < 15.0f && mark.a() > 1.3f && left > -1.5) {
						double r = mark.a() + 0.55;
						add(left, left, 1.0, (t, x, z) -> r - Math.hypot(x - at.x, z - at.z));
					}
				}
				case WAVE -> {
					double step = (mark.b() - mark.a()) / (mark.tickCount - mark.since(0.0f));
					waves.add(new Wave(at, mark.a() + step * mark.tickCount, step, mark.b()));
				}
				case CRACK -> {
					double sin = Math.sin(Math.toRadians(mark.c()));
					double cos = -Math.cos(Math.toRadians(mark.c()));
					double a = mark.a();
					double b = mark.b();
					add(left, left + (b - a) / VoidMark.CRACK_FAST + 1.0, 1.0, (t, x, z) -> {
						double dx = x - at.x;
						double dz = z - at.z;
						double along = dx * sin + dz * cos;
						if (along < a - 1.2 || along > b + 0.7) {
							return -100.0;
						}
						double when = left + (along - a) / VoidMark.CRACK_FAST;
						return Math.abs(t - when) > 2.0 ? -100.0 : VoidMark.CRACK_WIDE + 0.65 - Math.abs(dx * cos - dz * sin);
					});
				}
				case BAND -> {
					if (giant != null && giant.isDoing(Action.PIT_LASER)) {
						boolean two = bands > 1;
						double from = VoidGiant.LASER_FROM - giant.actionTicks();
						boolean second = two && left > from + 8.0;
						double begins = second ? from + 16.0 : from;
						double ends = second || !two ? from + 32.0 : from + 16.0;
						double away = giant.getZ() - at.z;
						double high = VoidGiant.eye(new Vec3(0.0, 0.0, -away), 40.0f).y;
						double near = Math.min(6.5, 1.8 + 2.9 * away / Math.max(4.0, high));
						add(begins, ends, 1.0, (t, x, z) -> z < at.z ? 2.3 - (at.z - z) : near - (z - at.z));
					}
				}
				default -> {}
			}
		}
		for (VoidBoulder rock : level.getEntitiesOfClass(VoidBoulder.class, all, m -> true)) {
			double left = rock.tickCount == 0 ? 30.0 : rock.tickCount / rock.ripe(0.0f) - rock.tickCount;
			Vec3 at = rock.position();
			add(left, left, 1.0, (t, x, z) -> VoidBoulder.RADIUS + 0.65 - Math.hypot(x - at.x, z - at.z));
		}
		if (giant != null && (giant.isDoing(Action.PIT_SWEEP_RIGHT) || giant.isDoing(Action.PIT_SWEEP_LEFT))) {
			boolean right = giant.isDoing(Action.PIT_SWEEP_RIGHT);
			sweep(giant.position(), right ? Action.PIT_SWEEP_RIGHT : Action.PIT_SWEEP_LEFT, right, giant.actionTicks(), 26, 43, VoidGiant.SWEEP_NEAR, 32.0, 88.0, -48.0);
		}
		if (titan != null) {
			if (titan.isDoing(Action.SWEEP_RIGHT) || titan.isDoing(Action.SWEEP_LEFT)) {
				boolean right = titan.isDoing(Action.SWEEP_RIGHT);
				sweep(titan.position(), right ? Action.SWEEP_RIGHT : Action.SWEEP_LEFT, right, titan.actionTicks(), 42, 66, VoidTitan.SWEEP_NEAR, VoidTitan.SWEEP_FAR, 104.0, -66.0);
			}
			boolean aims = titan.isDoing(Action.BEAM_AIM);
			boolean fires = titan.isDoing(Action.BEAM_FIRE);
			int left = VoidTitan.aims(titan.beamWide()) - titan.actionTicks();
			if (fires || aims && left <= VoidTitan.locks(titan.beamWide())) {
				int fire = fires ? titan.actionTicks() : -left;
				VoidTitan.Way way = VoidTitan.way(titan.target());
				Vec3 his = titan.position();
				double wide = titan.beamWide() + 0.75;
				add(2 - fire, 23 - fire, 1.2, (t, x, z) -> {
					double best = -100.0;
					for (int d = -1; d <= 1; d++) {
						int f = t + fire + d;
						if (f > 2 && f <= 22) {
							best = Math.max(best, wide - off(x, z, his.add(way.at(VoidTitan.run(f - 1))), his.add(way.at(VoidTitan.run(f)))));
						}
					}
					return best;
				});
			}
			if (titan.isDoing(Action.KNEEL_RISE)) {
				Vec3 at = titan.position().add(0.0, 0.0, -10.0);
				add(32 - titan.actionTicks(), 32 - titan.actionTicks(), 0.4, (t, x, z) -> 20.5 - Math.hypot(x - at.x, z - at.z));
			}
		}
		if (lord != null) {
			blade(p, lord);
			for (VoidShade shade : level.getEntitiesOfClass(VoidShade.class, all, e -> !e.isStill())) {
				blade(p, shade);
			}
			storm(lord);
		}
	}

	private void sweep(Vec3 his, Action what, boolean right, int ticks, int from, int to, double near, double far, double begins, double ends) {
		int side = right ? 1 : -1;
		double[] angles = new double[to + 2];
		for (int i = from - 1; i <= to; i++) {
			Vec3 palm = VoidTrack.at(what.animation(), right ? "right_palm" : "left_palm", i);
			angles[i] = i < from ? begins : side * Math.toDegrees(Math.atan2(palm.x, -palm.z));
		}
		add(from - ticks, to - ticks, 1.2, (t, x, z) -> {
			double dx = x - his.x;
			double dz = z - his.z;
			double away = Math.hypot(dx, dz);
			double at = side * Math.toDegrees(Math.atan2(dx, -dz));
			boolean there = false;
			for (int d = -1; d <= 1; d++) {
				int i = t + ticks + d;
				there |= i >= from && i <= to && at < angles[i - 1] + 6.0 && at > Math.max(angles[i] - 10.0, ends - 3.0);
			}
			return there ? Math.min(away - near + 0.5, far + 0.5 - away) : -100.0;
		});
	}

	/** What he, or a shape of him, does with his blade. */
	private void blade(ServerPlayer p, VoidBlade he) {
		Vec3 his = he.position();
		int a = he.actionTicks();
		double half = he.getBbWidth() / 2.0 + 0.45;
		Vec3 facing = Vec3.directionFromRotation(0.0f, he.getYRot());
		if (he.isDoing(Action.SLASH)) {
			cut(his, facing, a >= 6, 65.0, 8 - a, 2.8 + half, 0.8);
		} else if (he.isDoing(Action.DELAY_SLASH)) {
			cut(his, facing, a >= 25, 65.0, 29 - a, 3.2 + half + 0.6 * Math.clamp(29 - a, 0, 4), 1.2);
		} else if (he.isDoing(Action.COMBO)) {
			double comes = 0.38 * 4;
			for (int cut = 0; cut < 3; cut++) {
				int at = new int[] {8, 16, 29}[cut];
				int lunges = 0;
				for (int c : new int[] {8, 16, 29}) {
					lunges += c <= at ? Math.clamp(c - a, 0, 4) : 0;
				}
				cut(his, facing, false, 180.0, at - a, (cut == 2 ? 3.4 : 2.8) + half + Math.min(comes * 3, lunges * 0.38), cut == 2 ? 1.0 : 0.7);
			}
		} else if (he.isDoing(Action.BACKSTAB)) {
			cut(his, facing, a >= 6, 40.0, 10 - a, 3.7 + half + 0.32 * Math.clamp(10 - a, 0, 5), 1.1);
		} else if (he.isDoing(Action.VANISH) && a >= 14 && he instanceof VoidLord lord && !lord.isHiding()) {
			cut(his, facing, false, 180.0, 22 - a + 10, 3.7 + half + 1.6, 1.1);
		} else if (he.isDoing(Action.COUNTER_HIT)) {
			cut(his, facing, false, 180.0, 4 - a, 4.0 + half, 1.0);
		} else if (he.isDoing(Action.DASH) && a <= 11) {
			Vec3 way = a >= 2 ? facing : p.position().subtract(his).multiply(1.0, 0.0, 1.0).normalize();
			double far = Math.clamp(p.position().subtract(his).horizontalDistance() + 4.0, 7.0, 14.0);
			Vec3 to = a >= 7 ? his.add(way.scale((11 - a) * 3.5)) : his.add(way.scale(far));
			add(7 - a, 11 - a, 0.9, (t, x, z) -> 1.35 + 0.65 - off(x, z, his, to));
		}
	}

	private void cut(Vec3 his, Vec3 facing, boolean settled, double arc, int when, double reach, double weight) {
		if (when < 0) {
			return;
		}
		add(when, when, weight, (t, x, z) -> {
			double dx = x - his.x;
			double dz = z - his.z;
			double away = Math.hypot(dx, dz);
			if (settled && away > 1.2) {
				double beyond = Math.toDegrees(Math.acos(Math.clamp((dx * facing.x + dz * facing.z) / away, -1.0, 1.0))) - arc - 12.0;
				if (beyond > 0.0) {
					return -Math.toRadians(beyond) * away;
				}
			}
			return reach - away;
		});
	}

	private void storm(VoidLord lord) {
		Vec3 his = lord.position();
		if (!lord.isDoing(Action.STORM_IDLE) || lord.actionTicks() >= 166) {
			spins = 0.0f;
			return;
		}
		float spin = lord.spin(0.0f);
		int a = lord.actionTicks();
		if (a > 2 && Math.abs(wrap(spin - lastSpin)) > 0.01) {
			spins = (float) Math.signum(wrap(spin - lastSpin)) * (a <= 88 ? 1.0f : -1.0f);
		}
		lastSpin = spin;
		boolean angry = lord.isAngry();
		int many = angry ? 3 : 2;
		double[] at = new double[FAR + 3];
		at[0] = spin;
		for (int t = 1; t < at.length; t++) {
			int k = a + t;
			boolean stands = k >= 88 && k < 106;
			boolean burns = k >= 26 && !stands;
			double speed = burns ? Math.min(angry ? 1.75 : 2.1, 0.7 + (k - (k < 88 ? 26 : 106)) * 0.05) : k < 26 ? 0.4 : 0.0;
			at[t] = at[t - 1] + (k < 88 ? spins : -spins) * speed;
		}
		for (int i = 0; i < many; i++) {
			double more = 360.0 * i / many;
			dangers.add((t, x, z) -> {
				int k = a + t;
				if (k < 25 || k >= 88 && k < 105 || k > 167) {
					return -100.0;
				}
				double worst = -100.0;
				for (int d = -1; d <= 1; d++) {
					double angle = Math.toRadians(at[Math.max(0, t + d)] + more);
					double wx = Math.sin(angle);
					double wz = -Math.cos(angle);
					double dx = x - his.x;
					double dz = z - his.z;
					if (dx * wx + dz * wz > 0.0) {
						worst = Math.max(worst, 0.65 + 0.7 - Math.abs(dx * wz - dz * wx));
					}
				}
				return worst;
			});
		}
	}

	// ---------------------------------------------------------------- where one can go

	/** 0 floor, 1 wall, 2 nothing to stand on. */
	private int block(double x, double z) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		return blocks.computeIfAbsent((long) bx << 32 | bz & 0xffffffffL, k -> {
			BlockPos feet = BlockPos.containing(bx, floor + 0.1, bz);
			if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) {
				return 1;
			}
			return level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty() ? 2 : 0;
		});
	}

	private boolean wall(double x, double z) {
		return block(x - 0.3, z - 0.3) == 1 || block(x + 0.3, z - 0.3) == 1 || block(x - 0.3, z + 0.3) == 1 || block(x + 0.3, z + 0.3) == 1;
	}

	private boolean hole(double x, double z) {
		if (pit && Math.abs(x - zero.x) < 14.2 && z - zero.z > 11.0) {
			return true;
		}
		return block(x - 0.3, z - 0.3) == 2 || block(x + 0.3, z - 0.3) == 2 || block(x - 0.3, z + 0.3) == 2 || block(x + 0.3, z + 0.3) == 2;
	}

	private double hits;
	private boolean firstJump;

	/** What it costs to go that way for so long and then stand there. */
	private double cost(Me me, double way, boolean sprint, int until, Vec3 goal, double near, double slow) {
		double x = me.at.x;
		double z = me.at.z;
		double vx = me.speed.x;
		double vz = me.speed.z;
		double wx = Double.isNaN(way) ? 0.0 : -Math.sin(Math.toRadians(way));
		double wz = Double.isNaN(way) ? 0.0 : Math.cos(Math.toRadians(way));
		int turns = sprint && !me.up() ? (int) Math.ceil(Math.max(0.0, Math.abs(wrap(way - me.yaw)) - 60.0) / 24.0) : 0;
		int air = me.ground ? 0 : 5;
		double sum = 0.0;
		double far = 0.0;
		boolean[] hit = new boolean[dangers.size()];
		boolean fell = false;
		firstJump = false;
		hits = 0.0;
		for (int t = 1; t <= FAR; t++) {
			boolean runs = t <= until && !Double.isNaN(way);
			boolean ground = air == 0;
			if (ground) {
				for (Wave wave : waves) {
					double comes = wave.comes(x, z, t - 1);
					if (comes > -1.0 && comes <= 3.0) {
						air = 12;
						firstJump |= t == 1;
						break;
					}
				}
			}
			double push = runs ? (ground ? 0.098 : 0.0196) * fast * slow * (sprint && t > turns ? 1.3 : 1.0) : 0.0;
			vx = vx * (ground ? 0.546 : 0.91) + wx * push;
			vz = vz * (ground ? 0.546 : 0.91) + wz * push;
			if (!wall(x + vx, z)) {
				x += vx;
			} else {
				vx = 0.0;
			}
			if (!wall(x, z + vz)) {
				z += vz;
			} else {
				vz = 0.0;
			}
			air = Math.max(0, air - 1);
			if (!fell && hole(x, z)) {
				fell = true;
				sum += 1500.0;
				hits += 1.0;
			}
			double r = Math.hypot(x - zero.x, z - zero.z);
			if (narrow && r > 18.3) {
				sum += (r - 18.3) * 1.5;
			}
			for (int i = 0; i < hit.length; i++) {
				if (!hit[i]) {
					double depth = dangers.get(i).depth(t, x, z);
					if (depth > 0.0) {
						hit[i] = true;
						hits += dangers.get(i).weight();
						sum += 1000.0 * dangers.get(i).weight() * (1.15 - 0.4 * t / FAR);
					} else if (depth > -0.4) {
						sum += 25.0 * (depth + 0.4);
					}
				}
			}
			for (Wave wave : waves) {
				double comes = wave.comes(x, z, t);
				if (air == 0 && comes <= 0.0 && comes > -(0.8 + wave.step) / wave.step) {
					sum += 60.0;
					hits += 0.05;
				}
			}
			far = goal == null ? 0.0 : Math.max(0.0, Math.hypot(x - goal.x, z - goal.z) - near);
			sum += far * 0.35;
		}
		return sum + far * 5.0;
	}

	private record Way(double way, boolean sprint, double cost, double hits, boolean jump) {}

	private Way best(Me me, Vec3 goal, double near, double slow, double looks) {
		double cost = cost(me, Double.NaN, false, 0, goal, near, slow);
		Way best = new Way(Double.NaN, false, cost, hits, firstJump);
		double straight = me.up() ? me.above : goal == null ? 0.0 : yawTo(me.at, goal);
		int ways = me.up() ? 8 : 24;
		for (int i = 0; i < ways; i++) {
			double way = straight + i * 360.0 / ways;
			for (int s = me.up() ? 1 : 0; s < (slow < 1.0 ? 1 : 2); s++) {
				for (int until : FOR) {
					double c = cost(me, way, s == 1, until, goal, near, slow) + 0.6 + (Double.isNaN(lastWay) ? 0.0 : Math.min(3.0, Math.abs(wrap(way - lastWay)) * 0.03))
							+ (s == 1 && !Double.isNaN(looks) ? Math.max(0.0, Math.abs(wrap(way - looks)) - 50.0) * 0.05 : 0.0);
					if (c < best.cost) {
						best = new Way(way, s == 1, c, hits, firstJump);
					}
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- what to do

	private Vec3 at(double x, double z) {
		return new Vec3(zero.x + x, floor, zero.z + z);
	}

	private static VoidPart nearest(List<VoidPart> parts, java.util.function.Predicate<VoidPart> which, Vec3 to, double floor) {
		return parts.stream().filter(which).filter(p -> p.getY() < floor + 2.5)
				.min(Comparator.comparingDouble(p -> p.position().subtract(to).horizontalDistance() - p.getBbWidth() / 2.0)).orElse(null);
	}

	Order decide(MinecraftServer s, Me me) {
		now++;
		ServerPlayer p = s.getPlayerList().getPlayers().get(0);
		level = p.level();
		hollow = HollowClientTest.hollow(s);
		pit = hollow.inChamber(p.position());
		zero = hollow.point(0.0, 0.0, 0.0);
		floor = pit ? hollow.point(0.0, Hollow.CHAMBER, 0.0).y : zero.y;
		fast = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) / (p.isSprinting() ? 0.13 : 0.1);
		VoidGiant giant = pit ? HollowClientTest.giant(s) : null;
		VoidTitan titan = pit ? null : HollowClientTest.titan(s);
		VoidLord lord = VoidLordClientTest.lord(s);
		VoidLord falls = lord != null && !lord.isAlive() ? lord : null;
		if (falls != null) {
			lord = null;
		}
		narrow = lord != null;
		look(s, p, giant, titan, lord);

		Vec3 goal;
		double near = 0.5;
		Vec3 looks = null;
		LivingEntity target = null;
		int weapon = AXE;
		int press = 0;
		boolean sneak = false;
		boolean calm = false; // whether there is time to eat
		String why = "";
		if (p.getVehicle() instanceof VoidCannon cannon) {
			return gunner(p, me, cannon, titan);
		}
		fired = -1;
		if (giant != null) {
			goal = at(0.0, 3.2);
			near = 1.5;
			looks = giant.position().add(0.0, 12.0, 0.0);
			VoidPart open = giant.canBeHurt() ? nearest(giant.parts(), part -> giant.isOpen(part.which()), me.at, floor) : null;
			boolean lifts = giant.isDoing(Action.PIT_LIFT_RIGHT) || giant.isDoing(Action.PIT_LIFT_LEFT);
			if (open != null && !(lifts && giant.actionTicks() > 6)) {
				target = open;
				why = "hand";
			}
			if (giant.isDoing(Action.PIT_COLLAPSE)) {
				goal = at(0.0, -12.0);
			}
			calm = !giant.busy() || giant.isDoing(Action.PIT_COLLAPSE) || giant.isEmerging();
		} else if (titan != null) {
			goal = at(-20.0, -18.0);
			near = 2.0;
			looks = titan.position().add(0.0, 16.0, 0.0);
			calm = !titan.busy() || titan.isRising() || titan.isDoing(Action.SHRINK) || titan.isDoing(Action.RECOVER);
			if (titan.isKneeling() || titan.isDoing(Action.KNEEL)) {
				why = "knees";
				VoidPart open = nearest(titan.parts(), part -> titan.isKneeling() && titan.isOpen(part.which()), me.at, floor);
				VoidPart face = titan.parts().get(0);
				if (open != null && (face(open, me, face) || titan.actionTicks() < 60 || titan.isDoing(Action.KNEEL)) && face.getY() < floor + 2.5) {
					open = face; // the way to it is a little longer, but that is where one wants to hit him
				}
				if (titan.isDoing(Action.KNEEL_IDLE) && titan.actionTicks() > 214) {
					target = null;
				} else if (open != null) {
					target = open;
				} else {
					goal = at(0.0, 5.0);
				}
			} else if (titan.isDoing(Action.BEAM_READY) || titan.isDoing(Action.BEAM_AIM) || titan.isDoing(Action.BEAM_FIRE)) {
				goal = aside(me, titan);
				near = 0.5;
				why = "beam";
			} else if (!titan.openEyes().isEmpty()) {
				why = "eyes";
				VoidCannon cannon = level.getEntitiesOfClass(VoidCannon.class, hollow.bounds(), VoidCannon::isReady).stream()
						.min(Comparator.comparingDouble(c -> c.position().subtract(me.at).horizontalDistance())).orElse(null);
				if (cannon != null) {
					goal = cannon.position();
					near = 1.9;
					double away = cannon.position().subtract(me.at).horizontalDistance();
					if (away < 6.0) {
						looks = cannon.position().add(0.0, 0.9, 0.0);
					}
					Vec3 eye = me.at.add(0.0, p.getEyeHeight(), 0.0);
					Vec3 aim = looks.subtract(eye).normalize();
					boolean aimed = aim.dot(Vec3.directionFromRotation(me.pitch, me.yaw)) > 0.985;
					if (away < 2.7) {
						Way way = best(me, goal, near, 1.0, Double.NaN);
						return new Order(way.way, false, way.jump, yaw(eye, looks), pitch(eye, looks), false, 0, aimed && now % 4 == 0 && me.slot == FOOD, false, false, FOOD, "mounts");
					}
				}
			}
		} else if (lord != null) {
			weapon = TWIN;
			looks = lord.position().add(0.0, 1.5, 0.0);
			Vec3 out = me.at.subtract(lord.position()).multiply(1.0, 0.0, 1.0);
			out = out.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, -1.0) : out.normalize();
			boolean waits = lord.isDoing(Action.COUNTER) || lord.isGuarding();
			goal = lord.position().add(out.scale(waits ? 5.0 : 4.6));
			near = 0.8;
			if (lord.isDoing(Action.STORM_IDLE) || lord.isDoing(Action.STORM_RISE)) {
				why = "storm";
				goal = lord.actionTicks() < 166 && lord.isDoing(Action.STORM_IDLE) ? ahead(me, lord) : lord.position().add(out.scale(9.0));
				near = 0.4;
			} else if (lord.isDoing(Action.STORM_BURST)) {
				why = "burst";
				if (lord.actionTicks() <= 45 && !lord.safePlaces().isEmpty()) {
					goal = lord.safePlaces().get(0);
					near = 0.8;
				} else {
					goal = lord.position().add(out.scale(5.0));
				}
			} else if (!lord.isAway() && !waits) {
				target = lord;
				why = "lord";
			}
			calm = lord.isDoing(Action.STORM_IDLE) && lord.actionTicks() < 10 || lord.isDoing(Action.STORM_END);
		} else {
			goal = pit ? at(0.0, -6.0) : at(0.0, 2.0);
			near = 2.0;
			calm = true;
			looks = pit ? at(0.0, 20.0).add(0.0, 6.0, 0.0) : at(0.0, 22.0).add(0.0, 12.0, 0.0);
			why = "waits";
			if (falls != null) { // it is his end one wants to see
				Vec3 away = me.at.subtract(falls.position()).multiply(1.0, 0.0, 1.0);
				goal = falls.position().add((away.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, -1.0) : away.normalize()).scale(6.0));
				looks = falls.position().add(0.0, 1.6, 0.0);
				near = 1.0;
				calm = false;
				why = "looks";
			}
		}
		Vec3 eye = me.at.add(0.0, 1.62, 0.0);
		boolean attack = false;
		if (target != null) {
			double half = target.getBbWidth() / 2.0;
			Vec3 to = target.position().subtract(me.at).multiply(1.0, 0.0, 1.0);
			double away = to.length();
			double range = weapon == AXE ? 4.0 : 3.0;
			goal = target.position().subtract(to.normalize().scale(half + range - 1.2));
			near = 0.6;
			looks = target.position().add(0.0, Math.min(target.getBbHeight() * 0.55, 2.2), 0.0);
			if (target instanceof VoidPart part && part.which() != VoidPart.Which.FACE) { // from the side of the arm, and not from below it
				Vec3 his = giant != null ? giant.position() : titan.position();
				Vec3 arm = part.position().subtract(his).multiply(1.0, 0.0, 1.0).normalize();
				Vec3 best = null;
				for (int side : new int[] {1, -1}) {
					Vec3 beside = part.position().add(new Vec3(-arm.z * side, 0.0, arm.x * side).scale(half + 2.3)).add(arm.scale(0.5));
					beside = new Vec3(beside.x, floor, beside.z);
					if (isFree(beside.x, beside.z) && (best == null || beside.subtract(me.at).horizontalDistance() < best.subtract(me.at).horizontalDistance())) {
						best = beside;
					}
				}
				goal = best == null ? goal : best;
			}
			boolean before = Math.abs(wrap(yawTo(me.at, target.position()) - me.yaw)) < 50.0;
			attack = before && away < half + range - 0.15 + (weapon == TWIN ? 0.0 : 0.6);
			if (attack && lord != null && lord.isDoing(Action.TIRED) && away < half + 2.7) {
				press = now % 6 == 0 ? SKILL : 0;
			} else if (attack && lord == null && now % 9 == 0 && away < half + 3.2) {
				press = SECOND;
			}
		}
		Vec3 round = around(me.at, goal);
		if (round != goal) {
			goal = round;
			near = 0.2;
		}
		double looksAt = yawTo(me.at, looks);
		Way way = best(me, goal, near, eating > 0 ? 0.2 : 1.0, looksAt);
		boolean safe = way.hits < 0.04;
		String state = String.format(Locale.ROOT, "%s%s", why, safe ? "" : " !" + String.format(Locale.ROOT, "%.1f", way.hits));

		// health and food
		float health = p.getHealth();
		float most = p.getMaxHealth();
		float left = DungeonRun.healingLeft(p);
		if (throwing > 0) {
			throwing--;
			lastWay = way.way;
			int potion = potion(p);
			boolean down = me.pitch > 70.0f && me.slot == potion;
			if (potion < 0 || down) {
				throwing = 0;
			}
			return new Order(way.way, false, way.jump, (float) looksAt, 88.0f, false, 0, down, false, false, Math.max(potion, 2), "potion");
		}
		boolean quiet = target == null || !attack;
		if (health <= most - 9.0f && left >= 4.0f && potion(p) >= 0 && safe && eating == 0 && me.ground && (quiet || health < 12.0f)) {
			throwing = 14;
		}
		if (eating > 0) {
			Way without = best(me, goal, near, 1.0, looksAt);
			eating--;
			if (eating == 0 || way.hits > without.hits + 0.3) {
				eating = 0;
				way = without;
			} else {
				lastWay = way.way;
				return new Order(way.way, false, way.jump, (float) looksAt, pitch(eye, looks), false, 0, false, eating > 2, false, eats, "eats");
			}
		} else if (calm && safe && dangers.isEmpty() && waves.isEmpty()) {
			boolean apple = p.getAbsorptionAmount() < 1.0f && p.getInventory().getItem(APPLE).getCount() > 0;
			if (p.getFoodData().getFoodLevel() <= 13 || apple) {
				eats = p.getFoodData().getFoodLevel() <= 13 ? FOOD : APPLE;
				eating = 38;
			}
		}
		lastWay = way.way;
		boolean turned = way.sprint && Math.abs(wrap(way.way - looksAt)) > 50.0;
		float yaw = (float) (turned ? way.way + Math.clamp(wrap(looksAt - way.way), -40.0, 40.0) : looksAt);
		return new Order(way.way, way.sprint, way.jump, yaw, turned ? 8.0f : pitch(eye, looks), attack && !turned, press, false, false, sneak, weapon, state);
	}

	/** Whether his face is about as near as that. */
	private static boolean face(VoidPart open, Me me, VoidPart face) {
		return face.position().subtract(me.at).horizontalDistance() < open.position().subtract(me.at).horizontalDistance() + 6.0;
	}

	private static float yaw(Vec3 from, Vec3 to) {
		return (float) yawTo(from, to);
	}

	private static float pitch(Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from);
		return (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
	}

	private static int potion(ServerPlayer p) {
		for (int i = POTIONS; i <= POTIONS_TO; i++) {
			if (!p.getInventory().getItem(i).isEmpty()) {
				return i;
			}
		}
		return -1;
	}

	/** Where the light of his eye will not be: straight across the way he looks, to the side with more ground; not before it helps. */
	private Vec3 aside(Me me, VoidTitan titan) {
		int left = VoidTitan.aims(titan.beamWide()) - titan.actionTicks();
		if (!titan.isDoing(Action.BEAM_AIM) && !titan.isDoing(Action.BEAM_FIRE)) {
			return at(-20.0, -18.0);
		}
		if (titan.isDoing(Action.BEAM_AIM) && left > VoidTitan.locks(titan.beamWide()) + 9 || titan.isDoing(Action.BEAM_FIRE) && titan.actionTicks() > 23) {
			return me.at;
		}
		Vec3 out = me.at.subtract(titan.position()).multiply(1.0, 0.0, 1.0).normalize();
		Vec3 best = me.at;
		double most = -1.0;
		for (int side : new int[] {beamSide, -beamSide}) {
			for (double more : new double[] {0.1, 0.35, -0.15}) {
				Vec3 way = new Vec3(-out.z * side + out.x * more, 0.0, out.x * side + out.z * more).normalize();
				int far = 0;
				while (far < 22) {
					Vec3 at = me.at.add(way.scale(far + 1.0));
					if (at.subtract(zero).horizontalDistance() > Hollow.RADIUS - 2.5 || hole(at.x, at.z) || wall(at.x, at.z)) {
						break;
					}
					far++;
				}
				double score = Math.min(far, 16) + (side == beamSide ? 4.0 : 0.0);
				if (score > most) {
					most = score;
					best = me.at.add(way.scale(Math.max(1.0, far - 0.5)));
					if (far < 9 || side == beamSide) {
						beamSide = side;
					}
				}
			}
		}
		return best;
	}

	/** If something is in the way: the last place on the way around it that can be reached straight ahead. */
	private Vec3 around(Vec3 from, Vec3 to) {
		if (free(from, to)) {
			return to;
		}
		int size = 45;
		int fx = Mth.floor(from.x);
		int fz = Mth.floor(from.z);
		int[] came = new int[(2 * size + 1) * (2 * size + 1)];
		java.util.Arrays.fill(came, -1);
		java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
		int start = size * (2 * size + 1) + size;
		came[start] = start;
		open.add(start);
		int best = start;
		double nearest = Double.MAX_VALUE;
		while (!open.isEmpty()) {
			int cell = open.poll();
			int x = cell % (2 * size + 1) - size;
			int z = cell / (2 * size + 1) - size;
			double left = Math.hypot(fx + x + 0.5 - to.x, fz + z + 0.5 - to.z);
			if (left < nearest) {
				nearest = left;
				best = cell;
				if (left < 1.0) {
					break;
				}
			}
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
				int nx = x + d[0];
				int nz = z + d[1];
				if (Math.abs(nx) > size || Math.abs(nz) > size) {
					continue;
				}
				int next = (nz + size) * (2 * size + 1) + nx + size;
				if (came[next] < 0 && isFree(fx + nx + 0.5, fz + nz + 0.5) && (d[0] == 0 || d[1] == 0 || isFree(fx + x + 0.5, fz + nz + 0.5) && isFree(fx + nx + 0.5, fz + z + 0.5))) {
					came[next] = cell;
					open.add(next);
				}
			}
		}
		Vec3 at = to;
		for (int cell = best; cell != start; cell = came[cell]) {
			at = new Vec3(fx + cell % (2 * size + 1) - size + 0.5, from.y, fz + cell / (2 * size + 1) - size + 0.5);
			if (free(from, at)) {
				return at;
			}
		}
		return at;
	}

	private boolean isFree(double x, double z) {
		return !wall(x, z) && !hole(x, z);
	}

	private boolean free(Vec3 from, Vec3 to) {
		double far = to.subtract(from).horizontalDistance();
		for (double d = 0.4; d < far; d += 0.4) {
			if (!isFree(Mth.lerp(d / far, from.x, to.x), Mth.lerp(d / far, from.z, to.z))) {
				return false;
			}
		}
		return true;
	}

	/** Between two of the beams of his storm, a little nearer to the one that runs away. */
	private Vec3 ahead(Me me, VoidLord lord) {
		Vec3 his = lord.position();
		int many = lord.isAngry() ? 3 : 2;
		double mine = Math.toDegrees(Math.atan2(me.at.x - his.x, his.z - me.at.z));
		int a = lord.actionTicks();
		double way = a < 88 ? spins : -spins;
		double best = 1000.0;
		double to = mine;
		for (int i = 0; i < many; i++) {
			double middle = lord.spin(0.0f) + 360.0 * (i + 0.5) / many + way * 14.0;
			double off = Math.abs(wrap(middle - mine));
			if (off < best) {
				best = off;
				to = middle;
			}
		}
		double r = 6.6;
		return his.add(Math.sin(Math.toRadians(to)) * r, 0.0, -Math.cos(Math.toRadians(to)) * r);
	}

	private Order gunner(ServerPlayer p, Me me, ClockCannon cannon, VoidTitan titan) {
		boolean off = titan == null || titan.openEyes().isEmpty() || p.getHealth() < 9.0f && !waves.isEmpty();
		if (off) {
			return new Order(Double.NaN, false, false, me.yaw, me.pitch, false, 0, false, false, true, AXE, "leaves");
		}
		List<Integer> eyes = titan.openEyes();
		int which = eyes.stream().filter(e -> e != fired || now - firedAt > 26).findFirst().orElse(-1);
		Vec3 eye = me.at.add(0.0, 1.62, 0.0);
		Vec3 to = titan.eye(which < 0 ? eyes.get(0) : which);
		float yaw = yaw(eye, to);
		float pitch = pitch(eye, to);
		boolean aimed = Math.abs(wrap(yaw - me.yaw)) < 0.7 && Math.abs(pitch - me.pitch) < 0.7;
		boolean shoot = which >= 0 && aimed && now - firedAt > 29;
		if (shoot) {
			fired = which;
			firedAt = now;
		}
		return new Order(Double.NaN, false, false, yaw, pitch, shoot || now - firedAt < 2, 0, false, false, false, FOOD, "guns");
	}
}
