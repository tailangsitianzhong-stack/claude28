package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What one sees of a stele at a checkpoint: dark until somebody has got there. */
public class WaypointStele extends Entity {
	private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(WaypointStele.class, EntityDataSerializers.BOOLEAN);

	/** Client side: when it was seen to be lit, or -1. */
	private int litAt = -1;

	public WaypointStele(EntityType<? extends WaypointStele> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	static WaypointStele put(ServerLevel level, BlockPos pos, Direction facing, boolean lit) {
		WaypointStele stele = new WaypointStele(ModEnemies.WAYPOINT_STELE, level);
		stele.snapTo(pos.getBottomCenter(), facing.toYRot(), 0.0f);
		stele.setLit(lit);
		level.addFreshEntity(stele);
		return stele;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(LIT, false);
	}

	void setLit(boolean lit) {
		this.entityData.set(LIT, lit);
	}

	public boolean isLit() {
		return this.entityData.get(LIT);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (LIT.equals(accessor) && isLit() && litAt < 0) {
			litAt = this.tickCount < 5 ? -1000 : this.tickCount; // it was before anybody saw it
		}
	}

	/** For how many ticks it has been lit. */
	public float litTicks(float partialTick) {
		return this.tickCount + partialTick - litAt;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
