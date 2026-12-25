package com.delversrealm.enemy;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.dungeon.Bestiary;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A monster of one of the dungeons or of the realms beyond them. Its attacks are actions with a wind-up: the animation starts, and only when the blow
 * of the animation falls does it hurt, so that it can be stepped out of. It stands still while doing that and stops
 * turning shortly before the blow.
 */
public abstract class DungeonMonster extends Monster {
	/** Everything a monster can be seen doing; the names are those of the animations. */
	public enum Action {
		ATTACK, SHOOT, HEAL, SLASH, JUDGMENT, SLAM, SUMMON, GORE, CANNON, STOMP, SPAWN, THRUST, TIDE, BREATH, DASH, FLURRY, REAP, BLOOM, LEAP, CHARGE, CAST, ROOTS, WAVE,
		DIVE, SWING, TOLL, GEARS, POSE, GUARD, UNLEASH, STAGGER, BIND, BURST, SANDSTORM, FADE, WEAVE, VOLLEY, BLINK, POSE_FAKE,
		/** What only the sunlit masters of the Forgotten dungeons do. */
		DIAL, SUNFALL, SUNFLARE;

		public String animation() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		/** What is shown instead by a model that has no animation of that name. */
		public Action standIn() {
			return switch (this) {
				case DIAL, SUNFLARE -> UNLEASH;
				case SUNFALL -> SUMMON;
				default -> this;
			};
		}

		/** Whether its animation starts just as the one before it ends, so that nothing is blended. */
		public boolean goesOn() {
			return this == GUARD || this == UNLEASH || this == STAGGER;
		}
	}

	/** So many actions there can be at most. */
	private static final int MOST = 64;
	/** Which action started last: a running number times {@link #MOST}, plus the action. */
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(DungeonMonster.class, EntityDataSerializers.INT);
	/** Whether it belongs to a dungeon that was opened with a sunlit key. */
	private static final EntityDataAccessor<Boolean> SUNLIT = SynchedEntityData.defineId(DungeonMonster.class, EntityDataSerializers.BOOLEAN);
	/** Ticks before the blow during which the monster no longer turns after its target. */
	private static final int COMMITTED = 4;

	private Action action;
	private int actionTicks;
	private int actionLength;
	private int blowAt;
	private float lockedYaw;
	/** Client side: the tick at which the current action was first seen. */
	private int actionSeenAt = -1000;

	private final Look look;
	/** When it last drew life: one blow does so once, however many it hits. */
	private int drankAt = -1;

	protected DungeonMonster(EntityType<? extends DungeonMonster> type, Level level, Look look) {
		super(type, level);
		this.look = look;
		if (this.getAttributeBaseValue(Attributes.WATER_MOVEMENT_EFFICIENCY) > 0) { // at home in the water: it does not walk around it
			this.setPathfindingMalus(PathType.WATER, 0.0f);
			this.setPathfindingMalus(PathType.WATER_BORDER, 0.0f);
		}
	}

	// ------------------------------------------------- what of its dungeon's theme it is proof against

	@Override
	public boolean fireImmune() {
		return Immunity.BURNING.covers(this) || super.fireImmune();
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return !(effect.is(MobEffects.SLOWNESS) && Immunity.BINDING.covers(this)) && super.canBeAffected(effect);
	}

	@Override
	public void makeStuckInBlock(BlockState state, Vec3 speed) {
		if (!Immunity.BINDING.covers(this)) {
			super.makeStuckInBlock(state, speed);
		}
	}

	@Override
	public void knockback(double strength, double x, double z) {
		if (!Immunity.LAUNCH.covers(this)) {
			super.knockback(strength, x, z);
		}
	}

	@Override
	public boolean isPushedByFluid() {
		return !Immunity.WATER.covers(this) && super.isPushedByFluid();
	}

	@Override
	public boolean canBreatheUnderwater() {
		return Immunity.WATER.covers(this) || super.canBreatheUnderwater();
	}

	@Override
	public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
		return source.is(DamageTypeTags.IS_LIGHTNING) && Immunity.LIGHTNING.covers(this) || super.isInvulnerableTo(level, source);
	}

	@Override
	public void thunderHit(ServerLevel level, LightningBolt bolt) {
		if (!Immunity.LIGHTNING.covers(this)) {
			super.thunderHit(level, bolt);
		}
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return look.hurt();
	}

	@Override
	protected SoundEvent getDeathSound() {
		return look.death();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, 0);
		builder.define(SUNLIT, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (isSunlit()) {
			output.putBoolean("sunlit", true);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(SUNLIT, input.getBooleanOr("sunlit", false));
	}

	public void setSunlit() {
		this.entityData.set(SUNLIT, true);
	}

	public boolean isSunlit() {
		return this.entityData.get(SUNLIT);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (ACTION.equals(accessor) && this.level().isClientSide() && this.entityData.get(ACTION) != 0) {
			actionSeenAt = this.tickCount;
		}
	}

	/** The action last started, or null if there was none yet. */
	public Action shownAction() {
		int value = this.entityData.get(ACTION);
		return value == 0 ? null : Action.values()[value % MOST];
	}

	/** Ticks since that action was seen to start. */
	public float shownActionTicks(float partialTick) {
		return this.tickCount - actionSeenAt + partialTick;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, CompanionEntity.class, true));
	}

	public boolean busy() {
		return action != null;
	}

	/** Whether it is just doing this. */
	protected boolean isDoing(Action what) {
		return action == what;
	}

	/** Ticks since the current action started. */
	protected int actionTicks() {
		return actionTicks;
	}

	/** Starts an action of {@code length} ticks whose effect comes after {@code blow} ticks. */
	public void startAction(Action what, int length, int blow) {
		if (this.level().isClientSide()) {
			return;
		}
		action = what;
		actionTicks = 0;
		actionLength = length;
		blowAt = blow;
		lockedYaw = this.getYRot();
		this.entityData.set(ACTION, (this.entityData.get(ACTION) / MOST + 1) * MOST + what.ordinal());
	}

	/** Breaks off whatever it is doing. */
	protected void stopAction() {
		action = null;
		this.entityData.set(ACTION, 0);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (look.smoke() > 0 && this.level().isClientSide() && this.isAlive() && this.shownAction() != Action.SPAWN && this.random.nextInt(5) == 0) {
			// chimneys and flames: the models leave the smoke to the game
			this.level().addParticle(ParticleTypes.SMOKE, this.getX() + (this.random.nextDouble() - 0.5) * this.getBbWidth() * 0.5,
					this.getY() + look.smoke(), this.getZ() + (this.random.nextDouble() - 0.5) * this.getBbWidth() * 0.5, 0.0, 0.03, 0.0);
		}
		if (isSunlit() && this.level().isClientSide() && this.isAlive() && !this.isInvisible() && this.random.nextInt(this.getBbWidth() > 1.2f ? 3 : 7) == 0) {
			this.level().addParticle(ParticleTypes.WAX_ON, this.getRandomX(0.7), this.getRandomY(), this.getRandomZ(0.7), 0.0, 0.6, 0.0);
		}
		if (this.isAlive() && this.tickCount % 20 == 0) {
			Bestiary.show(this);
		}
		if (action == null || !(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		actionTicks++;
		this.getNavigation().stop();
		LivingEntity target = this.getTarget();
		if (actionTicks < blowAt - committed(action) && target != null) {
			Vec3 way = target.position().subtract(this.position());
			lockedYaw = (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0);
		}
		this.setYRot(lockedYaw);
		this.yBodyRot = lockedYaw;
		this.yHeadRot = lockedYaw;
		windUp(level, action, actionTicks);
		if (actionTicks == blowAt) {
			blow(level, action);
		}
		if (actionTicks >= actionLength) {
			if (action == Action.SPAWN) {
				this.entityData.set(ACTION, 0); // so that nobody who comes later sees it appear again
			}
			action = null;
		}
	}

	/** Ticks before the blow from which on it no longer turns. */
	protected int committed(Action what) {
		return COMMITTED;
	}

	/** Called every tick of an action, to warn of what is coming. */
	protected void windUp(ServerLevel level, Action what, int ticks) {}

	/** The moment an action takes effect. */
	protected void blow(ServerLevel level, Action what) {}

	/** Whether an attack of this monster should hurt it: players, companions and whoever it is after. */
	boolean isFoe(LivingEntity e) {
		if (e == this || !e.isAlive() || e instanceof DungeonMonster) {
			return false;
		}
		if (e instanceof Player player) {
			return !player.isCreative() && !player.isSpectator();
		}
		if (e instanceof CompanionEntity companion) {
			return !companion.isDowned();
		}
		return e == this.getTarget();
	}

	/** The foes within {@code range} blocks (from hitbox edge to hitbox centre) and {@code halfArc} degrees of where it faces. */
	protected List<LivingEntity> foesInFront(ServerLevel level, double range, double halfArc) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		double reach = range + this.getBbWidth() / 2.0;
		return level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range, 2.0, range), e -> {
			if (!isFoe(e)) {
				return false;
			}
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double distance = way.length();
			return distance <= reach && this.hasLineOfSight(e)
					&& (distance < this.getBbWidth() / 2.0 + 0.5 || way.normalize().dot(facing) >= Math.cos(Math.toRadians(halfArc)));
		});
	}

	/** A point {@code ahead} blocks in front of it and {@code side} blocks to its right, at its feet. */
	protected Vec3 before(double ahead, double side) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		return this.position().add(facing.scale(ahead)).add(new Vec3(-facing.z, 0.0, facing.x).scale(side));
	}

	/** Where a missile leaves its weapon; closer if there is a wall in the way or {@code target} stands nearer than that. */
	protected Vec3 muzzle(ServerLevel level, LivingEntity target, double ahead, double side, double up) {
		Vec3 body = this.position().add(0.0, up, 0.0);
		Vec3 tip = before(Math.min(ahead, Math.max(0.3, this.distanceTo(target) - 0.8)), side).add(0.0, up, 0.0);
		HitResult wall = level.clip(new ClipContext(body, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return wall.getType() == HitResult.Type.MISS ? tip : body.lerp(wall.getLocation(), 0.8);
	}

	/** The foes standing within {@code radius} blocks of {@code centre}, on the ground there or a little above or below. */
	protected List<LivingEntity> foesAround(ServerLevel level, Vec3 centre, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(radius + 1.0, 3.0, radius + 1.0),
				e -> isFoe(e) && e.position().subtract(centre).horizontalDistance() <= radius && Math.abs(e.getY() - centre.y) < 2.5);
	}

	/**
	 * The foes over whom a ring on the floor passes that has just grown by {@code step} to this radius; whoever is in the
	 * air is not among them.
	 */
	protected List<LivingEntity> foesOnRing(ServerLevel level, Vec3 centre, double radius, double step) {
		return foesAround(level, centre, radius + 0.3).stream()
				.filter(e -> e.position().subtract(centre).horizontalDistance() >= radius - step - 0.3 && e.onGround() && this.hasLineOfSight(e)).toList();
	}

	/** Marks a circle on the floor: something is about to happen there. */
	protected static void ring(ServerLevel level, ParticleOptions particle, Vec3 centre, double radius) {
		int points = (int) Math.round(radius * 8.0);
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2.0 * i / points;
			level.sendParticles(particle, centre.x + Math.cos(angle) * radius, centre.y + 0.15, centre.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** One hit with {@code strength} times the attack damage that pushes by {@code push}; it mends those who thirst for it. */
	protected boolean strike(ServerLevel level, LivingEntity target, float strength, double push) {
		float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) * strength;
		boolean hurt = target.hurtServer(level, this.damageSources().mobAttack(this), damage);
		if (hurt && look.thirst() > 0 && this.isAlive() && drankAt != this.tickCount) {
			drankAt = this.tickCount;
			this.heal(damage * look.thirst());
			Blood.drain(level, target, this);
		}
		if (hurt && push > 0) {
			target.knockback(push, this.getX() - target.getX(), this.getZ() - target.getZ());
			target.hurtMarked = true;
		}
		return hurt;
	}

	/** Walks up to the target like any melee monster, but starts an action instead of hitting at once. */
	protected static class SwingGoal extends MeleeAttackGoal {
		/** Whether an action has kept it where it was since it last set out. */
		private boolean held;
		private final double pace;
		private final DungeonMonster monster;
		private final Runnable swing;
		private final int interval;

		SwingGoal(DungeonMonster monster, double speed, int interval, Runnable swing) {
			super(monster, speed, true);
			this.pace = speed;
			this.monster = monster;
			this.swing = swing;
			this.interval = interval;
		}

		/** Vanilla hardly ever looks for a new way to somebody who stands still: after an action it would stay where it is, for seconds at times. */
		@Override
		public void tick() {
			super.tick();
			LivingEntity target = monster.getTarget();
			if (monster.busy()) {
				held = true;
			} else if (held && target != null) {
				held = false;
				if (monster.getNavigation().isDone() && !monster.isWithinMeleeAttackRange(target)) {
					monster.getNavigation().moveTo(target, pace);
				}
			}
		}

		@Override
		protected void checkAndPerformAttack(LivingEntity target) {
			if (!monster.busy() && this.canPerformAttack(target)) {
				this.resetAttackCooldown();
				swing.run();
			}
		}

		@Override
		protected int getAttackInterval() {
			return this.adjustedTickDelay(interval);
		}
	}
}
