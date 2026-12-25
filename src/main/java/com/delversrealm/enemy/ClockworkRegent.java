package com.delversrealm.enemy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

	private int gearsIn = 80;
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
		} else if (what == Action.GEARS) {
			for (int i = 0; i < WHEELS[phase()]; i++) {
				level.addFreshEntity(GearDisc.roll(level, this, before(HAND_AHEAD, 0.0).add(0.0, HAND_UP, 0.0), Vec3.directionFromRotation(0.0f, this.yBodyRot + (float) yaw(i)), HAND_UP));
			}
			this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0f, 0.6f);
			this.playSound(SoundEvents.CHAIN_BREAK, 2.0f, 0.5f);
		}
	}
}
