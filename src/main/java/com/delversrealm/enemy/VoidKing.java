package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.sound.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Void King of a Thousand Eyes, forty blocks tall, wherever he stands: {@link VoidGiant} looks out of his pit, {@link VoidTitan} has room for
 * all of him. This entity stands at the foot of the axis of his body and never leaves that place; he is hit at his face and his hands, which are
 * {@link VoidPart entities of their own} and follow his animations (see {@link VoidTrack}).
 */
public abstract class VoidKing extends DungeonMonster {
	/** How many times as large as his model he is. */
	public static final float SIZE = 4.0f;
	/** Degrees he turns at most, and in a tick. */
	private static final float TURNS = 26.0f;
	protected static final float TURN = 2.4f;
	/** Those that begin anew when they are over, and after how many ticks. */
	private static final int LOOP = 60;

	protected Hollow hollow;
	private Vec3 home;
	private final List<VoidPart> parts = new ArrayList<>();
	/** Degrees he has turned to his right, and is going to. */
	protected float turn;
	protected float aim;
	protected LivingEntity prey;
	private boolean doomed;
	protected boolean spent;

	protected VoidKing(EntityType<? extends VoidKing> type, Level level) {
		super(type, level, new Look(SoundEvents.WARDEN_HURT, SoundEvents.WARDEN_DEATH, 0.0, 0.0f, "void"));
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	/** He is there, with that much health, and comes. */
	protected void begin(ServerLevel level, Hollow hollow, Vec3 home, double health, Action comes, int ticks, EntityType<VoidPart> hand) {
		this.hollow = hollow;
		this.home = home;
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		this.setHealth(this.getMaxHealth());
		this.setPersistenceRequired();
		this.snapTo(home.x, home.y, home.z, 180.0f, 0.0f);
		face();
		startAction(comes, ticks, 0);
		level.addFreshEntity(this);
		for (VoidPart.Which which : VoidPart.Which.values()) {
			parts.add(VoidPart.of(this, which == VoidPart.Which.FACE ? ModEnemies.VOID_FACE : hand, which, level));
		}
	}

	/** Whether he fights whoever is there. */
	protected abstract boolean reaches(Vec3 at);

	/** What he does after he has done something; every tick until he begins. */
	protected abstract void next(ServerLevel level);

	/** The animation in which nothing happens. */
	protected abstract String resting();

	/** The share of his health that this form of him does not lose. */
	protected abstract float least();

	public abstract boolean canBeHurt();

	/** Whether nothing protects that part of him now. */
	public abstract boolean isOpen(VoidPart.Which which);

	/** Somebody has hit that part of him. */
	abstract boolean throughPart(ServerLevel level, VoidPart part, DamageSource source, float damage);

	/** Whether he has lost all this form of him can lose. */
	public boolean isSpent() {
		return spent;
	}

	@Override
	protected void registerGoals() {}

	public Hollow hollow() {
		return hollow;
	}

	public List<VoidPart> parts() {
		return List.copyOf(parts);
	}

	// ---------------------------------------------------------------- where he is

	/** From steps to his right, up and behind him to a place in the world. */
	protected Vec3 world(Vec3 local) {
		return this.position().add(turned(local, turn));
	}

	protected static Vec3 turned(Vec3 local, float degrees) {
		double c = Math.cos(Math.toRadians(degrees));
		double s = Math.sin(Math.toRadians(degrees));
		return new Vec3(local.x * c - local.z * s, local.y, local.x * s + local.z * c);
	}

	/** Where that point of him is at this moment. */
	Vec3 where(String point) {
		return world(busy() ? VoidTrack.at(shownAction().animation(), point, loops(shownAction()) ? actionTicks() % LOOP : actionTicks()) : VoidTrack.at(resting(), point, this.tickCount % 80));
	}

	private static boolean loops(Action what) {
		return what == Action.PIT_DOWN_RIGHT || what == Action.PIT_DOWN_LEFT || what == Action.TIRED || what == Action.KNEEL_IDLE;
	}

	/** Where that point will be when an action has gone on for so long. */
	protected Vec3 then(Action what, String point, int ticks) {
		return VoidTrack.at(what.animation(), point, ticks);
	}

	private void face() {
		float yaw = 180.0f + turn;
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
	}

	/** Degrees he has to turn so that something of him that is there comes to where {@code at} is. */
	protected float aimed(Vec3 local, Vec3 at) {
		Vec3 way = at.subtract(this.position());
		double angle = Math.toDegrees(Math.atan2(way.x, -way.z) - Math.atan2(local.x, -local.z));
		return Mth.clamp(Mth.wrapDegrees((float) angle), -TURNS, TURNS);
	}

	/** Where that will be when he has turned as far as he is going to. */
	protected Vec3 landing(Vec3 local) {
		float now = turn;
		turn = aim;
		Vec3 at = world(local);
		turn = now;
		return at;
	}

	/** How many degrees to his right that is, if he looks straight ahead. */
	protected double angle(Vec3 at) {
		return Math.toDegrees(Math.atan2(at.x - this.getX(), this.getZ() - at.z));
	}

	/** How far that is from the line between those two. */
	protected static double off(Vec3 at, Vec3 a, Vec3 b) {
		Vec3 way = b.subtract(a);
		double t = Mth.clamp(at.subtract(a).dot(way) / way.lengthSqr(), 0.0, 1.0);
		return at.distanceTo(a.add(way.scale(t)));
	}

	// ---------------------------------------------------------------- what he does

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		if (hollow == null) { // he is nowhere but there
			this.discard();
			return;
		}
		this.setDeltaMovement(Vec3.ZERO);
		if (this.position().distanceToSqr(home) > 1.0E-4) {
			this.setPos(home);
		}
		if (prey != null && (!isFoe(prey) || prey.level() != level || !reaches(prey.position()))) {
			prey = null;
		}
		if (!busy()) {
			next(level);
		}
		turn = Mth.approach(turn, aim, busy() ? TURN : TURN / 4.0f);
		face();
		look();
	}

	/** Whether he keeps his head still now. */
	protected boolean staresAhead() {
		return false;
	}

	/** His head follows whoever he is after. */
	private void look() {
		float yaw = 0.0f;
		float nod = 0.0f;
		if (prey != null && !staresAhead()) {
			Vec3 way = prey.getEyePosition().subtract(where("eye"));
			yaw = Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(way.x, -way.z)) - turn), -35.0f, 35.0f);
			nod = (float) Mth.clamp(-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) - 15.0, 0.0, 20.0);
		}
		this.setYHeadRot(Mth.approachDegrees(this.yHeadRot, this.getYRot() + yaw, 2.0f));
		this.setXRot(Mth.approach(this.getXRot(), nod, 1.0f));
	}

	protected List<LivingEntity> foes(ServerLevel level) {
		return level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), e -> isFoe(e) && reaches(e.position()));
	}

	protected LivingEntity choose(ServerLevel level) {
		List<LivingEntity> foes = foes(level);
		List<LivingEntity> players = foes.stream().filter(Player.class::isInstance).toList();
		List<LivingEntity> of = players.isEmpty() || this.random.nextInt(5) == 0 ? foes : players;
		return of.isEmpty() ? null : of.get(this.random.nextInt(of.size()));
	}

	@Override
	protected int committed(Action what) {
		return Integer.MAX_VALUE / 2; // he turns in his own way
	}

	/** Right or left, and whether he looks out of his pit: that sounds the same. */
	@Override
	protected ModSounds.Entry own(String what) {
		return super.own(what.replace("pit_", "").replace("_right", "").replace("_left", ""));
	}

	/** One he has in common with his other form is deeper the larger he is. */
	protected abstract float depth();

	private float pitched() {
		return depth() * (0.96f + this.random.nextFloat() * 0.08f);
	}

	/** What both of his forms have: his voice, and what it is like when he strikes something. */
	void both(String what, Vec3 at, float volume) {
		sounds(what, at, volume, pitched());
	}

	@Override
	protected float getSoundVolume() {
		return loudness();
	}

	@Override
	public float getVoicePitch() {
		return pitched();
	}

	protected void thud(ServerLevel level, Vec3 at, float strength) {
		sounds(strength < 2.0f ? "thud" : "crash", at, loudness(), pitched());
		shake(at, 60.0, strength, 16);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 3, 3.0, 0.2, 3.0, 0.0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.3, at.z, 120, 3.0, 0.3, 3.0, 0.3);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, 30, 3.5, 0.2, 3.5, 0.04);
	}

	// ---------------------------------------------------------------- what he takes

	/** Like {@link ServerLevel#sendParticles}, but seen from everywhere in his rooms and not only from 32 blocks away. */
	public static void spray(ServerLevel level, ParticleOptions what, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
		level.sendParticles(what, true, false, x, y, z, count, dx, dy, dz, speed);
	}

	/** That much gets through to him. */
	protected boolean take(ServerLevel level, DamageSource source, float damage) {
		return super.hurtServer(level, source, damage);
	}

	/** Nothing of him is here: only what ends everything reaches him. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		doomed = true;
		return super.hurtServer(level, source, damage);
	}

	/** He does not fall before all is over. */
	@Override
	public void setHealth(float health) {
		float least = this.getMaxHealth() * least();
		if (this.level().isClientSide() || doomed || health > least || hollow == null) {
			super.setHealth(health);
			return;
		}
		super.setHealth(least);
		spent = true;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {}

	@Override
	protected void doPush(Entity entity) {}

	@Override
	public void knockback(double strength, double x, double z) {}

	@Override
	protected void tickHeadTurn(float yaw) {
		this.yBodyRot = this.getYRot();
	}

	/** His own box is that of a pebble, and the game takes what is so small away beyond 64 blocks or less. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 100;
	}

	/** Out of his face, while he does nothing else. */
	@Override
	public void playAmbientSound() {
		if (!busy() && this.level() instanceof ServerLevel) {
			both("idle", where("face"), loudness());
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
