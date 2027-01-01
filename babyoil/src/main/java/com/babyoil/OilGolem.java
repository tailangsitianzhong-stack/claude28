package com.babyoil;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Bottles that stand as high as a house. It strikes the floor, and it throws. Soap is what hurts it. */
public final class OilGolem extends PathfinderMob {
	public static final float SOAP = 20;
	/** It rises so long, and lifts its arms so long before it strikes. */
	public static final int RISES = 50, LIFTS = 14, AFTER = 8;
	private static final double STRIKES = 5.5;
	private static final byte STRIKE = 70, THROW = 71;
	private static final EntityDataAccessor<Boolean> RISING = SynchedEntityData.defineId(OilGolem.class, EntityDataSerializers.BOOLEAN);

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_10);
	/** On both sides. */
	private int risen, strike, arm;
	private int rest = 40, volley;

	public OilGolem(EntityType<? extends OilGolem> type, Level level) {
		super(type, level);
		xpReward = 100;
	}

	public static AttributeSupplier attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FOLLOW_RANGE, 48).build();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(RISING, true);
	}

	// ---- for its picture

	/** 0: below the floor; 1: all of it is there. */
	public float risen(float partial) {
		return entityData.get(RISING) ? Mth.clamp((risen + partial) / RISES, 0, 1) : 1;
	}

	/** From LIFTS + AFTER down to 0. */
	public float strike(float partial) {
		return Math.max(0, strike - partial);
	}

	public float arm(float partial) {
		return Math.max(0, arm - partial);
	}

	// ---- what it does

	@Override
	public void tick() {
		super.tick();
		if (strike > 0) {
			strike--;
		}
		if (arm > 0) {
			arm--;
		}
		if (entityData.get(RISING)) {
			risen++;
		}
		if (!(level() instanceof ServerLevel level) || !isAlive()) {
			return;
		}
		if (entityData.get(RISING)) {
			if (risen % 4 == 1) {
				BlockState floor = level.getBlockState(blockPosition().below());
				if (!floor.isAir()) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), getX(), getY() + 0.1, getZ(), 60, 1.4, 0.1, 1.4, 0.2);
				}
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_BLOCK_BREAK, getSoundSource(), 2, 0.5F);
			}
			if (risen >= RISES) {
				entityData.set(RISING, false);
				level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, getSoundSource(), 3, 0.6F);
			}
		}
		PlagueData data = PlagueData.of(level);
		if (!data.boss) {
			data.boss = true;
			data.setDirty();
		}
		if (tickCount % 20 == 0) {
			for (Mob near : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(1.5))) {
				Plague.turn(near);
			}
			BlockPos at = blockPosition();
			PuddleBlock.pour(level, at);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		bar.setProgress(getHealth() / getMaxHealth());
		if (entityData.get(RISING)) {
			getNavigation().stop();
			return;
		}
		ServerPlayer player = whom(level);
		if (player == null) {
			getNavigation().stop();
			return;
		}
		getLookControl().setLookAt(player, 30, 30);
		double far = Math.hypot(player.getX() - getX(), player.getZ() - getZ());
		if (strike == AFTER) {
			strikes(level);
		}
		if (volley > 0 && volley-- % 7 == 0) {
			throwsAt(level, player);
		}
		if (strike > 0 || volley > 0) {
			getNavigation().stop();
			return;
		}
		if (--rest <= 0) {
			if (far < STRIKES - 1) {
				rest = 45;
				strike = LIFTS + AFTER;
				level.broadcastEntityEvent(this, STRIKE);
				return;
			}
			if (far > 7 && far < 30) {
				rest = 80;
				volley = getHealth() < getMaxHealth() / 2 ? 35 : 21;
				return;
			}
		}
		if (tickCount % 8 == 0) {
			if (far > 3) {
				getNavigation().moveTo(player, getHealth() < getMaxHealth() / 2 ? 1.25 : 1);
			} else {
				getNavigation().stop();
			}
		}
	}

	private @Nullable ServerPlayer whom(ServerLevel level) {
		ServerPlayer found = null;
		for (ServerPlayer player : level.players()) {
			if (player.isAlive() && !player.isSpectator() && distanceTo(player) < (found == null ? 48 : distanceTo(found))) {
				found = player;
			}
		}
		return found;
	}

	private void strikes(ServerLevel level) {
		Vec3 at = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(2.5));
		for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STRIKES, 1, STRIKES), e -> e != this && e.distanceToSqr(at) < STRIKES * STRIKES)) {
			if (one instanceof Player || one instanceof net.minecraft.world.entity.animal.golem.IronGolem && !Turned.of(one).babyoil$state().turned) {
				if (one.hurtServer(level, damageSources().mobAttack(this), 9)) {
					Vec3 away = one.position().subtract(position()).multiply(1, 0, 1).normalize();
					one.push(away.x * 0.9, 0.55, away.z * 0.9);
					one.hurtMarked = true;
				}
			}
		}
		Oil.splash(level, at, 4, false);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_GOLEM_ATTACK, getSoundSource(), 2, 0.5F);
	}

	private void throwsAt(ServerLevel level, ServerPlayer player) {
		arm = 8;
		level.broadcastEntityEvent(this, THROW);
		ItemStack stack = new ItemStack(BabyOil.OIL);
		Village.throwTo(new Thrown.Oil(level, this, stack), player.getX(), player.getY(), player.getZ(), 1.1F, 5, level, stack);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SPLASH_POTION_THROW, getSoundSource(), 1.5F, 0.5F);
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == STRIKE) {
			strike = LIFTS + AFTER;
		} else if (id == THROW) {
			arm = 8;
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ---- what is done to it

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (entityData.get(RISING) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getDirectEntity() instanceof Thrown.Oil || source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
			return false;
		}
		if (source.getDirectEntity() instanceof Thrown.Soap) {
			invulnerableTime = 0;
			Oil.foam(level, position().add(0, 2.5, 0), 3);
			return super.hurtServer(level, source, damage);
		}
		return super.hurtServer(level, source, source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) ? damage : damage / 2);
	}

	/** It falls apart at once. */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!(level() instanceof ServerLevel level) || isRemoved()) {
			return;
		}
		Vec3 middle = position().add(0, 2.5, 0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, BabyOil.BOTTLE.defaultBlockState()), middle.x, middle.y, middle.z, 260, 1, 1.6, 1, 0.3);
		Oil.drops(level, middle, 120, 1.2);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
		for (int i = 0; i < 28; i++) {
			ItemEntity bottle = new ItemEntity(level, getX() + random.nextGaussian() * 0.7, getY() + 1 + random.nextDouble() * 3.5, getZ() + random.nextGaussian() * 0.7, new ItemStack(BabyOil.OIL), random.nextGaussian() * 0.25, 0.3 + random.nextDouble() * 0.4, random.nextGaussian() * 0.25);
			bottle.setPickUpDelay(40);
			level.addFreshEntity(bottle);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, getSoundSource(), 2, 0.8F);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.SPLASH_POTION_BREAK, getSoundSource(), 3, 0.6F);
		Plague.ends(level, position(), getKillCredit() instanceof Player winner ? winner : level.getNearestPlayer(this, 64));
		bar.removeAllPlayers();
		remove(RemovalReason.KILLED);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(RISING, input.getBooleanOr("Rising", true));
	}

	@Override
	protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Rising", entityData.get(RISING));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void doPush(net.minecraft.world.entity.Entity entity) {
		if (!entityData.get(RISING)) {
			super.doPush(entity);
		}
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return SoundEvents.SKELETON_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return 0.45F;
	}

	@Override
	protected float getSoundVolume() {
		return 2;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SLIME_BLOCK_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SKELETON_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.SLIME_BLOCK_STEP, 2, 0.5F);
	}

	static List<OilGolem> all(ServerLevel level) {
		List<OilGolem> all = new java.util.ArrayList<>();
		level.getAllEntities().forEach(e -> {
			if (e instanceof OilGolem golem) {
				all.add(golem);
			}
		});
		return all;
	}
}
