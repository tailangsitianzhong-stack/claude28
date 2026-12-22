package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Slow and hard to move; brings both fists down and throws back whoever stands there. */
public class RuinGolem extends RuinMonster {
	public RuinGolem(EntityType<? extends RuinGolem> type, Level level) {
		super(type, level);
		this.xpReward = 10;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 34.0).add(Attributes.ATTACK_DAMAGE, 7.0)
				.add(Attributes.MOVEMENT_SPEED, 0.21).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 36, () -> this.startAction(Action.ATTACK, 19, 11)));
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		foesInFront(level, 2.2, 55).forEach(e -> {
			if (strike(level, e, 1.0f, 0.9)) {
				e.push(0.0, 0.25, 0.0);
			}
		});
		Vec3 at = this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(1.2));
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 14, 0.5, 0.05, 0.5, 0.02);
		this.playSound(SoundEvents.ANVIL_LAND, 0.5f, 0.6f);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}
}
