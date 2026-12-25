package com.delversrealm.enemy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The master of the clock tower. His long hand sweeps, his short hand thrusts along a narrow lane, and the wheels on his
 * back roll through the whole room. In his second phase the short hand follows each sweep of the long one, in his third it
 * strikes twice.
 */
public class ClockworkRegent extends WardedBoss {
	private static final int THRUST_LENGTH = 32;
	private static final int THRUST_BLOW = 18;
	private static final double THRUST_REACH = 4.5;
	/** Half as wide as the lane of the thrust. */
	private static final double LANE = 0.9;
	private static final int GEARS_LENGTH = 40;
	private static final int GEARS_BLOW = 24;
	/** Where the wheel leaves his hand. */
	private static final double HAND_AHEAD = 2.3;
	private static final double HAND_UP = 2.6;
	private static final double WAY = 16.0;
	/** By phase: how many wheels, and how long until the next. */
	private static final int[] WHEELS = {1, 1, 3, 5};
	private static final int[] GEARS_EVERY = {150, 150, 130, 110};
	private static final double SPREAD = 17.0;
	private static final ParticleOptions BRASS = new DustParticleOptions(0xFFC04A, 1.3f);

	/** The dial: his hands of light turn over the floor from the blow to that tick; whoever jumps is above them. */
	private static final int DIAL_LENGTH = 80;
	private static final int DIAL_FROM = 24;
	private static final int DIAL_TO = 72;
	private static final double LONG_HAND = 10.5;
	private static final double SHORT_HAND = 6.0;
	/** By phase: how far the long hand turns in that time, in degrees. The short one turns the other way, more slowly. */
	private static final int[] TURNS = {0, 360, 420, 540};
	private static final double SHORT_TURNS = -0.4;

	private int gearsIn = 80;
	/** Where the long hand starts, in degrees to his right. */
	private double dialStarts;
	/** When a hand of light last struck somebody. */
	private final Map<UUID, Integer> touched = new HashMap<>();
	private int swings;
	/** How many thrusts follow what he is doing. */
	private int thrusts;

	public ClockworkRegent(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
	}

	@Override
	public int wardColour() {
		return 0xFFC860;
	}

	/** Two sweeps, a thrust; later on thrusts follow the sweeps as well. */
	@Override
	protected void attack() {
		if (++swings % 3 == 0) {
			thrust();
		} else {
			sweep();
			thrusts = phase() - 1;
		}
	}

	public void thrust() {
		startAction(Action.THRUST, THRUST_LENGTH - (thrusts > 0 ? 6 : 0), THRUST_BLOW);
	}

	public void gears() {
		gearsIn = GEARS_EVERY[phase()];
		startAction(Action.GEARS, GEARS_LENGTH, GEARS_BLOW);
	}

	/** Runs both swords into the floor, and the hands of a sundial turn around him. */
	@Override
	public void sunAttack() {
		thrusts = 0;
		touched.clear();
		dialStarts = this.random.nextBoolean() ? 90.0 : 180.0;
		startAction(Action.DIAL, DIAL_LENGTH, DIAL_FROM);
		this.playSound(SoundEvents.BELL_RESONATE, 3.0f, 0.6f);
	}

	private double turned(int ticks) {
		return Math.clamp((double) (ticks - DIAL_FROM) / (DIAL_TO - DIAL_FROM), 0.0, 1.0) * TURNS[phase()];
	}

	private void dial(ServerLevel level, int ticks) {
		if (ticks > DIAL_TO) {
			return;
		}
		boolean turning = ticks > DIAL_FROM;
		if (turning && ticks % 6 == 0) {
			this.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 2.0f, 0.7f);
		}
		for (boolean longOne : new boolean[] {true, false}) {
			double part = longOne ? 1.0 : SHORT_TURNS;
			double reach = longOne ? LONG_HAND : SHORT_HAND;
			double yaw = dialStarts + (longOne ? 0.0 : 180.0) + turned(ticks) * part;
			if (turning || ticks % 3 == 1) {
				for (double away = 1.6; away <= reach; away += turning ? 0.35 : 0.7) {
					Vec3 at = inDirection(yaw, away, 0.0);
					level.sendParticles(turning ? ParticleTypes.ELECTRIC_SPARK : BRASS, at.x, at.y + 0.25, at.z, turning ? 2 : 1, 0.05, 0.05, 0.05, 0.0);
				}
				Vec3 tip = inDirection(yaw, reach, 0.0);
				level.sendParticles(BRASS, tip.x, tip.y + 0.3, tip.z, 2, 0.1, 0.1, 0.1, 0.0);
			}
			if (!turning) {
				continue;
			}
			double before = dialStarts + (longOne ? 0.0 : 180.0) + turned(ticks - 1) * part;
			for (LivingEntity e : foesAround(level, this.position(), reach)) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
				double wide = Math.toDegrees(Math.atan2(e.getBbWidth() / 2.0 + 0.1, Math.max(1.0, way.length())));
				if (e.onGround() && way.length() > 1.0 && passes(before, yaw, rightOf(way), wide) && this.tickCount - touched.getOrDefault(e.getUUID(), -100) > 15
						&& this.hasLineOfSight(e) && strike(level, e, 0.8f, 0.4)) {
					touched.put(e.getUUID(), this.tickCount);
				}
			}
		}
	}

	/** In which direction that is, in degrees to his right: the opposite of {@link #inDirection}. */
	private double rightOf(Vec3 way) {
		Vec3 ahead = inDirection(0.0, 1.0, 0.0).subtract(this.position());
		Vec3 right = inDirection(90.0, 1.0, 0.0).subtract(this.position());
		return Math.toDegrees(Math.atan2(way.dot(right), way.dot(ahead)));
	}

	/** Whether something that turned from one direction to the other came as near as {@code wide} to a third. */
	private static boolean passes(double from, double to, double at, double wide) {
		double middle = (from + to) / 2.0;
		return Math.abs(Mth.wrapDegrees(at - middle)) <= Math.abs(to - from) / 2.0 + wide;
	}

	@Override
	public void withdraw(Vec3 middle, AABB inside) {
		thrusts = 0;
		super.withdraw(middle, inside);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.THRUST || what == Action.GEARS ? 7 : super.committed(what);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		gearsIn--;
		double distance = this.distanceTo(target);
		if (thrusts > 0) {
			thrusts--;
			if (distance < THRUST_REACH + 3.0) {
				thrust();
				return true;
			}
			thrusts = 0;
		}
		if (gearsIn <= 0 && distance > 3.0 && this.hasLineOfSight(target)) {
			gears();
			return true;
		}
		return false;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.DIAL) {
			dial(level, ticks);
		}
		if (what == Action.THRUST && ticks < THRUST_BLOW && ticks % 3 == 1) {
			double far = THRUST_REACH + this.getBbWidth() / 2.0;
			for (double away = 1.0; away <= far; away += 0.4) {
				mark(level, before(away, LANE));
				mark(level, before(away, -LANE));
			}
		} else if (what == Action.GEARS && ticks < GEARS_BLOW && ticks % 3 == 1) {
			for (int i = 0; i < WHEELS[phase()]; i++) {
				for (double away = HAND_AHEAD; away <= WAY; away += 0.8) {
					mark(level, inDirection(yaw(i), away, 0.0));
				}
			}
		}
	}

	private void mark(ServerLevel level, Vec3 at) {
		level.sendParticles(BRASS, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	/** In which direction the wheel with this number rolls, in degrees to his right. */
	private double yaw(int wheel) {
		return (wheel - (WHEELS[phase()] - 1) / 2.0) * SPREAD;
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		if (what == Action.THRUST) {
			Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
			for (LivingEntity e : foesInFront(level, THRUST_REACH, 80)) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
				double along = way.dot(facing);
				if (along > -0.5 && way.subtract(facing.scale(along)).length() <= LANE + e.getBbWidth() / 2.0) {
					strike(level, e, 1.2f, 1.0);
				}
			}
			Vec3 tip = before(THRUST_REACH, 0.0);
			level.sendParticles(ParticleTypes.CRIT, tip.x, tip.y + 1.4, tip.z, 20, 0.4, 0.3, 0.4, 0.3);
			this.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.5f, 0.7f);
		} else if (what == Action.DIAL) {
			level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(), 3, 1.0, 0.2, 1.0, 0.0);
			this.playSound(SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
			this.playSound(SoundEvents.BEACON_ACTIVATE, 2.0f, 1.4f);
		} else if (what == Action.GEARS) {
			for (int i = 0; i < WHEELS[phase()]; i++) {
				level.addFreshEntity(GearDisc.roll(level, this, before(HAND_AHEAD, 0.0).add(0.0, HAND_UP, 0.0), Vec3.directionFromRotation(0.0f, this.yBodyRot + (float) yaw(i)), HAND_UP));
			}
			this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0f, 0.6f);
			this.playSound(SoundEvents.CHAIN_BREAK, 2.0f, 0.5f);
		}
	}
}
