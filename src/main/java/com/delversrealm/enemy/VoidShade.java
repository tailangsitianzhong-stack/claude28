package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.sound.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A shape of the {@link VoidLord}: either one that runs, dashes and cuts like him, but has no shadow and is gone as soon as somebody hits it;
 * or one that he leaves behind where he dashes along, and that bursts after a while.
 */
public class VoidShade extends VoidBlade {
	/** The moment of the dash in which one that is left behind is seen. */
	private static final float STILL_AT = 8.5f;
	public static final int BURSTS = 26;
	private static final double BURST = 2.7;
	private static final EntityDataAccessor<Boolean> STILL = SynchedEntityData.defineId(VoidShade.class, EntityDataSerializers.BOOLEAN);

	private VoidLord lord;
	/** Ticks until it dashes; less than 0 while nobody has told it when. */
	private int dashIn = -1;
	private boolean dashed;
	private Vec3 comesOut;
	private int movesAt;

	public VoidShade(EntityType<? extends VoidShade> type, Level level) {
		super(type, level);
	}

	private static VoidShade put(ServerLevel level, VoidLord lord, Hollow hollow, Vec3 at, float yaw, boolean still) {
		VoidShade shade = new VoidShade(ModEnemies.VOID_SHADE, level);
		shade.lord = lord;
		shade.hollow = hollow;
		shade.prey = lord.prey;
		shade.entityData.set(STILL, still);
		shade.setPersistenceRequired();
		shade.snapTo(at.x, at.y, at.z, yaw, 0.0f);
		shade.face(yaw);
		level.addFreshEntity(shade);
		return shade;
	}

	/** One that stays where he has been and bursts. */
	static void behind(ServerLevel level, VoidLord lord, Hollow hollow, Vec3 at, float yaw) {
		put(level, lord, hollow, at, yaw, true).startAction(Action.DASH, Integer.MAX_VALUE, 0);
		VoidMark.blast(level, lord, at, BURST, BURSTS, 0.7f);
	}

	/** One that fights beside him. */
	static VoidShade beside(ServerLevel level, VoidLord lord, Hollow hollow, Vec3 at, float yaw) {
		return put(level, lord, hollow, at, yaw, false);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STILL, false);
	}

	/** Whether it is one that only stands there until it bursts. */
	public boolean isStill() {
		return this.entityData.get(STILL);
	}

	@Override
	public float shownActionTicks(float partialTick) {
		return isStill() ? STILL_AT : super.shownActionTicks(partialTick);
	}

	/** What only stands there must not sound as if it were about to dash. */
	@Override
	protected ModSounds.Entry own(String what) {
		return isStill() ? null : super.own(what);
	}

	/** Only he himself breathes. */
	@Override
	public void playAmbientSound() {}

	/** Is gone for so long, and at that tick comes to be somewhere else. */
	void vanishes(int ticks, int moves, Vec3 at) {
		comesOut = at;
		movesAt = moves;
		startAction(Action.VANISH, ticks, 0);
	}

	void appears(int around, int dashIn) {
		this.around = around;
		this.dashIn = dashIn;
		if (prey != null) {
			face(prey.position());
		}
		startAction(Action.APPEAR, VoidLord.APPEAR, 0);
	}

	/** Runs that way for a moment. */
	void leaps(Vec3 way) {
		rush(way, 0.55);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
			return;
		}
		if (lord == null || !lord.isAlive() || lord.isRemoved()) {
			pop(level);
		} else if (isStill() && this.tickCount >= BURSTS) {
			this.discard();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (!isStill()) {
			super.windUp(level, what, ticks);
		}
		if (what == Action.VANISH && ticks == movesAt) {
			this.setPos(comesOut);
		}
	}

	@Override
	protected void next(ServerLevel level) {
		if (dashed) {
			pop(level);
			return;
		}
		if (dashIn < 0) {
			return; // it still runs out of him
		}
		if (dashIn-- == 0) {
			dashed = true;
			dash();
		} else if (prey != null) {
			circle(lord.stage(), VoidLord.RING, VoidLord.CIRCLES);
			face(prey.position());
		}
	}

	void pop(ServerLevel level) {
		puff(level, this.position());
		if (!isStill()) { // what only stands there has no sounds
			sounds("shade.pop", this.position(), 2.5f);
		}
		this.discard();
	}

	/** Whoever hits it finds nothing there. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!isStill() && !isDoing(Action.VANISH) && source.getEntity() instanceof LivingEntity e && isFoe(e)) {
			pop(level);
			return true;
		}
		return false;
	}

	@Override
	public boolean isPickable() {
		return !isStill() && super.isPickable();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isStill() && super.canBeSeenAsEnemy();
	}

	@Override
	protected void doPush(Entity entity) {}
}
