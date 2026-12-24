package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A quick hunter that crouches a few blocks away, leaps at its prey and cuts with both sickles as it lands. */
public class MistStalker extends Brawler {
	private static final int EVERY = 80;
	private static final int LENGTH = 24;
	private static final int TAKES_OFF = 8;
	private static final int LANDS = 16;
	private static final double FARTHEST = 4.0;
	/** It comes down this far before its prey, where the sickles reach. */
	private static final double SHORT_OF = 1.1;

	private int leapIn = 30;
	private Vec3 step = Vec3.ZERO;

	public MistStalker(EntityType<? extends MistStalker> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	public void leap() {
		leapIn = EVERY + this.random.nextInt(40);
		this.playSound(SoundEvents.CREAKING_SWAY, 1.0f, 1.4f);
		startAction(Action.LEAP, LENGTH, LANDS);
	}

	/** Where it will land is settled when it takes off. */
	@Override
	protected int committed(Action what) {
		return what == Action.LEAP ? LANDS - TAKES_OFF : super.committed(what);
	}

	@Override
	public float maxUpStep() {
		return isDoing(Action.LEAP) ? 1.1f : super.maxUpStep();
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --leapIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > 2.8 && distance < FARTHEST + SHORT_OF && Math.abs(target.getY() - this.getY()) < 1.3 && this.onGround() && this.hasLineOfSight(target)) {
			leap();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.LEAP) {
			return;
		}
		if (ticks == TAKES_OFF) {
			LivingEntity target = this.getTarget();
			double far = target == null ? FARTHEST : Math.clamp(target.position().subtract(this.position()).horizontalDistance() - SHORT_OF, 0.5, FARTHEST);
			step = Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(far / (LANDS - TAKES_OFF));
			this.playSound(SoundEvents.GOAT_LONG_JUMP, 0.8f, 1.3f);
			level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1, this.getZ(), 10, 0.3, 0.05, 0.3, 0.03);
		}
		if (ticks >= TAKES_OFF && ticks < LANDS) {
			this.move(MoverType.SELF, step);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.LEAP) {
			super.blow(level, what);
			return;
		}
		foesInFront(level, swing().reach(), 75).forEach(e -> strike(level, e, 1.4f, 0.5));
		Vec3 at = before(0.8, 0.0);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 10, 0.4, 0.05, 0.4, 0.02);
		this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.9f);
	}
}
