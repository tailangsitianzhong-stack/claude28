package com.delversrealm.dungeon;

import com.delversrealm.companion.CompanionEntity;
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

/** A holy brazier or a stand for its light, see {@link HolyFires}: touched with either hand, it asks them what comes of it. */
public class FirePlace extends Entity {
	/** What was last done to it. */
	public enum Act { REST, TAKEN, LIT, DOUSED }

	/** Whoever keeps the button of the mouse down touches it every four ticks, which counts only once. */
	private static final int HELD = 6;
	/** Counts up by four every time, so that the same thing can happen twice. */
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(FirePlace.class, EntityDataSerializers.INT);
	/** How far it lights the floor while it burns. */
	private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(FirePlace.class, EntityDataSerializers.FLOAT);

	private HolyFires fires;
	private int touched = -HELD;
	/** The tick at which that was done, or seen to be done. */
	private int since;

	public FirePlace(EntityType<? extends FirePlace> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static FirePlace stand(HolyFires fires, EntityType<FirePlace> type, Vec3 at) {
		FirePlace place = new FirePlace(type, fires.level());
		place.fires = fires;
		place.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		fires.level().addFreshEntity(place);
		return place;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(ACT, 0);
		builder.define(RADIUS, 5.0f);
	}

	public boolean isStand() {
		return this.getType() == ModEnemies.LIGHT_STAND;
	}

	public Act act() {
		return Act.values()[this.entityData.get(ACT) & 3];
	}

	/** Whether it is a stand that burns. */
	public boolean isLit() {
		return act() == Act.LIT;
	}

	public float radius() {
		return this.entityData.get(RADIUS);
	}

	/** Ticks since that was done to it. */
	public float ticks(float partialTick) {
		return this.tickCount - since + partialTick;
	}

	private void act(Act act) {
		since = this.tickCount;
		this.entityData.set(ACT, (this.entityData.get(ACT) & ~3) + 4 | act.ordinal());
	}

	void take() {
		act(Act.TAKEN);
	}

	void light(double radius) {
		this.entityData.set(RADIUS, (float) radius);
		act(Act.LIT);
	}

	void douse() {
		act(Act.DOUSED);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (ACT.equals(accessor) && this.level().isClientSide()) {
			since = this.tickCount == 0 ? -1000 : this.tickCount; // what was so before it came into sight is not seen to begin
		}
	}

	private void touch(Player player) {
		if (player instanceof ServerPlayer server && fires != null && !server.isSpectator()) {
			boolean held = this.tickCount - touched < HELD;
			touched = this.tickCount;
			if (!held) {
				fires.touch(this, server);
			}
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		touch(player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getDirectEntity() instanceof Player player) { // not with what one shoots
			touch(player);
		}
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && (!isStand() || isLit()) && this.random.nextInt(3) == 0) {
			double spread = isStand() ? 0.25 : 0.7;
			this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX() + (this.random.nextDouble() - 0.5) * spread, this.getY() + (isStand() ? 2.1 : 1.9),
					this.getZ() + (this.random.nextDouble() - 0.5) * spread, 0.0, 0.03, 0.0);
		}
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	/** People walk around the braziers; nothing stops the light eater. */
	@Override
	public boolean canBeCollidedWith(Entity other) {
		return !isStand() && (other instanceof Player || other instanceof CompanionEntity);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 64.0 * 64.0;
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
