package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A rock as large as a hut on its way to a place that is marked from the beginning: out of the hand of the {@link VoidGiant}, or down from the
 * ceiling. This entity lies where it is going to land; where the rock itself is follows from the time, for the server and for the clients.
 */
public class VoidBoulder extends Entity {
	/** Whoever stands so near is hit. */
	public static final float RADIUS = 3.2f;
	/** A rock from the ceiling takes so long for the fall itself; before that only dust and the mark show where. */
	private static final int DROPS = 12;
	/** Where it comes from, seen from where it lands. */
	private static final EntityDataAccessor<Vector3fc> FROM = SynchedEntityData.defineId(VoidBoulder.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Integer> LANDS = SynchedEntityData.defineId(VoidBoulder.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> THROWN = SynchedEntityData.defineId(VoidBoulder.class, EntityDataSerializers.BOOLEAN);

	private VoidGiant giant;
	private boolean stays;

	public VoidBoulder(EntityType<? extends VoidBoulder> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	/** @param stays whether it lies there afterwards, so that one can hide behind it */
	private static void send(ServerLevel level, VoidGiant giant, Vec3 from, Vec3 to, int ticks, boolean thrown, boolean stays) {
		VoidBoulder rock = new VoidBoulder(ModEnemies.VOID_BOULDER, level);
		rock.giant = giant;
		rock.stays = stays;
		rock.entityData.set(FROM, from.subtract(to).toVector3f());
		rock.entityData.set(LANDS, ticks);
		rock.entityData.set(THROWN, thrown);
		rock.snapTo(to.x, to.y, to.z);
		level.addFreshEntity(rock);
	}

	static void hurl(ServerLevel level, VoidGiant giant, Vec3 from, Vec3 to, int ticks) {
		send(level, giant, from, to, ticks, true, true);
	}

	static void drop(ServerLevel level, VoidGiant giant, Vec3 to, int ticks, boolean stays) {
		send(level, giant, to.add(0.0, Hollow.HEIGHT - 2.0, 0.0), to, ticks, false, stays);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(FROM, new Vector3f());
		builder.define(LANDS, 30);
		builder.define(THROWN, false);
	}

	public float ripe(float partialTick) {
		return Mth.clamp((this.tickCount + partialTick) / this.entityData.get(LANDS), 0.0f, 1.0f);
	}

	/** Where its middle is, seen from where it lands; null while it is still in the ceiling. */
	public Vec3 rock(float partialTick) {
		Vec3 from = new Vec3(this.entityData.get(FROM));
		int lands = this.entityData.get(LANDS);
		float t = Math.min(this.tickCount + partialTick, lands);
		if (this.entityData.get(THROWN)) {
			double done = t / lands;
			return from.scale(1.0 - done).add(0.0, 1.5 + 14.0 * done * (1.0 - done), 0.0);
		}
		double done = (t - lands + DROPS) / DROPS;
		return done < 0.0 ? null : from.scale(1.0 - done * done).add(0.0, 1.5, 0.0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (giant == null || giant.isRemoved()) {
			this.discard();
			return;
		}
		int lands = this.entityData.get(LANDS);
		if (!this.entityData.get(THROWN) && this.tickCount % 4 == 0 && this.tickCount < lands - 4) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.DEEPSLATE.defaultBlockState()), this.getX(), this.getY() + 9.0, this.getZ(), 8, 1.4, 4.0, 1.4, 0.0);
		}
		if (this.tickCount >= lands) {
			land(level);
			this.discard();
		}
	}

	private void land(ServerLevel level) {
		Vec3 at = this.position();
		for (LivingEntity e : giant.foesNear(level, at, RADIUS)) {
			giant.hit(level, e, 1.1f, at, 0.9, 0.4);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_BRICKS.defaultBlockState()), at.x, at.y + 0.8, at.z, 90, 1.6, 0.6, 1.6, 0.2);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.4, at.z, 10, 1.6, 0.2, 1.6, 0.03);
		giant.loud(SoundEvents.MACE_SMASH_GROUND_HEAVY, at, 1.6f, 0.6f);
		giant.shake(at, 14.0, 0.8f, 10);
		Hollow hollow = giant.hollow();
		if (hollow != null) {
			hollow.crush(at, 2.5);
			// it breaks on whoever is below it: otherwise it would wall them in
			if (stays && level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.6, 4.0, 3.6), e -> !(e instanceof DungeonMonster)).isEmpty()) {
				hollow.rock(at);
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
