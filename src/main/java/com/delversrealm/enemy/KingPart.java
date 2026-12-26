package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What reaches into the room of the gaoler king once he has outgrown it. It has no life of its own: whoever hits it hits him. */
public abstract class KingPart extends DungeonMonster {
	/** Null on the client. */
	protected GaolerKing king;

	protected KingPart(EntityType<? extends KingPart> type, Level level, Look look) {
		super(type, level, look);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	/** Whether there is anything of it to be hit. */
	public abstract boolean isOut();

	/** One tick on the server. */
	protected abstract void live(ServerLevel level);

	/** Somebody has hit it, and the king has lost that much of his health. */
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
	protected String kin() {
		return "abyss_king";
	}

	@Override
	public void playAmbientSound() {}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel level) {
			if (king == null || king.isRemoved()) {
				this.discard();
				return;
			}
			this.setDeltaMovement(Vec3.ZERO);
			live(level);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (king == null || !king.isAlive() || !isOut() || source.getEntity() == king) {
			return false;
		}
		float had = king.getHealth();
		if (!king.throughPart(level, source, damage)) {
			return false;
		}
		level.broadcastDamageEvent(this, source);
		struck(had - king.getHealth());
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
