package com.delversrealm.enemy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Light that falls through the roof on a marked place, a moment after the {@link JudgmentArchbishop} has marked it. */
public class LightPillar extends Entity {
	public static final float RADIUS = 1.8f;
	/** How long it is seen after it fell. */
	public static final int FADES = 12;
	private static final EntityDataAccessor<Integer> HUE = SynchedEntityData.defineId(LightPillar.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FALLS = SynchedEntityData.defineId(LightPillar.class, EntityDataSerializers.INT);
	private JudgmentArchbishop master;

	public LightPillar(EntityType<? extends LightPillar> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** @param falls ticks until it does */
	static LightPillar mark(ServerLevel level, JudgmentArchbishop master, Vec3 at, Judgment.Hue hue, int falls) {
		LightPillar pillar = ModEnemies.LIGHT_PILLAR.create(level, EntitySpawnReason.TRIGGERED);
		pillar.master = master;
		pillar.entityData.set(HUE, hue.ordinal());
		pillar.entityData.set(FALLS, falls);
		pillar.snapTo(at);
		level.addFreshEntity(pillar);
		return pillar;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HUE, 0);
		builder.define(FALLS, 16);
	}

	public Judgment.Hue hue() {
		return Judgment.Hue.values()[this.entityData.get(HUE)];
	}

	/** How much of the time until it falls is over, from 0 to 1. */
	public float ripe(float partialTick) {
		return Math.clamp((this.tickCount + partialTick) / this.entityData.get(FALLS), 0.0f, 1.0f);
	}

	/** Ticks since it fell; below zero before. */
	public float fallen(float partialTick) {
		return this.tickCount + partialTick - this.entityData.get(FALLS);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		int falls = this.entityData.get(FALLS);
		if (master == null || master.isRemoved() || !master.isAlive() || this.tickCount > falls + FADES) {
			this.discard();
		} else if (this.tickCount == falls) {
			for (LivingEntity e : master.foesAround(level, this.position(), RADIUS)) {
				master.strike(level, e, 0.8f, 0.2);
			}
			level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.4, this.getZ(), 14, 0.8, 0.5, 0.8, 0.08);
			level.sendParticles(new DustParticleOptions(hue().colour, 1.6f), this.getX(), this.getY() + 0.6, this.getZ(), 24, 0.9, 0.7, 0.9, 0.0);
			master.falls(this.position());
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
