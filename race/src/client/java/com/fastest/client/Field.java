package com.fastest.client;

import com.fastest.Fastest;
import com.fastest.Runner;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.FelineRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.MinecartRenderState;
import net.minecraft.client.renderer.entity.state.RabbitRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.phys.Vec3;

/** The eight that race: how fast each is, where it is and how it moves, as a function of the time alone. */
final class Field {
	/** Slowest first. Speeds in blocks per second, as measured in the game. */
	enum Who {
		RABBIT("Rabbit", 3.9, 0.6), WALKER("Steve, walking", 4.3, -0.5), JUMPER("Sprint-jumping", 7.1, 0.9), CART("Minecart", 8.0, -2.5),
		CAT("Cat", 11.9, 0.8), HORSE("Horse", 14.6, -0.6), FLYER("Elytra + rockets", 34.7, 0.4), BOAT("Boat on blue ice", 72.2, 4.0);

		final String name;
		final double speed;
		final double lane;

		Who(String name, double speed, double lane) {
			this.name = name;
			this.speed = speed;
			this.lane = lane;
		}

		int rank() {
			return 8 - ordinal();
		}
	}

	/** Where one is, turned how, tumbling how far, and how far its legs have gone. */
	record Being(Vec3 at, float yaw, float tumble, float roll, float legs, float brisk, float age) {}

	static final Who[] ALL = Who.values();
	/** The top of the course. */
	static final double GROUND = 67;
	/** From here on hardly anything moves any more; and from here on it does again. */
	static final float HUSH = Beat.at(15);
	static final float AGAIN = Beat.at(25.6f);
	/** When Steve has been around the world, and when he is through them. */
	static final float LAP = Beat.at(39);
	static final float BANG = Beat.at(40);
	private static final double START = 30;
	private static final int FINE = 8;
	private static final int LENGTH = 420;
	private static final float STILL = 0.012f;

	private final double[][] far = new double[ALL.length][LENGTH * FINE + 1];
	private final double[][] legs = new double[ALL.length][LENGTH * FINE + 1];

	final Entity[] entities = new Entity[ALL.length];
	/** Who sits in the cart and in the boat. */
	final Entity pig;
	final Entity villager;

	Field(ClientLevel level) {
		for (Who who : ALL) {
			int i = who.ordinal();
			double at = i == 0 ? START : far[i - 1][index(passes(i))];
			// from where it is when it goes past the one before it, to both sides
			int middle = i == 0 ? 0 : index(passes(i));
			far[i][middle] = at;
			for (int k = middle; k < LENGTH * FINE; k++) {
				far[i][k + 1] = far[i][k] + speed(i, (k + 0.5f) / FINE) / FINE;
			}
			for (int k = middle; k > 0; k--) {
				far[i][k - 1] = far[i][k] - speed(i, (k - 0.5f) / FINE) / FINE;
			}
			for (int k = 0; k < LENGTH * FINE; k++) {
				legs[i][k + 1] = legs[i][k] + Math.min(1, 4 * speed(i, (k + 0.5f) / FINE)) / FINE;
			}
			entities[i] = switch (who) {
				case RABBIT -> EntityType.RABBIT.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				case CART -> EntityType.MINECART.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				case CAT -> EntityType.CAT.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				case HORSE -> EntityType.HORSE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				case BOAT -> EntityType.OAK_BOAT.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
				default -> new Runner(Fastest.RUNNER, level);
			};
		}
		pig = EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		villager = EntityType.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
	}

	List<Entity> everybody() {
		return java.util.stream.Stream.concat(java.util.Arrays.stream(entities), java.util.stream.Stream.of(pig, villager)).toList();
	}

	/** On which tick one goes past the one before it: on every other beat. */
	static float passes(int i) {
		return i <= 0 ? 0 : Beat.at(2 * i - 1);
	}

	private static int index(double world) {
		return Mth.clamp((int) Math.round(world * FINE), 0, LENGTH * FINE);
	}

	/** Blocks per tick: a little more to get past, a little less once somebody else is. */
	private static double speed(int i, float t) {
		double speed = ALL[i].speed / 20;
		if (i == 0) { // it stops for a moment, as they do
			return speed * (1 - Shot.smooth(passes(1) - 9, passes(1) - 4, t) + Shot.smooth(passes(1) + 14, passes(1) + 20, t));
		}
		float then = passes(i);
		double past = i == 1 || i == 6 || i == 7 ? 0.05 : 0.3;
		double tired = i < 7 ? 0.14 * Shot.smooth(passes(i + 1) - 12, passes(i + 1) - 4, t) : 0;
		return speed * (1 + past * (1 - Shot.smooth(then + 1, then + 9, t)) - tired);
	}

	/** What time it is for the eight: it all but stops when Steve comes. */
	static double world(double t) {
		double from = HUSH - 9;
		if (t <= from) {
			return t;
		}
		// slows down over as long as it takes to hear that it does
		double slows = Math.min(t, HUSH) - from;
		double world = from + slows - slows * slows / 18 * (1 - STILL);
		world += Math.max(0, Math.min(t, AGAIN) - HUSH) * STILL;
		return world + Math.max(0, t - AGAIN);
	}

	private static double read(double[] of, double world) {
		double at = Mth.clamp(world * FINE, 0, LENGTH * FINE - 1.0e-3);
		int i = (int) at;
		return Mth.lerp(at - i, of[i], of[i + 1]);
	}

	double x(Who who, double t) {
		return read(far[who.ordinal()], world(t));
	}

	/** Null while it is not there. */
	Being being(Who who, float t) {
		if (t >= LAP - 3) {
			return t < Script.SKY ? pack(who, t) : null;
		}
		if (t > Script.OFF + 4) {
			return null;
		}
		double world = world(t);
		double x = x(who, t);
		float brisk = (float) Math.min(1, 4 * speed(who.ordinal(), (float) world));
		float yaw = -90;
		double y = GROUND + height(who, world);
		double z = who.lane;
		if (who == Who.BOAT) {
			yaw += 2.5f * Mth.sin((float) world * 0.09f);
			float spun = Math.max(0, t - AGAIN);
			yaw += spun * 34 * Shot.smooth(0, 5, spun);
			z += 0.12 * Mth.sin((float) world * 0.09f);
		}
		return new Being(new Vec3(x, y, z), yaw, 0, 0, (float) read(legs[who.ordinal()], world), brisk, (float) (who == Who.RABBIT ? hops(world) : world));
	}

	/** After its rest it hops so that it is in the air when all stops. */
	private static double hops(double world) {
		return world > passes(1) + 8 ? world + 10 : world;
	}

	private static double height(Who who, double world) {
		return switch (who) {
			case RABBIT -> {
				double hop = Mth.positiveModulo(hops(world), 15) / 15;
				boolean sits = world > passes(1) - 6 && world < passes(1) + 16;
				yield sits || hop > 0.7 ? 0 : 1.9 * hop / 0.7 * (1 - hop / 0.7);
			}
			case JUMPER -> {
				double jump = Mth.positiveModulo(world + 5, 12) / 12;
				yield 5 * jump * (1 - jump);
			}
			case CART -> 0.0625;
			case FLYER -> 2.5 + 0.25 * Mth.sin((float) world * 0.12f);
			default -> 0;
		};
	}

	/** Once more, all together; and then Steve goes through them. */
	private static final double[][] PACK = {{203, 0.2}, {205.2, -1.3}, {207, 1.3}, {209.5, -2.5}, {210.6, 0.5}, {213.4, -0.9}, {212, 1.6}, {214.5, 4}};

	static double packed(float t) {
		return Math.min(t, BANG) - LAP;
	}

	private Being pack(Who who, float t) {
		int i = who.ordinal();
		double world = 40 + (t - LAP) * 0.35; // slowly, to see it
		double[] place = PACK[i];
		double x = place[0] + 0.16 * packed(t);
		double y = GROUND + height(who, world);
		double z = place[1];
		float hit = BANG + (float) (x - 203) / 14;
		float off = Math.max(0, t - hit) * 0.55f;
		float tumble = 0;
		float roll = 0;
		float yaw = -90;
		if (off > 0) {
			float heavy = who == Who.BOAT || who == Who.HORSE || who == Who.CART ? 0.8f : 1;
			double side = z > 0.1 || i % 3 == 0 ? 1 : -1;
			x += off * (0.20 + 0.05 * (i % 4));
			z += off * side * (0.10 + 0.035 * (i * 5 % 4));
			y += heavy * (0.62 + 0.07 * (i * 3 % 5)) * off - 0.026 * off * off;
			tumble = off * (13 + 3 * (i * 7 % 5)) * (i % 2 == 0 ? 1 : -1);
			roll = off * (7 + 2 * (i * 3 % 4)) * (i % 3 == 0 ? -1 : 1);
			yaw += off * (i % 2 == 0 ? 9 : -8);
			world += off * 2; // legs in the air
		}
		return new Being(new Vec3(x, Math.max(y, GROUND), z), yaw, tumble, roll, (float) world * 1.4f, 1, (float) world);
	}

	/** What the one who sits in it does: looks on, until somebody waves. */
	private float looks(Who in, float t) {
		return in != Who.BOAT || t > Script.OFF ? 0 : -78 * Shot.smooth(Beat.at(23.3f), Beat.at(24.2f), t);
	}

	/** Puts the exact moment into what the game is going to draw. False if it is not one of the eight. */
	boolean dress(Entity entity, EntityRenderState state, float t) {
		Who who = entity == pig ? Who.CART : entity == villager ? Who.BOAT : null;
		boolean sits = who != null;
		for (Who one : ALL) {
			who = entities[one.ordinal()] == entity ? one : who;
		}
		if (who == null) {
			return false;
		}
		Being being = being(who, t);
		if (being == null || entity instanceof Runner) {
			return true; // Runners look it up themselves
		}
		Vec3 at = being.at;
		Vec3 off = at.subtract(state.x, state.y, state.z);
		state.x = at.x;
		state.y = at.y + (sits ? who == Who.BOAT ? 0.19 : 0.12 : 0);
		state.z = at.z;
		state.ageInTicks = being.age;
		if (being.tumble != 0 || being.roll != 0) {
			state.setData(Tumble.KEY, new Tumble(being.yaw + 90, being.tumble, being.roll, sits ? who == Who.BOAT ? 0.31f : 0.38f : 0.5f));
			state.shadowPieces.clear();
		}
		switch (state) {
			case BoatRenderState boat -> {
				boat.yRot = being.tumble == 0 ? being.yaw : -90;
				boat.rowingTimeLeft = boat.rowingTimeRight = being.age * 0.4f;
			}
			case MinecartRenderState cart -> {
				cart.posOnRail = cart.posOnRail == null || being.tumble != 0 ? null : cart.posOnRail.add(off);
				cart.frontPos = cart.frontPos == null ? null : cart.frontPos.add(off);
				cart.backPos = cart.backPos == null ? null : cart.backPos.add(off);
				cart.xRot = 0;
				cart.yRot = 0;
			}
			case LivingEntityRenderState living -> {
				living.bodyRot = being.tumble == 0 ? being.yaw : -90;
				living.yRot = sits ? looks(who, t) : 0;
				living.xRot = 0;
				living.walkAnimationPos = sits ? 0 : being.legs;
				living.walkAnimationSpeed = sits ? 0 : being.brisk;
				living.ageInTicks = being.age;
				if (living instanceof RabbitRenderState rabbit) {
					if (being.brisk > 0.2f) {
						rabbit.hopAnimationState.start(0);
					} else {
						rabbit.hopAnimationState.stop();
					}
				} else if (living instanceof FelineRenderState cat) {
					cat.isSprinting = true;
				} else if (living instanceof HorseRenderState horse) {
					horse.variant = Variant.CHESTNUT;
				}
			}
			default -> {}
		}
		return true;
	}

	/** How the three of them that are people hold themselves. */
	Pose person(Who who, float t) {
		Being being = being(who, t);
		if (being == null) {
			return null;
		}
		Pose pose = who == Who.FLYER ? Pose.flies(being.at, being.age) : Pose.walks(being.at, being.legs, being.brisk);
		pose.yaw = being.yaw;
		pose.lean += being.tumble;
		pose.roll = being.roll;
		return pose;
	}
}
