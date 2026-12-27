package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Violet light on the floor that shows what the {@link VoidKing}, or the {@link VoidLord}, is about to hit, or a wave that runs outwards after he did. */
public class VoidMark extends Entity {
	public enum Shape {
		/** Up to {@link #a()} blocks away. */
		CIRCLE,
		/** From {@link #a()} to {@link #b()} blocks away, from {@link #c()} to {@link #d()} degrees to the right of where he looks, filling from the first to the last. */
		SECTOR,
		/** So many blocks to either side, and so many to the front and back. */
		BAND,
		/** A ring that grows from {@link #a()} to {@link #b()} blocks. Whoever stands in its way is hit, whoever jumps is not. */
		WAVE,
		/** A crack in the floor from {@link #a()} to {@link #b()} blocks away, {@link #c()} degrees to his right; so many blocks to either side of it light breaks out, from the near end to the far one. */
		CRACK,
		/** Where nothing hits within {@link #a()} blocks; if {@link #b()} is 0 it only looks nearly like that. */
		SAFE,
		/** The dark that closes in around {@link #a()} blocks: it rises, or sinks if {@link #b()} is 1. */
		WALL
	}

	/** Half as wide as a crack is, and how far the light in it gets in a tick. */
	/** Ticks for which the sound of something that will burst grows. */
	private static final int SEED = 24;
	public static final float CRACK_WIDE = 1.5f;
	public static final float CRACK_FAST = 2.6f;
	/** So long the light stands there. */
	public static final int CRACK_LASTS = 10;

	/** It is seen a little longer than it warns. */
	public static final int FADES = 6;
	private static final EntityDataAccessor<Integer> SHAPE = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TICKS = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> A = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> B = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> C = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> D = SynchedEntityData.defineId(VoidMark.class, EntityDataSerializers.FLOAT);

	private DungeonMonster giant;
	private float strength;
	private final Set<UUID> hit = new HashSet<>();

	public VoidMark(EntityType<? extends VoidMark> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	private static VoidMark put(ServerLevel level, DungeonMonster giant, Shape shape, Vec3 at, int ticks, double a, double b, double c, double d) {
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

	static void circle(ServerLevel level, DungeonMonster giant, Vec3 at, double radius, int ticks) {
		put(level, giant, Shape.CIRCLE, at, ticks, radius, 0.0, 0.0, 0.0);
	}

	/** A circle that bursts by itself when its time is over. */
	static void blast(ServerLevel level, DungeonMonster giant, Vec3 at, double radius, int ticks, float strength) {
		put(level, giant, Shape.CIRCLE, at, ticks, radius, 0.0, 0.0, 0.0).strength = strength;
		giant.sounds("seed.tell", at, 1.2f, (float) SEED / ticks);
	}

	static void safe(ServerLevel level, DungeonMonster giant, Vec3 at, double radius, int ticks, boolean real) {
		put(level, giant, Shape.SAFE, at, ticks, radius, real ? 1.0 : 0.0, 0.0, 0.0);
	}

	/** Belongs to nobody: whoever puts it there takes it away. */
	public static VoidMark wall(ServerLevel level, Vec3 at, double radius, int ticks) {
		return put(level, null, Shape.WALL, at, ticks, radius, 0.0, 0.0, 0.0);
	}

	/** It sinks from now on. */
	public void sink() {
		if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
			put(level, null, Shape.WALL, this.position(), this.entityData.get(TICKS), a(), 1.0, 0.0, 0.0);
			this.discard();
		}
	}

	static void sector(ServerLevel level, DungeonMonster giant, double near, double far, double from, double to, int ticks) {
		put(level, giant, Shape.SECTOR, giant.position(), ticks, near, far, from, to);
	}

	static void band(ServerLevel level, DungeonMonster giant, Vec3 at, double aside, double deep, int ticks) {
		put(level, giant, Shape.BAND, at, ticks, aside, deep, 0.0, 0.0);
	}

	static void wave(ServerLevel level, DungeonMonster giant, Vec3 at, double from, double to, int ticks, float strength) {
		put(level, giant, Shape.WAVE, at, ticks, from, to, 0.0, 0.0).strength = strength;
	}

	static void crack(ServerLevel level, DungeonMonster giant, Vec3 at, double from, double to, double degrees, int ticks, float strength) {
		put(level, giant, Shape.CRACK, at, ticks, from, to, degrees, 0.0).strength = strength;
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

	/** Ticks since what it warns of has happened; less than 0 before. */
	public float since(float partialTick) {
		return this.tickCount + partialTick - this.entityData.get(TICKS);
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
		if (shape() == Shape.WALL) {
			if (b() > 0.0f && this.tickCount > ticks) {
				this.discard();
			}
			return;
		}
		if (shape() == Shape.CIRCLE && strength > 0.0f && this.tickCount == ticks && giant != null) {
			bursts(level);
		}
		if (giant == null || giant.isRemoved() || this.tickCount > ticks + (shape() == Shape.WAVE ? 0 : shape() == Shape.CRACK ? (int) ((b() - a()) / CRACK_FAST) + CRACK_LASTS : FADES)) {
			this.discard();
		} else if (shape() == Shape.WAVE) {
			double step = (b() - a()) / ticks;
			double radius = a() + step * this.tickCount;
			for (LivingEntity e : giant.foesNear(level, this.position(), radius + 0.4)) {
				if (e.onGround() && e.position().subtract(this.position()).horizontalDistance() > radius - step - 0.4 && hit.add(e.getUUID())) {
					giant.hit(level, e, strength, this.position(), 0.5, 0.35);
				}
			}
		} else if (shape() == Shape.CRACK && this.tickCount >= ticks) {
			breaksOut(level, this.tickCount - ticks);
		}
	}

	private void bursts(ServerLevel level) {
		Vec3 at = this.position();
		for (LivingEntity e : giant.foesNear(level, at, a())) {
			giant.hit(level, e, strength, at, 0.4, 0.45);
		}
		giant.sounds("burst", at, 2.5f);
		VoidKing.spray(level, ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 2, a() * 0.3, 0.2, a() * 0.3, 0.0);
		VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.5, at.z, 30, a() * 0.4, 0.5, a() * 0.4, 0.25);
	}

	private void breaksOut(ServerLevel level, int since) {
		double near = a() + since * CRACK_FAST;
		if (near > b()) {
			return;
		}
		Vec3 way = new Vec3(Math.sin(Math.toRadians(c())), 0.0, -Math.cos(Math.toRadians(c())));
		double far = Math.min(b(), near + CRACK_FAST);
		for (LivingEntity e : giant.foesNear(level, this.position(), far + 1.0)) {
			Vec3 to = e.position().subtract(this.position());
			double along = to.x * way.x + to.z * way.z;
			double aside = Math.abs(to.x * way.z - to.z * way.x);
			if (along > near - 1.0 && along <= far + 0.5 && aside < CRACK_WIDE + e.getBbWidth() / 2.0 && hit.add(e.getUUID())) {
				giant.hit(level, e, strength, e.position().subtract(way), 0.4, 0.8);
			}
		}
		Vec3 at = this.position().add(way.scale((near + far) / 2.0));
		VoidKing.spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.3, at.z, 12, 0.8, 0.4, 0.8, 0.2);
		VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.6, at.z, 8, 0.8, 0.8, 0.8, 0.2);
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
