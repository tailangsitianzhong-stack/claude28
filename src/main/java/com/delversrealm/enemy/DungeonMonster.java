package com.delversrealm.enemy;

import com.delversrealm.ally.Allies;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.item.Infusion;
import com.delversrealm.sound.ModSounds;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.delversrealm.network.ShakePayload;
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
import org.jspecify.annotations.Nullable;

/**
 * A monster of one of the dungeons or of the realms beyond them. Its attacks are actions with a wind-up: the animation starts, and only when the blow
 * of the animation falls does it hurt, so that it can be stepped out of. It stands still while doing that and stops
 * turning shortly before the blow.
 */
public abstract class DungeonMonster extends Monster {
	/** Everything a monster can be seen doing; the names are those of the animations. */
	public enum Action {
		ATTACK, SHOOT, HEAL, SLASH, JUDGMENT, SLAM, SUMMON, GORE, CANNON, STOMP, SPAWN, THRUST, TIDE, BREATH, DASH, FLURRY, REAP, BLOOM, LEAP, CHARGE, CAST, ROOTS, WAVE,
		DIVE, SWING, TOLL, GEARS, POSE, GUARD, UNLEASH, STAGGER, BIND, BURST, SANDSTORM, FADE, WEAVE, VOLLEY, BLINK, POSE_FAKE, RAM, SPLASH,
		/** What only the sunlit masters of the Forgotten dungeons do. */
		DIAL, SUNFALL, SUNFLARE,
		/** What only the abyssal masters of the dungeons of the Abyssal Kingdom do. */
		LATTICE, CROSS, GRASP,
		/** Of the gaoler king and what reaches into the room of him. */
		CHAIN, TRANSFORM, EMERGE, ROAR, SWEEP, GRAB, RETREAT, OPEN, FIRE, CLOSE,
		/** Of the archbishop of judgment. */
		RAYS, ASCEND, JUDGE_IDLE, JUDGE_CALL, DESCEND,
		/** Of the light eater. */
		DEVOUR, LUNGE, SNUFF, VANISH, APPEAR, BURNED, EXPOSED, RECOVER,
		/** Of those who hold the halls before the masters of the abyssal dungeons, see {@link Overseer}. */
		INCENSE, REFLECT,
		/** Of the void king while he looks out of his pit. */
		PIT_EMERGE, PIT_SLAM_RIGHT, PIT_SLAM_LEFT, PIT_DOWN_RIGHT, PIT_DOWN_LEFT, PIT_LIFT_RIGHT, PIT_LIFT_LEFT, PIT_SWEEP_RIGHT, PIT_SWEEP_LEFT,
		PIT_CLAP, PIT_LASER, PIT_THROW, PIT_RUBBLE, PIT_COLLAPSE,
		/** Of the void king when he stands on his feet. */
		RISE, SWEEP_RIGHT, SWEEP_LEFT, TREAD, QUAKE, RAIN, TIRED, FLINCH, KNEEL, KNEEL_IDLE, KNEEL_RISE, SHRINK,
		BEAM_READY, BEAM_AIM, BEAM_FIRE, BEAM_END,
		/** Of what is left of him in the end. */
		DELAY_SLASH, COMBO, BACKSTAB, SPLIT, COUNTER, COUNTER_HIT, STORM_RISE, STORM_IDLE, STORM_BURST, STORM_END;

		public String animation() {
			return this == TREAD ? "stomp" : name().toLowerCase(java.util.Locale.ROOT);
		}

		/** Whether its animation starts just as the one before it ends, so that nothing is blended. */
		public boolean goesOn() {
			return this == GUARD || this == UNLEASH || this == STAGGER || this == EMERGE || this == OPEN || this == FIRE
					|| this == JUDGE_IDLE || this == JUDGE_CALL || this == DESCEND || this == APPEAR || this == EXPOSED || this == RECOVER
					|| this == PIT_EMERGE || this == PIT_DOWN_RIGHT || this == PIT_DOWN_LEFT || this == PIT_LIFT_RIGHT || this == PIT_LIFT_LEFT
					|| this == RISE || this == TIRED || this == FLINCH || this == KNEEL || this == KNEEL_IDLE || this == KNEEL_RISE
					|| this == BEAM_AIM || this == BEAM_FIRE || this == BEAM_END
					|| this == BACKSTAB || this == COUNTER_HIT || this == STORM_IDLE || this == STORM_BURST || this == STORM_END;
		}

		/** Whether it is seen in the last pose of its animation until something else follows. */
		public boolean holds() {
			return this == POSE || this == TRANSFORM || this == RETREAT || this == CLOSE || this == ASCEND || this == JUDGE_CALL
					|| this == VANISH || this == BURNED || this == PIT_COLLAPSE
					|| this == PIT_SLAM_RIGHT || this == PIT_SLAM_LEFT
					|| this == SWEEP_RIGHT || this == SWEEP_LEFT || this == TREAD || this == QUAKE || this == RAIN || this == FLINCH || this == KNEEL || this == SHRINK
					|| this == BEAM_READY || this == BEAM_FIRE || this == BEAM_END
					|| this == STORM_RISE || this == STORM_BURST || this == STORM_END;
		}
	}

	/** So many actions there can be at most. */
	private static final int MOST = 256;
	/** Which action started last: a running number times {@link #MOST}, plus the action. */
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(DungeonMonster.class, EntityDataSerializers.INT);
	/** What the key was full of that opened its dungeon: 0 for nothing, else one more than the number of the {@link Infusion}. */
	private static final EntityDataAccessor<Integer> INFUSION = SynchedEntityData.defineId(DungeonMonster.class, EntityDataSerializers.INT);
	/** What rises from one of the abyssal form. */
	public static final DustParticleOptions SOUL_LIGHT = new DustParticleOptions(0xC07BFF, 1.2f);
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
		return ownOr("hurt", look.hurt());
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ownOr("death", look.death());
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return ownOr("idle", null);
	}

	/** They come in groups: one alone need not say much. */
	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	/** Not while it does something: its warnings are to be heard. */
	@Override
	public void playAmbientSound() {
		if (action == null || action == Action.GUARD) {
			super.playAmbientSound();
		}
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		if (!sounds("step", 0.94f + this.random.nextFloat() * 0.12f)) {
			super.playStepSound(pos, state);
		}
	}

	// ---------------------------------------------------------------- what it sounds like

	/** Others whose sounds it has for what neither it nor its family has one for: those who shoot with a bow all sound the same. */
	protected String kin() {
		return null;
	}

	/** Its own sound for that, or else that of its family or its kin, or null. */
	protected ModSounds.Entry own(String what) {
		for (String who : new String[] {BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).getPath(), look.family(), kin()}) {
			ModSounds.Entry sound = who == null ? null : ModSounds.find("monster." + who + "." + what);
			if (sound != null) {
				return sound;
			}
		}
		return null;
	}

	private SoundEvent ownOr(String what, SoundEvent otherwise) {
		ModSounds.Entry sound = own(what);
		return sound == null ? otherwise : sound.event();
	}

	/** How far it is heard: 1 for sixteen blocks. */
	protected float loudness() {
		return this.getBbWidth() > 1.0f ? 1.5f : 1.0f;
	}

	/** Plays its own sound for that; false if it has none. */
	protected boolean sounds(String what, float pitch) {
		ModSounds.Entry sound = own(what);
		if (sound != null) {
			this.playSound(sound.event(), loudness(), pitch);
		}
		return sound != null;
	}

	/** The same, but from somewhere else than from itself. */
	protected void soundsAt(String what, Vec3 at, float pitch) {
		ModSounds.Entry sound = own(what);
		if (sound != null) {
			this.level().playSound(null, at.x, at.y, at.z, sound.event(), this.getSoundSource(), loudness(), pitch);
		}
	}

	/** For the blow of an action, which sounds by itself if there is a sound for it: otherwise this one of the game does. */
	protected void soundsLike(Action what, SoundEvent otherwise, float volume, float pitch) {
		if (own(what.animation() + ".blow") == null) {
			this.playSound(otherwise, volume, pitch);
		}
	}

	/** The sound that grows until the blow falls. Whoever takes longer for it than others has a slower, deeper one. */
	private void warn(Action what, int blow) {
		ModSounds.Entry sound = own(what.animation() + ".tell");
		if (sound != null) {
			this.playSound(sound.event(), loudness(), pace(sound, blow));
		}
		if (blow > 0 && isInfused()) {
			ModSounds.Entry light = ModSounds.find("monster." + infusion().id + ".tell");
			this.playSound(light.event(), loudness(), pace(light, blow));
		}
	}

	private static float pace(ModSounds.Entry sound, int blow) {
		return blow <= 0 || sound.ticks() <= 0 ? 1.0f : Math.clamp((float) sound.ticks() / blow, 0.5f, 2.0f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, 0);
		builder.define(INFUSION, 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (isInfused()) {
			output.putBoolean(infusion().id, true);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		for (Infusion infusion : Infusion.values()) {
			if (input.getBooleanOr(infusion.id, false)) {
				infuse(infusion);
			}
		}
	}

	/** Makes it one of the harder form of a dungeon; with null nothing. */
	public void infuse(@Nullable Infusion infusion) {
		this.entityData.set(INFUSION, infusion == null ? 0 : infusion.ordinal() + 1);
	}

	public @Nullable Infusion infusion() {
		int number = this.entityData.get(INFUSION);
		return number == 0 ? null : Infusion.values()[number - 1];
	}

	public boolean isInfused() {
		return this.entityData.get(INFUSION) != 0;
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
		if (Allies.exist()) {
			this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Allies.type(), true));
		}
	}

	public boolean busy() {
		return action != null;
	}

	/** Whether it is just doing this. */
	public boolean isDoing(Action what) {
		return action == what;
	}

	/** Ticks since the current action started. */
	public int actionTicks() {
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
		warn(what, blow);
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
		if (isInfused() && this.level().isClientSide() && this.isAlive() && !this.isInvisible() && this.random.nextInt(this.getBbWidth() > 1.2f ? 3 : 7) == 0) {
			this.level().addParticle(infusion() == Infusion.SUN ? ParticleTypes.WAX_ON : SOUL_LIGHT, this.getRandomX(0.7), this.getRandomY(), this.getRandomZ(0.7), 0.0, 0.6, 0.0);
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
			sounds(action.animation() + ".blow", 0.96f + this.random.nextFloat() * 0.08f);
			if (isInfused()) {
				this.playSound(ModSounds.get("monster." + infusion().id + ".blow"), loudness(), 1.0f);
			}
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
		if (Allies.is(e)) {
			return Allies.isUp(e);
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

	// ---------------------------------------------------------------- for what he sends out

	List<LivingEntity> foesNear(ServerLevel level, Vec3 at, double radius) {
		return foesAround(level, at, radius);
	}

	/** One hit that throws them away from there. */
	boolean hit(ServerLevel level, LivingEntity e, float strength, Vec3 from, double push, double up) {
		if (!strike(level, e, strength, 0.0)) {
			return false;
		}
		Vec3 away = e.position().subtract(from).multiply(1.0, 0.0, 1.0);
		away = away.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, -1.0) : away.normalize();
		e.push(away.x * push, up, away.z * push);
		e.hurtMarked = true;
		return true;
	}

	/** One of its own sounds, from there and heard that many times sixteen blocks away. */
	void sounds(String what, Vec3 at, float volume) {
		sounds(what, at, volume, 0.97f + this.random.nextFloat() * 0.06f);
	}

	void sounds(String what, Vec3 at, float volume, float pitch) {
		ModSounds.Entry sound = own(what);
		if (sound == null) {
			if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
				throw new IllegalArgumentException(this.getType() + " has no sound for " + what);
			}
			return; // nobody's world is to end for a sound
		}
		loud(sound.event(), at, volume, pitch);
	}

	void loud(SoundEvent sound, Vec3 at, float volume, float pitch) {
		this.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
	}

	void shake(Vec3 at, double within, float strength, int ticks) {
		if (this.level() instanceof ServerLevel level) {
			for (ServerPlayer player : level.getPlayers(p -> p.position().closerThan(at, within))) {
				ServerPlayNetworking.send(player, new ShakePayload(strength, ticks));
			}
		}
	}

	// ----------------------------------------------------------------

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
