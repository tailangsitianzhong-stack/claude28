package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A thing in a riddle room (see {@link RiddleRoom}): it is touched with either hand, and the room says what comes of it. */
public class RiddleProp extends Entity {
	public enum Kind {
		STATUE(1.0f, 2.5f), BUTTON(1.0f, 1.0f), DOOR(2.0f, 3.0f), LAMP(0.9f, 1.15f),
		/** What is written in the air; it cannot be touched. */
		BOARD(0.1f, 0.1f);

		final EntityDimensions size;

		Kind(float width, float height) {
			this.size = EntityDimensions.fixed(width, height);
		}
	}

	public enum Act {
		REST,
		/** Of a button: it lights up by itself. */
		SHINE,
		/** Touched, and rightly so: the statue wakes, the button goes down, the door opens, the lamp burns. */
		YES,
		/** Touched, but wrongly. */
		NO }

	/** Whoever keeps the button of the mouse down touches it every four ticks, which counts only once. */
	private static final int HELD = 6;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(RiddleProp.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(RiddleProp.class, EntityDataSerializers.INT);
	/** Counts up by four every time, so that the same thing can happen twice. */
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(RiddleProp.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Component> TEXT = SynchedEntityData.defineId(RiddleProp.class, EntityDataSerializers.COMPONENT);

	/** Server side: whose it is. */
	private RiddleRoom room;
	/** Server side: when it was last touched. */
	private int touched = -HELD;
	/** Client side: the tick at which it was seen to begin what it does. */
	private int since;

	public RiddleProp(EntityType<? extends RiddleProp> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static RiddleProp stand(RiddleRoom room, Kind kind, int look, Vec3 at, float yaw) {
		RiddleProp prop = new RiddleProp(ModEnemies.RIDDLE_PROP, room.level);
		prop.room = room;
		prop.entityData.set(KIND, kind.ordinal());
		prop.entityData.set(LOOK, look);
		prop.refreshDimensions();
		prop.snapTo(at.x, at.y, at.z, yaw, 0.0f);
		room.level.addFreshEntity(prop);
		return prop;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
		builder.define(LOOK, 0);
		builder.define(ACT, 0);
		builder.define(TEXT, Component.empty());
	}

	public Kind kind() {
		return Kind.values()[Math.clamp(this.entityData.get(KIND), 0, Kind.values().length - 1)];
	}

	/** Which of its kind it is: a colour, or for a statue what {@link #statue} says. */
	public int look() {
		return this.entityData.get(LOOK);
	}

	static int look(StatueClues.Statue statue) {
		return statue.item() | statue.eyes() << 2 | statue.turn() << 4;
	}

	public StatueClues.Statue statue() {
		return new StatueClues.Statue(look() & 3, look() >> 2 & 3, look() >> 4 & 3);
	}

	public Act act() {
		return Act.values()[this.entityData.get(ACT) & 3];
	}

	/** Whether it has done anything yet. */
	public boolean hasActed() {
		return this.entityData.get(ACT) >> 2 > 0;
	}

	void act(Act act) {
		this.entityData.set(ACT, (this.entityData.get(ACT) & ~3) + 4 | act.ordinal());
	}

	/** Ticks since it was seen to begin that. */
	public float ticks(float partialTick) {
		return this.tickCount - since + partialTick;
	}

	public Component text() {
		return this.entityData.get(TEXT);
	}

	void write(Component text) {
		this.entityData.set(TEXT, text);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (KIND.equals(accessor)) {
			this.refreshDimensions();
		} else if (ACT.equals(accessor)) {
			since = this.tickCount;
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return kind().size;
	}

	private void touch(Player player) {
		if (player instanceof ServerPlayer server && room != null && !server.isSpectator()) {
			boolean held = this.tickCount - touched < HELD;
			touched = this.tickCount;
			if (!held) {
				room.touch(this, server);
			}
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		if (kind() == Kind.BOARD) {
			return InteractionResult.PASS;
		}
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
	public boolean isPickable() {
		return !this.isRemoved() && kind() != Kind.BOARD && !(kind() == Kind.DOOR && act() == Act.YES);
	}

	/** Doors are held shut by the blocks behind them. */
	@Override
	public boolean canBeCollidedWith(Entity other) {
		return kind() != Kind.BOARD && kind() != Kind.DOOR;
	}

	/** What is written has hardly any size, and would vanish six blocks away. */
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
