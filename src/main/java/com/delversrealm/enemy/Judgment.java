package com.delversrealm.enemy;

import com.delversrealm.dungeon.Chancel;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The floor of the cathedral's last chamber while the {@link JudgmentArchbishop} passes judgment: all of it shines in four colours,
 * he shows one of them, and a moment later the others burn. Whoever is in the room sees it from above as long as this is there (see
 * client/SkyView). No block is changed: which colour a place has follows from numbers that server and clients both know.
 */
public class Judgment extends Entity {
	/** The four colours, in the order of the picture they are painted with. */
	public enum Hue {
		RED(0xFF4038, ChatFormatting.RED, BossEvent.BossBarColor.RED), BLUE(0x3C82FF, ChatFormatting.AQUA, BossEvent.BossBarColor.BLUE),
		VIOLET(0xB050FF, ChatFormatting.LIGHT_PURPLE, BossEvent.BossBarColor.PURPLE), YELLOW(0xFFD040, ChatFormatting.YELLOW, BossEvent.BossBarColor.YELLOW);

		public final int colour;
		public final ChatFormatting text;
		public final BossEvent.BossBarColor bar;

		Hue(int colour, ChatFormatting text, BossEvent.BossBarColor bar) {
			this.colour = colour;
			this.text = text;
			this.bar = bar;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public Block glass() {
			return switch (this) {
				case RED -> Blocks.RED_STAINED_GLASS;
				case BLUE -> Blocks.BLUE_STAINED_GLASS;
				case VIOLET -> Blocks.PURPLE_STAINED_GLASS;
				case YELLOW -> Blocks.YELLOW_STAINED_GLASS;
			};
		}
	}

	/** How the floor is divided. */
	public enum Pattern {
		/** Four quarters. */
		QUARTERS,
		/** Four triangles that meet in the middle. */
		TRIANGLES,
		/** Slanting stripes. */
		STRIPES,
		/** Five times five patches. */
		PATCHES,
		/** Rings, each of them in four pieces. */
		RINGS;

		int cell(int x, int z) {
			return switch (this) {
				case QUARTERS -> (x >= 0 ? 1 : 0) + (z >= 0 ? 2 : 0);
				case TRIANGLES -> Math.abs(x) > Math.abs(z) ? x > 0 ? 0 : 1 : z > 0 ? 2 : 3;
				case STRIPES -> Math.floorDiv(x + z + 2, 5);
				case PATCHES -> Math.floorDiv((x + REACH) * 5, 2 * REACH + 1) + 2 * Math.floorDiv((z + REACH) * 5, 2 * REACH + 1);
				case RINGS -> (int) (Math.hypot(x, z) / 4.6) + (Math.abs(x) > Math.abs(z) ? x > 0 ? 0 : 2 : z > 0 ? 1 : 3);
			};
		}
	}

	/** Of the room, from its middle to its walls. */
	public static final int REACH = 13;
	/** How long the floor takes to light up, and how long it burns. */
	public static final int LIGHTS = 14;
	public static final int BURNING = 14;
	/** Ticks until it is gone after the end: the eyes of the players need as long to come back down. */
	public static final int LEAVES = 16;

	/** Which {@link Pattern}, and in which order it has the colours. */
	private static final EntityDataAccessor<Integer> FLOOR = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.INT);
	/** When this floor appeared, when its colour was shown and when the rest of it burns: times of the game, -1 for not yet. */
	private static final EntityDataAccessor<Long> PAINTED = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> CALLED = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> BURNS = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> ENDED = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Integer> HUE = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FORWARD = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.INT);
	/** Whether the other colours grow dim as soon as one is shown: the first time he helps those who do not know him yet. */
	private static final EntityDataAccessor<Boolean> HELPS = SynchedEntityData.defineId(Judgment.class, EntityDataSerializers.BOOLEAN);

	private JudgmentArchbishop judge;

	public Judgment(EntityType<? extends Judgment> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	static Judgment begin(JudgmentArchbishop judge, Chancel chancel, boolean helps) {
		Judgment judgment = ModEnemies.JUDGMENT.create(chancel.level(), EntitySpawnReason.TRIGGERED);
		judgment.judge = judge;
		judgment.entityData.set(FORWARD, chancel.forward().get2DDataValue());
		judgment.entityData.set(HELPS, helps);
		judgment.snapTo(chancel.middle());
		chancel.level().addFreshEntity(judgment);
		return judgment;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(FLOOR, 0);
		builder.define(PAINTED, -1L);
		builder.define(CALLED, -1L);
		builder.define(BURNS, -1L);
		builder.define(ENDED, -1L);
		builder.define(HUE, 0);
		builder.define(FORWARD, 0);
		builder.define(HELPS, true);
	}

	// ---------------------------------------------------------------- what he does with it

	/** A new floor. */
	void paint(Pattern pattern, int order) {
		this.entityData.set(FLOOR, pattern.ordinal() + Pattern.values().length * order);
		this.entityData.set(CALLED, -1L);
		this.entityData.set(BURNS, -1L);
		this.entityData.set(PAINTED, this.level().getGameTime());
	}

	/** This colour is safe; the others burn after so many ticks. */
	void call(Hue hue, int limit) {
		this.entityData.set(HUE, hue.ordinal());
		this.entityData.set(CALLED, this.level().getGameTime());
		this.entityData.set(BURNS, this.level().getGameTime() + limit);
	}

	/** It is over: the eyes of the players come back down. */
	void end() {
		if (!isOver()) {
			this.entityData.set(ENDED, this.level().getGameTime());
		}
	}

	// ---------------------------------------------------------------- what everybody knows about it

	public Direction forward() {
		return Direction.from2DDataValue(this.entityData.get(FORWARD));
	}

	public Pattern pattern() {
		return Pattern.values()[this.entityData.get(FLOOR) % Pattern.values().length];
	}

	/** The colour of the block that many steps from the middle. */
	public Hue hueAt(int x, int z) {
		return hueAt(pattern(), this.entityData.get(FLOOR) / Pattern.values().length, x, z);
	}

	/** @param order one of 24 */
	public static Hue hueAt(Pattern pattern, int order, int x, int z) {
		int cell = Math.floorMod(pattern.cell(x, z), 4);
		int left = 0b1111;
		int choice = Math.floorMod(order, 24);
		for (int i = 0, ways = 6; i < 4; i++) { // the colours are dealt out one after the other
			int nth = choice / ways;
			choice %= ways;
			ways = Math.max(1, ways / Math.max(1, 3 - i));
			for (int hue = 0; hue < 4; hue++) {
				if ((left & 1 << hue) != 0 && nth-- == 0) {
					if (i == cell) {
						return Hue.values()[hue];
					}
					left &= ~(1 << hue);
					break;
				}
			}
		}
		throw new IllegalStateException(pattern + " " + order);
	}

	/** Whether the floor of the room reaches so many steps from its middle. */
	public static boolean isFloor(int x, int z) {
		return Math.abs(x) <= REACH && Math.abs(z) <= REACH && 2 * REACH - Math.abs(x) - Math.abs(z) >= REACH / 2;
	}

	/** The colour somebody stands on, or null beside the floor. */
	public Hue under(Vec3 at) {
		int x = Mth.floor(at.x) - Mth.floor(this.getX());
		int z = Mth.floor(at.z) - Mth.floor(this.getZ());
		return isFloor(x, z) ? hueAt(x, z) : null;
	}

	/** The colour he shows, or null while he does not show any. */
	public Hue called() {
		return this.entityData.get(CALLED) < 0 ? null : Hue.values()[this.entityData.get(HUE)];
	}

	public boolean helps() {
		return this.entityData.get(HELPS);
	}

	public boolean isOver() {
		return this.entityData.get(ENDED) >= 0;
	}

	private float since(EntityDataAccessor<Long> when, float partialTick) {
		long at = this.entityData.get(when);
		return at < 0 ? Float.NEGATIVE_INFINITY : this.level().getGameTime() - at + partialTick;
	}

	/** Ticks since this floor appeared; far below zero if there is none yet. */
	public float sincePainted(float partialTick) {
		return since(PAINTED, partialTick);
	}

	public float sinceCalled(float partialTick) {
		return since(CALLED, partialTick);
	}

	/** Ticks since the other colours began to burn; below zero before that. */
	public float sinceBurning(float partialTick) {
		return since(BURNS, partialTick);
	}

	public float sinceEnd(float partialTick) {
		return since(ENDED, partialTick);
	}

	/** Ticks between the colour and the fire. */
	int limit() {
		return (int) (this.entityData.get(BURNS) - this.entityData.get(CALLED));
	}

	/** Whether somebody is where it happens. */
	public boolean covers(Vec3 at) {
		return isFloor(Mth.floor(at.x) - Mth.floor(this.getX()), Mth.floor(at.z) - Mth.floor(this.getZ())) && at.y > this.getY() - 2.0 && at.y < this.getY() + Chancel.HEIGHT;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel) {
			if (judge == null || judge.isRemoved() || !judge.isAlive()) {
				end();
			}
			if (isOver() && sinceEnd(0.0f) >= LEAVES) {
				this.discard();
			}
			return;
		}
		float burning = sinceBurning(0.0f);
		if (burning >= 0 && burning < BURNING) {
			flames(burning);
		}
	}

	/** Fire out of all the floor but that colour. Everybody makes their own: it would be too much to send. */
	private void flames(float burning) {
		Hue safe = called();
		for (int x = -REACH; x <= REACH; x++) {
			for (int z = -REACH; z <= REACH; z++) {
				if (!isFloor(x, z) || hueAt(x, z) == safe || this.random.nextInt(burning < 3 ? 1 : 3) != 0) {
					continue;
				}
				double up = this.random.nextDouble() * 0.4;
				this.level().addParticle(this.random.nextInt(9) == 0 ? ParticleTypes.LAVA : ParticleTypes.FLAME, this.getX() + x + this.random.nextDouble() - 0.5, this.getY() + 0.1 + up,
						this.getZ() + z + this.random.nextDouble() - 0.5, 0.0, 0.12 + this.random.nextDouble() * 0.2, 0.0);
			}
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128.0 * 128.0;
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
