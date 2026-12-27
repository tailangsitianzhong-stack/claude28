package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Something of a boss that is an entity of its own: it can be hit, and what it takes he loses. It stays where he puts it and is never saved. */
public abstract class BossPart extends DungeonMonster {
	protected BossPart(EntityType<? extends BossPart> type, Level level, Look look) {
		super(type, level, look);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	/** Whose part it is; null on the client. */
	protected abstract DungeonMonster whole();

	/** It was hit: true if that hurt him. */
	protected abstract boolean pass(ServerLevel level, DamageSource source, float damage);

	/** Whether there is anything of it to be hit. */
	public abstract boolean isOut();

	/** One tick on the server. */
	protected abstract void live(ServerLevel level);

	/** Somebody has hit it, and he whose part it is has lost that much of his health. */
	protected void struck(float lost) {}

	protected void face(float yaw) {
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	@Override
	protected void registerGoals() {}

	/** It does not turn by itself. */
	@Override
	protected int committed(Action what) {
		return Integer.MAX_VALUE / 2;
	}

	@Override
	public void playAmbientSound() {}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel level) {
			if (whole() == null || whole().isRemoved()) {
				this.discard();
				return;
			}
			this.setDeltaMovement(Vec3.ZERO);
			live(level);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (whole() == null || !whole().isAlive() || !isOut() || source.getEntity() == whole()) {
			return false;
		}
		float had = whole().getHealth();
		if (!pass(level, source, damage)) {
			return false;
		}
		level.broadcastDamageEvent(this, source);
		struck(had - whole().getHealth());
		return true;
	}

	/** Whether it is seen is not up to potions. */
	@Override
	protected void updateInvisibilityStatus() {}

	@Override
	protected void tickHeadTurn(float yaw) {
		this.yBodyRot = this.getYRot();
	}

	@Override
	public boolean isPickable() {
		return !this.isInvisible() && super.isPickable();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return isOut() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	public void knockback(double strength, double x, double z) {}

	@Override
	public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
		return false;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return null;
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
	public void die(DamageSource source) {}
}
