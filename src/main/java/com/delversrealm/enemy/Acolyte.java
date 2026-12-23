package com.delversrealm.enemy;

import com.delversrealm.companion.CompanionEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Has no weapon against anybody; it mends the others (see DungeonFight) and keeps out of reach. Some also make them faster. */
public class Acolyte extends DungeonMonster {
	private static final double QUICKENS_WITHIN = 8.0;

	private final boolean quickens;

	public Acolyte(EntityType<? extends Acolyte> type, Level level, Look look, boolean quickens) {
		super(type, level, look);
		this.quickens = quickens;
		this.xpReward = 8;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 8.0f, 1.0, 1.15));
			this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, CompanionEntity.class, 5.0f, 1.0, 1.15));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.ATTACK_DAMAGE, 2.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25);
	}

	/** The dungeon makes a healer swing when it heals: that is when the staff is raised. */
	@Override
	public void swing(InteractionHand hand) {
		super.swing(hand);
		startAction(Action.HEAL, 20, 8);
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (!quickens) {
			return;
		}
		for (DungeonMonster m : level.getEntitiesOfClass(DungeonMonster.class, this.getBoundingBox().inflate(QUICKENS_WITHIN), m -> m != this && m.isAlive() && !(m instanceof Boss))) {
			m.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1));
			Sparks.line(level, this.getEyePosition(), m.getBoundingBox().getCenter());
		}
	}
}
