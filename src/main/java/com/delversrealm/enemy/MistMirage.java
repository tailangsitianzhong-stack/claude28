package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/**
 * One of the shapes the sovereign of the mist stands behind the lanterns in: all but one are empty. Which one holds the sovereign
 * shows only in the hand that holds the great lantern. Nothing touches it, and it does nothing.
 */
public class MistMirage extends DungeonMonster {
	public MistMirage(EntityType<? extends MistMirage> type, Level level, Look look) {
		super(type, level, look);
		this.setNoGravity(true);
	}

	/** The one with the sovereign in it holds its lantern as the sovereign does, the others in the other hand. */
	public void show(boolean real) {
		startAction(real ? Action.GUARD : Action.POSE_FAKE, Integer.MAX_VALUE, 0);
	}

	@Override
	protected void registerGoals() {}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean canBeSeenByAnyone() {
		return false;
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {}

	@Override
	public void die(DamageSource source) {}
}
