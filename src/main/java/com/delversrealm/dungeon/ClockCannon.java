package com.delversrealm.dungeon;

import com.delversrealm.sound.ModSounds;
import com.delversrealm.enemy.ModEnemies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A cannon of the clock tower. Whoever uses it sits on it, and it points where they look; it fires at the word of the client
 * (see network/CannonPayload). It rises out of the floor and sinks back into it.
 */
public class ClockCannon extends Entity {
	/** How often it was fired, so that the client sees each shot. */
	private static final EntityDataAccessor<Integer> SHOTS = SynchedEntityData.defineId(ClockCannon.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SINKING = SynchedEntityData.defineId(ClockCannon.class, EntityDataSerializers.BOOLEAN);

	/** Ticks it takes to come and to go. */
	public static final int RISES = 20;
	/** How far below the floor it starts. */
	public static final double DEPTH = 2.6;
	public static final int RELOAD = 25;
	/** How high the barrel turns, and how far from there its mouth is. */
	private static final double PIVOT = 1.375;
	private static final double MOUTH = 1.3;
	/** Its gunner looks along the barrel from so far above it. */
	private static final double EYE_ABOVE = 1.25;
	private static final float HIGHEST = -75.0f;
	private static final float LOWEST = 14.0f;
	/** The ball flies to where the gunner looks: to a core that is so many degrees from there, or else to the wall. */
	private static final double NEAR_CORE = 12.0;

	private int reload;
	private int sinks = -1;
	/** Ticks until its new gunner is told what to do: the game itself says something first. */
	private int tells = -1;
	/** Client side: when the last shot was seen, and since when it sinks. */
	private int shotAt = -1000;
	private int sinksAt = -1;

	public ClockCannon(EntityType<? extends ClockCannon> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	public static ClockCannon rise(ServerLevel level, Vec3 at, float yaw) {
		return put(new ClockCannon(ModEnemies.CLOCK_CANNON, level), level, at, yaw);
	}

	protected static <C extends ClockCannon> C put(C cannon, ServerLevel level, Vec3 at, float yaw) {
		cannon.snapTo(at.x, at.y, at.z, yaw, -20.0f);
		level.addFreshEntity(cannon);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 24, 0.7, 0.1, 0.7, 0.03);
		return cannon;
	}

	/** Back into the floor. */
	public void sink() {
		if (sinks < 0 && !this.isRemoved()) {
			this.ejectPassengers();
			sinks = 0;
			this.entityData.set(SINKING, true);
			this.playSound(ModSounds.get("monster.clock_cannon.wind"), 1.0f, 1.0f);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SHOTS, 0);
		builder.define(SINKING, false);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (SHOTS.equals(accessor) && this.entityData.get(SHOTS) > 0) {
			shotAt = this.tickCount;
		} else if (SINKING.equals(accessor) && this.entityData.get(SINKING)) {
			sinksAt = this.tickCount;
		}
	}

	/** Ticks since the last shot was seen. */
	public float shotTicks(float partialTick) {
		return this.tickCount - shotAt + partialTick;
	}

	/** How far it is out of the floor, from 0 to 1. */
	public float risen(float partialTick) {
		float up = Mth.clamp((this.tickCount + partialTick) / RISES, 0.0f, 1.0f);
		return sinksAt < 0 ? up : Math.min(up, 1.0f - Mth.clamp((this.tickCount - sinksAt + partialTick) / RISES, 0.0f, 1.0f));
	}

	public boolean isReady() {
		return this.tickCount >= RISES && !this.entityData.get(SINKING);
	}

	/** Ticks from one shot to the next. */
	public int reloads() {
		return RELOAD;
	}

	/** What its gunner is told. */
	protected String says() {
		return "dungeon.delversrealm.cannon";
	}

	/** How far one sees along its barrel. */
	protected double sight() {
		return 40.0;
	}

	public static float pitch(float looks) {
		return Mth.clamp(looks, HIGHEST, LOWEST);
	}

	// ---------------------------------------------------------------- the gunner

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (player.isSecondaryUseActive() || this.isVehicle() || player.isPassenger() || !isReady()) {
			return InteractionResult.PASS;
		}
		if (this.level() instanceof ServerLevel) {
			if (!player.startRiding(this)) {
				return InteractionResult.PASS;
			}
			tells = 3;
			reload = Math.max(reload, 5);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return passenger instanceof Player && !this.isVehicle();
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction move) {
		move.accept(passenger, this.getX(), this.getY() + PIVOT + EYE_ABOVE - passenger.getEyeHeight(), this.getZ());
	}

	/** Behind it, or beside it if there is no room. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		for (float turn : new float[] {180.0f, 90.0f, -90.0f, 0.0f}) {
			Vec3 at = this.position().add(Vec3.directionFromRotation(0.0f, passenger.getYRot() + turn).scale(1.6));
			AABB body = passenger.getDimensions(passenger.getPose()).makeBoundingBox(at);
			if (this.level().noCollision(passenger, body) && !this.level().getBlockState(BlockPos.containing(at).below()).isAir()) {
				return at;
			}
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	/** At the word of its gunner. */
	public boolean fire(ServerPlayer gunner) {
		if (this.getFirstPassenger() != gunner || reload > 0 || !isReady() || !(this.level() instanceof ServerLevel level)) {
			return false;
		}
		reload = reloads();
		this.entityData.set(SHOTS, this.entityData.get(SHOTS) + 1);
		Vec3 looks = Vec3.directionFromRotation(pitch(gunner.getXRot()), gunner.getYRot());
		Vec3 mouth = this.position().add(0.0, PIVOT, 0.0).add(looks.scale(MOUTH));
		Vec3 aim = aim(level, gunner.getEyePosition(), looks);
		launch(level, gunner, mouth, aim.subtract(mouth));
		return true;
	}

	protected void launch(ServerLevel level, ServerPlayer gunner, Vec3 mouth, Vec3 way) {
		CannonBall.fire(level, gunner, mouth, way);
		level.sendParticles(ParticleTypes.POOF, mouth.x, mouth.y - 0.3, mouth.z, 5, 0.2, 0.1, 0.2, 0.02);
		this.playSound(ModSounds.get("monster.clock_cannon.fire"), 2.0f, 1.0f);
	}

	/** The point the gunner looks at: as far away as the core next to that line, or at the wall. */
	private Vec3 aim(ServerLevel level, Vec3 eye, Vec3 looks) {
		Vec3 far = level.clip(new ClipContext(eye, eye.add(looks.scale(sight())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
		return eye.add(looks.scale(nearest(level, eye, looks, Math.max(4.0, far.distanceTo(eye)))));
	}

	/** How far away the target next to that line is; {@code away} if there is none. */
	protected double nearest(ServerLevel level, Vec3 eye, Vec3 looks, double away) {
		double best = Math.cos(Math.toRadians(NEAR_CORE));
		for (TimeCore core : level.getEntitiesOfClass(TimeCore.class, this.getBoundingBox().inflate(30.0), core -> !core.isShot())) {
			Vec3 way = core.middle().subtract(eye);
			double straight = way.normalize().dot(looks);
			if (straight > best) {
				best = straight;
				away = way.length();
			}
		}
		return away;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.getFirstPassenger() instanceof Player gunner) { // it stays as it was left
			this.setYRot(gunner.getYRot());
			this.setXRot(pitch(gunner.getXRot()));
		}
		if (this.level().isClientSide()) {
			return;
		}
		if (reload > 0 && --reload == 0 && this.isVehicle()) {
			this.playSound(ModSounds.get("monster.clock_cannon.reload"), 1.0f, 1.0f);
		}
		if (tells >= 0 && --tells < 0 && this.getFirstPassenger() instanceof ServerPlayer gunner) {
			gunner.sendSystemMessage(Component.translatable(says()), true);
		}
		if (sinks >= 0 && ++sinks > RISES) {
			this.discard();
		}
	}

	// ---------------------------------------------------------------- a thing that stands there

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		return isReady() && !this.hasPassenger(other);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	/** The game lets nobody ride what cannot be saved. It is not saved with the world, and one that comes back with its gunner goes at once. */
	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		sinks = RISES;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
