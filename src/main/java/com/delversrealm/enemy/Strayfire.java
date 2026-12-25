package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * A ball of fire out of a broken lantern, over the chasms of the mist. It drifts up to whoever crosses, swells and bursts, which
 * throws them off their feet; one hit or two put it out before that.
 */
public class Strayfire extends CogMoth {
	private static final int LENGTH = 24;
	private static final int BURSTS = 20;
	private static final double BLASTS = 2.4;

	private boolean swelling;
	private boolean burst;

	public Strayfire(EntityType<? extends Strayfire> type, Level level, Look look) {
		super(type, level, look);
	}

	@Override
	protected double circles() {
		return 0.6;
	}

	@Override
	protected double above() {
		return 0.9;
	}

	@Override
	protected double dartsFrom() {
		return 2.0;
	}

	/** Its attack is to burst. */
	@Override
	public void dive() {
		swelling = true;
		startAction(Action.BURST, LENGTH, BURSTS);
		this.playSound(SoundEvents.CREEPER_PRIMED, 0.8f, 1.6f);
	}

	@Override
	protected int committed(Action what) {
		return BURSTS;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		this.setDeltaMovement(this.getDeltaMovement().scale(0.6));
		if (ticks < BURSTS && ticks % 4 == 1) {
			ring(level, ParticleTypes.FLAME, this.position(), BLASTS);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		burst = true;
		for (LivingEntity e : foesAround(level, this.position(), BLASTS)) {
			if (strike(level, e, 1.0f, 1.0)) {
				e.push(0.0, 0.2, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.4, this.getZ(), 40, 0.3, 0.3, 0.3, 0.2);
		level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.4, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.7f);
	}

	@Override
	public void aiStep() {
		if (this.level() instanceof ServerLevel && this.isAlive() && !this.isNoAi()) {
			if (burst && !busy()) {
				this.discard(); // nothing of it is left
				return;
			}
			if (!swelling && !busy() && this.getHealth() <= this.getMaxHealth() / 2.0f) {
				dive();
			}
		}
		super.aiStep();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return !burst && super.hurtServer(level, source, damage);
	}
}
