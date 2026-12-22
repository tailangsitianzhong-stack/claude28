package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** The front line: a soldier with sword and shield. */
public class RuinSoldier extends RuinMonster {
	public RuinSoldier(EntityType<? extends RuinSoldier> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22.0).add(Attributes.ATTACK_DAMAGE, 4.5)
				.add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ARMOR, 4.0);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 24, () -> this.startAction(Action.ATTACK, 14, 7)));
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		foesInFront(level, 1.8, 60).forEach(e -> strike(level, e, 1.0f, 0.3));
		this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.2f);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.DEEPSLATE_BRICKS_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.DEEPSLATE_BRICKS_BREAK;
	}
}
