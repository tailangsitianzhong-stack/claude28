package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What one sees of the gate under the throne (see {@link SealedThrone}): it rises out of the floor, and a key opens it. */
public class SealedGate extends Entity {
	public enum State { SHUT, UNLOCKING, OPEN }

	/** Ticks until it is out of the floor, and until its chains are gone and it may open. */
	public static final int RISES = 60;
	public static final int UNLOCKS = 52;
	/** From then on its doors are no longer in the way. */
	public static final int OPENS = 30;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(SealedGate.class, EntityDataSerializers.INT);

	/** Server side: who is told when a key is used on it. */
	private SealedThrone throne;
	/** When it was seen to begin what it does; long ago if it did before anybody saw it. */
	private int since;

	public SealedGate(EntityType<? extends SealedGate> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	static SealedGate raise(ServerLevel level, SealedThrone throne, Vec3 at, Direction facing) {
		SealedGate gate = new SealedGate(ModEnemies.SEALED_GATE, level);
		gate.throne = throne;
		gate.snapTo(at.x, at.y, at.z, facing.toYRot(), 0.0f);
		level.addFreshEntity(gate);
		return gate;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(STATE, 0);
	}

	public State state() {
		return State.values()[Math.clamp(this.entityData.get(STATE), 0, 2)];
	}

	void state(State state) {
		if (state() != state) {
			this.entityData.set(STATE, state.ordinal());
			since = this.tickCount;
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (STATE.equals(accessor) && this.level().isClientSide()) {
			since = this.tickCount < 5 ? -1000 : this.tickCount;
		}
	}

	/** Ticks since it is in its present state. */
	public float ticks(float partialTick) {
		return this.tickCount - since + partialTick;
	}

	/** How far it is out of the floor, from 0 to 1. */
	public float risen(float partialTick) {
		return state() != State.SHUT ? 1.0f : Mth.clamp((this.tickCount + partialTick) / RISES, 0.0f, 1.0f);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (state() != State.SHUT || risen(0.0f) < 1.0f || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server && throne != null) {
			throne.touched(server, player.getItemInHand(hand));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved() && state() == State.SHUT;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {}
}
