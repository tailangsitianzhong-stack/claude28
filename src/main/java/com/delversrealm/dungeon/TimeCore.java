package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * A core of time that flies around the {@link com.delversrealm.enemy.ClockworkRegent}. Where it is follows from the time alone, on
 * the server as on the client, so that it flies smoothly and is hit where it is seen. Only a {@link CannonBall} breaks it.
 */
public class TimeCore extends Entity {
	private static final EntityDataAccessor<Vector3fc> CENTRE = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Float> ANGLE = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.FLOAT);
	/** Radians a tick; below zero: the other way round. */
	private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> NUMBER = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.LONG);
	/** When it was shot, or -1. */
	private static final EntityDataAccessor<Long> SHOT = SynchedEntityData.defineId(TimeCore.class, EntityDataSerializers.LONG);

	/** Its middle is so high above its place. */
	public static final double MIDDLE = 0.625;
	/** How near the middle of a cannon ball has to come. */
	static final double HIT = 1.05;
	/** Outside of the barrier and inside of the pillars. */
	private static final double RADIUS = 6.3;
	private static final double SWAY = 0.6;
	private static final double HEIGHT = 4.6;
	private static final double BOB = 2.0;
	/** Ticks until it has come from the regent to its way. */
	private static final double LEAVES = 25.0;
	private static final int BREAKS = 12;

	public TimeCore(EntityType<? extends TimeCore> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	public static TimeCore fly(ServerLevel level, Vec3 centre, double angle, double speed, int number) {
		TimeCore core = new TimeCore(ModEnemies.TIME_CORE, level);
		core.entityData.set(CENTRE, centre.toVector3f());
		core.entityData.set(ANGLE, (float) angle);
		core.entityData.set(SPEED, (float) speed);
		core.entityData.set(NUMBER, number);
		core.entityData.set(BORN, level.getGameTime());
		core.snapTo(core.at(level.getGameTime()));
		level.addFreshEntity(core);
		return core;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CENTRE, new Vector3f());
		builder.define(ANGLE, 0.0f);
		builder.define(SPEED, 0.0f);
		builder.define(NUMBER, 0);
		builder.define(BORN, 0L);
		builder.define(SHOT, -1L);
	}

	/** Where it is at a time of the game. */
	public Vec3 at(double time) {
		double t = Math.max(0.0, time - this.entityData.get(BORN));
		double angle = this.entityData.get(ANGLE) + this.entityData.get(SPEED) * t;
		double own = this.entityData.get(NUMBER) * 2.1;
		double radius = RADIUS + SWAY * Math.sin(t * 0.045 + own);
		double height = HEIGHT + BOB * Math.sin(t * 0.032 + own * 1.7);
		Vec3 centre = new Vec3(this.entityData.get(CENTRE));
		Vec3 there = centre.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
		double out = Mth.clamp(t / LEAVES, 0.0, 1.0);
		return out >= 1.0 ? there : centre.add(0.0, 4.5, 0.0).lerp(there, out * (2.0 - out));
	}

	public Vec3 middle() {
		return this.position().add(0.0, MIDDLE, 0.0);
	}

	public boolean isShot() {
		return this.entityData.get(SHOT) >= 0;
	}

	/** Ticks since it was shot, or -1. */
	public float shotTicks(float partialTick) {
		return isShot() ? Math.max(0.0f, this.level().getGameTime() - this.entityData.get(SHOT) + partialTick) : -1.0f;
	}

	void shoot(ServerLevel level) {
		if (isShot()) {
			return;
		}
		this.entityData.set(SHOT, level.getGameTime());
		Vec3 middle = middle();
		level.sendParticles(ParticleTypes.END_ROD, middle.x, middle.y, middle.z, 40, 0.3, 0.3, 0.3, 0.2);
		level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, 2, 0.2, 0.2, 0.2, 0.0);
		this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 4.0f, 0.7f);
		this.playSound(SoundEvents.BELL_BLOCK, 3.0f, 1.4f);
	}

	@Override
	public void tick() {
		super.tick();
		long now = this.level().getGameTime();
		if (!isShot()) {
			this.setPos(at(now));
		} else if (!this.level().isClientSide() && now - this.entityData.get(SHOT) >= BREAKS) {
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
