package com.delversrealm.dungeon;

import com.delversrealm.sound.ModSounds;
import com.delversrealm.enemy.ModEnemies;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A lantern of the mist corridor. A player who uses or strikes it asks for it to be lit; whether it is, {@link MistHunt} says. */
public class SpiritLantern extends Entity {
	private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(SpiritLantern.class, EntityDataSerializers.BOOLEAN);
	/** Client side: the tick at which it was seen to be lit. */
	private int litAt;
	private ServerPlayer asked;

	public SpiritLantern(EntityType<? extends SpiritLantern> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static SpiritLantern stand(ServerLevel level, Vec3 at, float yaw) {
		SpiritLantern lantern = new SpiritLantern(ModEnemies.SPIRIT_LANTERN, level);
		lantern.snapTo(at.x, at.y, at.z, yaw, 0.0f);
		level.addFreshEntity(lantern);
		return lantern;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(LIT, false);
	}

	public boolean isLit() {
		return this.entityData.get(LIT);
	}

	void setLit(boolean lit) {
		this.entityData.set(LIT, lit);
	}

	/** Ticks since it was seen to be lit. */
	public float litTicks(float partialTick) {
		return this.tickCount - litAt + partialTick;
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (LIT.equals(accessor) && this.isLit()) {
			litAt = this.tickCount;
		}
	}

	/** Who has last asked for it to be lit since the last time this was called, or null. */
	ServerPlayer takeAsked() {
		ServerPlayer player = asked;
		asked = null;
		return player;
	}

	private void ask(Player player) {
		if (player instanceof ServerPlayer server && !isLit()) {
			asked = server;
			this.playSound(ModSounds.get("monster.spirit_lantern.lit"), 1.0f, 1.0f);
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		ask(player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() instanceof Player player) {
			ask(player);
		}
		return false;
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		return true;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && this.isLit() && this.random.nextInt(4) == 0) {
			this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX(), this.getY() + 1.1, this.getZ(), 0.0, 0.01, 0.0);
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
