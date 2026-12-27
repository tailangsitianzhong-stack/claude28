package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Violet light on the floor that shows what the {@link VoidGiant} is about to hit, or a wave that runs outwards after he did. */
public class VoidMark extends Entity {
	public enum Shape {
		/** Up to {@link #a()} blocks away. */
		CIRCLE,
		/** From {@link #a()} to {@link #b()} blocks away, from {@link #c()} to {@link #d()} degrees to the right of where he looks, filling from the first to the last. */
		SECTOR,
		/** So many blocks to either side, and so many to the front and back. */
		BAND,
		/** A ring that grows from {@link #a()} to {@link #b()} blocks. Whoever stands in its way is hit, whoever jumps is not. */
		WAVE
	}

	/** It is seen a little longer than it warns. */
	public static final int FADES = 6;
	private static final EntityDataAccessor<Integer> SHAPE = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TICKS = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> A = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> B = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> C = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> D = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);

	private VoidGiant giant;
	private float strength;
	private final Set<UUID> hit = new HashSet<>();

	public VoidMark(EntityType<? extends VoidMark> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	private static VoidMark put(ServerLevel level, VoidGiant giant, Shape shape, Vec3 at, int ticks, double a, double b, double c, double d) {
		VoidMark mark = new VoidMark(ModEnemies.VOID_MARK, level);
		mark.giant = giant;
		mark.entityData.set(SHAPE, shape.ordinal());
		mark.entityData.set(TICKS, ticks);
		mark.entityData.set(A, (float) a);
		mark.entityData.set(B, (float) b);
		mark.entityData.set(C, (float) c);
		mark.entityData.set(D, (float) d);
		mark.snapTo(at.x, at.y, at.z);
		level.addFreshEntity(mark);
		return mark;
	}

	static void circle(ServerLevel level, VoidGiant giant, Vec3 at, double radius, int ticks) {
		put(level, giant, Shape.CIRCLE, at, ticks, radius, 0.0, 0.0, 0.0);
	}

	static void sector(ServerLevel level, VoidGiant giant, double near, double far, double from, double to, int ticks) {
		put(level, giant, Shape.SECTOR, giant.position(), ticks, near, far, from, to);
	}

	static void band(ServerLevel level, VoidGiant giant, Vec3 at, double aside, double deep, int ticks) {
		put(level, giant, Shape.BAND, at, ticks, aside, deep, 0.0, 0.0);
	}

	static void wave(ServerLevel level, VoidGiant giant, Vec3 at, double from, double to, int ticks, float strength) {
		put(level, giant, Shape.WAVE, at, ticks, from, to, 0.0, 0.0).strength = strength;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SHAPE, 0);
		builder.define(TICKS, 20);
		builder.define(A, 1.0f);
		builder.define(B, 1.0f);
		builder.define(C, 0.0f);
		builder.define(D, 0.0f);
	}

	public Shape shape() {
		return Shape.values()[this.entityData.get(SHAPE)];
	}

	public float a() {
		return this.entityData.get(A);
	}

	public float b() {
		return this.entityData.get(B);
	}

	public float c() {
		return this.entityData.get(C);
	}

	public float d() {
		return this.entityData.get(D);
	}

	/** How much of its time is over, from 0 to 1. */
	public float ripe(float partialTick) {
		return Mth.clamp((this.tickCount + partialTick) / this.entityData.get(TICKS), 0.0f, 1.0f);
	}

	/** How much of it is still to be seen after that, from 1 to 0. */
	public float left(float partialTick) {
		return Mth.clamp(1.0f - (this.tickCount + partialTick - this.entityData.get(TICKS)) / FADES, 0.0f, 1.0f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		int ticks = this.entityData.get(TICKS);
		if (giant == null || giant.isRemoved() || this.tickCount > ticks + (shape() == Shape.WAVE ? 0 : FADES)) {
			this.discard();
		} else if (shape() == Shape.WAVE) {
			double step = (b() - a()) / ticks;
			double radius = a() + step * this.tickCount;
			for (LivingEntity e : giant.foesNear(level, this.position(), radius + 0.4)) {
				if (e.onGround() && e.position().subtract(this.position()).horizontalDistance() > radius - step - 0.4 && hit.add(e.getUUID())) {
					giant.hit(level, e, strength, this.position(), 0.5, 0.35);
				}
			}
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160.0 * 160.0;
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
