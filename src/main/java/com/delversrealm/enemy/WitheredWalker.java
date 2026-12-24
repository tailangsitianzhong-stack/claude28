package com.delversrealm.enemy;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A dead tree that walks. It drives its hands into the ground, and roots break out under whoever keeps away from it. */
public class WitheredWalker extends Brawler {
	private static final int EVERY = 110;
	private static final int LENGTH = 32;
	private static final int BLOW = 20;
	/** Ticks before the roots from which on their circle no longer follows the target. */
	private static final int SETTLED = 11;
	private static final double RANGE = 11.0;
	private static final double FROM = 3.0;
	private static final double RADIUS = 1.7;
	private static final int HELD = 50;

	private int rootsIn = 40;
	private Vec3 spot;

	public WitheredWalker(EntityType<? extends WitheredWalker> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	public void roots(LivingEntity target) {
		rootsIn = EVERY + this.random.nextInt(50);
		spot = target.position();
		this.playSound(SoundEvents.CREAKING_ACTIVATE, 1.0f, 0.7f);
		startAction(Action.ROOTS, LENGTH, BLOW);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --rootsIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > FROM && distance < RANGE && target.onGround() && this.hasLineOfSight(target)) {
			roots(target);
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.ROOTS || ticks >= BLOW) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (ticks <= BLOW - SETTLED && target != null && target.onGround()) {
			spot = target.position();
		}
		if (ticks % 3 == 1) {
			ring(level, SoulFire.BLUE, spot, RADIUS);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wood()), spot.x, spot.y + 0.1, spot.z, 6, RADIUS * 0.4, 0.05, RADIUS * 0.4, 0.05);
		}
	}

	private static BlockState wood() {
		return Blocks.PALE_OAK_WOOD.defaultBlockState();
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.ROOTS) {
			super.blow(level, what);
			return;
		}
		for (LivingEntity e : foesAround(level, spot, RADIUS)) {
			if (strike(level, e, 0.9f, 0.0)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HELD, 2), this);
			}
		}
		for (int i = 0; i < 6; i++) {
			double angle = Math.PI / 3.0 * i + this.random.nextDouble() * 0.6;
			double away = i % 2 == 0 ? RADIUS * 0.85 : RADIUS * 0.45;
			CrystalSpike.grow(level, spot.add(Math.cos(angle) * away, 0.0, Math.sin(angle) * away), 1.0f + this.random.nextFloat() * 0.9f, wood());
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wood()), spot.x, spot.y + 0.4, spot.z, 40, RADIUS * 0.4, 0.4, RADIUS * 0.4, 0.15);
		level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.CREAKING_ATTACK, this.getSoundSource(), 1.3f, 0.6f);
	}
}
