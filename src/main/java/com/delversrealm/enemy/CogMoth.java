package com.delversrealm.enemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Flutters around whoever crosses a chasm and now and then darts at them. It hurts little, and one hit or two bring it down. */
public class CogMoth extends DungeonMonster {
	private static final int EVERY = 90;
	private static final int LENGTH = 20;
	private static final int HITS = 11;
	/** From here to there it darts, at that speed. */
	private static final int DARTS = 6;
	private static final int STOPS = 13;
	private static final double SPEED = 0.42;
	private static final double AWAY = 3.6;
	private static final double DARTS_FROM = 5.5;
	private static final double SEES = 16.0;

	private int diveIn = 50;
	private Vec3 dive = Vec3.ZERO;
	private boolean struck;
	/** Where it stays; it leaves alone who is not in there. */
	private AABB home;

	public CogMoth(EntityType<? extends CogMoth> type, Level level, Look look) {
		super(type, level, look);
		this.setNoGravity(true);
		this.xpReward = 2;
	}

	/** How far to the side of its target it circles, how high above its feet, and from how near it attacks. */
	protected double circles() {
		return AWAY;
	}

	protected double above() {
		return 1.6;
	}

	protected double dartsFrom() {
		return DARTS_FROM;
	}

	public void setHome(AABB home) {
		this.home = home;
	}

	public void dive() {
		diveIn = EVERY + this.random.nextInt(40);
		struck = false;
		dive = Vec3.ZERO;
		startAction(Action.DIVE, LENGTH, HITS);
		this.playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.7f, 1.7f);
	}

	@Override
	protected int committed(Action what) {
		return HITS - DARTS;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		LivingEntity target = this.getTarget();
		if (ticks == DARTS && target != null) {
			dive = target.getBoundingBox().getCenter().subtract(this.getBoundingBox().getCenter()).normalize().scale(SPEED);
		}
		if (ticks < DARTS || ticks > STOPS) {
			this.setDeltaMovement(this.getDeltaMovement().scale(0.6));
			return;
		}
		this.setDeltaMovement(dive);
		if (!struck && ticks >= HITS - 3) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.45, 0.35, 0.45), this::isFoe)) {
				struck = strike(level, e, 1.0f, 0.35);
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		if (busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (target != null && (!target.isAlive() || this.distanceTo(target) > SEES * 1.5 || home != null && !home.contains(target.position()))) {
			this.setTarget(null);
			target = null;
		}
		double turn = (this.tickCount + this.getId() * 37) * 0.035;
		Vec3 to;
		if (target == null) {
			Vec3 middle = home == null ? this.position() : new Vec3(home.getCenter().x, home.maxY - 7.0, home.getCenter().z);
			to = middle.add(Math.cos(turn) * 3.0, Math.sin(turn * 1.7) * 0.7, Math.sin(turn) * 3.0);
		} else {
			to = target.position().add(Math.cos(turn) * circles(), above() + Math.sin(turn * 2.3) * 0.5, Math.sin(turn) * circles());
			Vec3 way = target.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			this.yBodyRot = this.getYRot();
			this.yHeadRot = this.getYRot();
			if (--diveIn <= 0 && this.distanceTo(target) < dartsFrom() && this.hasLineOfSight(target)) {
				dive();
				return;
			}
		}
		Vec3 way = to.subtract(this.position());
		double speed = Math.min(0.24, way.length() * 0.12);
		this.setDeltaMovement(this.getDeltaMovement().scale(0.8).add(way.normalize().scale(speed * 0.2)));
		if (target == null && way.horizontalDistance() > 0.2) {
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			this.yBodyRot = this.getYRot();
			this.yHeadRot = this.getYRot();
		}
	}

	/** Its own speed is all that moves it: no walking, no friction of the floor. */
	@Override
	public void travel(Vec3 input) {
		this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
		this.calculateEntityAnimation(true);
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		this.setNoGravity(false);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.WAX_ON, this.getX(), this.getY() + 0.4, this.getZ(), 10, 0.3, 0.3, 0.3, 0.5);
		}
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (home != null) {
			output.store("home", com.mojang.serialization.Codec.DOUBLE.listOf(), java.util.List.of(home.minX, home.minY, home.minZ, home.maxX, home.maxY, home.maxZ));
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		input.read("home", com.mojang.serialization.Codec.DOUBLE.listOf(6, 6)).ifPresent(h -> home = new AABB(h.get(0), h.get(1), h.get(2), h.get(3), h.get(4), h.get(5)));
	}
}
