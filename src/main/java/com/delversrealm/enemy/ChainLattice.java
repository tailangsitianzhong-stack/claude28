package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Chains that shoot up through the floor along the lines of a grid, a moment after the {@link GaolerKing} has struck it: whoever
 * stands inside of a square is safe. Of two that follow each other the second has its lines through the squares of the first.
 */
public class ChainLattice extends Entity {
	/** From one line to the next. */
	public static final double GAP = 4.0;
	/** So far beside a line the chains catch whoever stands there, on top of their own width. */
	public static final double WIDE = 0.5;
	/** How long the chains are seen. */
	public static final int STAYS = 12;
	private static final double TALL = 2.2;
	private static final EntityDataAccessor<Float> HALF = SynchedEntityData.defineId(ChainLattice.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> SHIFTED = SynchedEntityData.defineId(ChainLattice.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> RISES = SynchedEntityData.defineId(ChainLattice.class, EntityDataSerializers.INT);
	private GaolerKing master;

	public ChainLattice(EntityType<? extends ChainLattice> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/**
	 * @param half  from its middle to its edge
	 * @param rises ticks until the chains come
	 */
	static ChainLattice mark(ServerLevel level, GaolerKing master, Vec3 middle, float half, boolean shifted, int rises) {
		ChainLattice lattice = ModEnemies.CHAIN_LATTICE.create(level, EntitySpawnReason.TRIGGERED);
		lattice.master = master;
		lattice.entityData.set(HALF, half);
		lattice.entityData.set(SHIFTED, shifted);
		lattice.entityData.set(RISES, rises);
		lattice.snapTo(middle);
		level.addFreshEntity(lattice);
		return lattice;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HALF, 10.0f);
		builder.define(SHIFTED, false);
		builder.define(RISES, 30);
	}

	public float half() {
		return this.entityData.get(HALF);
	}

	/** Where the first line of either direction lies, seen from the middle; the others follow every {@link #GAP}. */
	public double first() {
		double shift = this.entityData.get(SHIFTED) ? GAP / 2.0 : 0.0;
		return shift - GAP * Math.floor((half() + shift) / GAP);
	}

	/** How much of the time until the chains come is over, from 0 to 1. */
	public float ripe(float partialTick) {
		return Math.clamp((this.tickCount + partialTick) / this.entityData.get(RISES), 0.0f, 1.0f);
	}

	/** Ticks since they came; below zero before. */
	public float risen(float partialTick) {
		return this.tickCount + partialTick - this.entityData.get(RISES);
	}

	/** How far that place is from the nearest line. */
	public double beside(Vec3 at) {
		return Math.min(beside(at.x - this.getX()), beside(at.z - this.getZ()));
	}

	private double beside(double off) {
		return Math.abs(Mth.positiveModulo(off - first() + GAP / 2.0, GAP) - GAP / 2.0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		int rises = this.entityData.get(RISES);
		if (master == null || master.isRemoved() || !master.isAlive() || this.tickCount > rises + STAYS) {
			this.discard();
		} else if (this.tickCount == rises) {
			rise(level);
		}
	}

	private void rise(ServerLevel level) {
		float half = half();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(half, 0.0, half).expandTowards(0.0, TALL, 0.0), master::isFoe)) {
			if (beside(e.position()) < WIDE + e.getBbWidth() / 2.0 && master.strike(level, e, 1.1f, 0.0)) {
				e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1), master);
			}
		}
		for (double line = first(); line <= half; line += GAP) {
			for (double along = -half; along <= half; along += 2.0) {
				double wobble = (this.random.nextDouble() - 0.5) * 2.0;
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + line, this.getY() + 0.2, this.getZ() + along + wobble, 1, 0.1, 0.2, 0.1, 0.03);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX() + along + wobble, this.getY() + 0.2, this.getZ() + line, 1, 0.1, 0.2, 0.1, 0.03);
			}
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 64.0 * 64.0;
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
