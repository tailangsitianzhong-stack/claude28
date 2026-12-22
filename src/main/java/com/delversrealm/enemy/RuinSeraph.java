package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Guards the way to the boss: a wide cut with the great sword, and now and then a judgment on the spot where its
 * target stands, marked while the sword is raised.
 */
public class RuinSeraph extends RuinMonster {
	public static final double JUDGMENT_RADIUS = 2.5;
	private static final int JUDGMENT_EVERY = 140;
	private int judgmentIn = 60;
	private Vec3 judged;

	public RuinSeraph(EntityType<? extends RuinSeraph> type, Level level) {
		super(type, level);
		this.xpReward = 20;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80.0).add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.7);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 30, () -> this.startAction(Action.SLASH, 18, 9)));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --judgmentIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		if (this.distanceTo(target) <= 14.0 && this.hasLineOfSight(target)) {
			judge(target.position());
		}
	}

	/** Raises the sword over {@code spot}. */
	public void judge(Vec3 spot) {
		judgmentIn = JUDGMENT_EVERY;
		judged = spot;
		startAction(Action.JUDGMENT, 26, 16);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.JUDGMENT && ticks % 3 == 1) {
			for (int i = 0; i < 20; i++) {
				double angle = Math.PI * 2.0 * i / 20;
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, judged.x + Math.cos(angle) * JUDGMENT_RADIUS, judged.y + 0.15,
						judged.z + Math.sin(angle) * JUDGMENT_RADIUS, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.SLASH) {
			foesInFront(level, 2.8, 80).forEach(e -> strike(level, e, 1.0f, 0.5));
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
			return;
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(20.0),
				e -> isFoe(e) && e.position().subtract(judged).horizontalDistance() <= JUDGMENT_RADIUS && Math.abs(e.getY() - judged.y) < 3.0)) {
			strike(level, e, 1.3f, 0.4);
		}
		for (int i = 0; i < 8; i++) {
			level.sendParticles(ParticleTypes.END_ROD, judged.x, judged.y + i * 0.6, judged.z, 6, JUDGMENT_RADIUS / 2.5, 0.2, JUDGMENT_RADIUS / 2.5, 0.01);
		}
		level.playSound(null, net.minecraft.core.BlockPos.containing(judged), SoundEvents.LIGHTNING_BOLT_IMPACT, this.getSoundSource(), 0.8f, 0.8f);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.DEEPSLATE_TILES_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.BEACON_DEACTIVATE;
	}
}
