package com.delversrealm.enemy;

import com.delversrealm.block.ModBlocks;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A spike of crystal that shoots out of the floor and sinks back. It is only to look at: whoever made it does the hurting. */
public class CrystalSpike extends Entity {
	/** Ticks until it is gone; it rises in the first two and sinks in the last five. */
	private static final int LIFE = 18;
	private static final int RISES = 2;
	private static final int SINKS = 5;
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(CrystalSpike.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<BlockState> CRYSTAL = SynchedEntityData.defineId(CrystalSpike.class, EntityDataSerializers.BLOCK_STATE);

	public CrystalSpike(EntityType<? extends CrystalSpike> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** One of red crystal, {@code height} blocks high. */
	public static void grow(ServerLevel level, Vec3 floor, float height) {
		grow(level, floor, height, ModBlocks.BLOOD_CRYSTAL.defaultBlockState());
	}

	public static void grow(ServerLevel level, Vec3 floor, float height, BlockState crystal) {
		CrystalSpike spike = new CrystalSpike(ModEnemies.CRYSTAL_SPIKE, level);
		spike.snapTo(floor.x, floor.y, floor.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
		spike.entityData.set(SIZE, height);
		spike.entityData.set(CRYSTAL, crystal);
		level.addFreshEntity(spike);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SIZE, 1.0f);
		builder.define(CRYSTAL, ModBlocks.BLOOD_CRYSTAL.defaultBlockState());
	}

	public float height() {
		return this.entityData.get(SIZE);
	}

	public BlockState crystal() {
		return this.entityData.get(CRYSTAL);
	}

	/** How much of it is out of the floor, from 0 to 1. */
	public float risen(float partialTick) {
		float age = this.tickCount + partialTick;
		return Math.clamp(Math.min(age / RISES, (LIFE - age) / SINKS), 0.0f, 1.0f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide() && this.tickCount >= LIFE) {
			this.discard();
		}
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
