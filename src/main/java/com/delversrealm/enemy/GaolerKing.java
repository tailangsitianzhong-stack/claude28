package com.delversrealm.enemy;

import com.delversrealm.dungeon.Breach;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The master of the abyssal gaol. He strikes with his hammer, beats the floor and throws the chains on his back to drag somebody to
 * him. When he has lost half his health he grows until the room is too small for him, and never shrinks again: from outside
 * he breaks through its walls, looks in, reaches for everybody with his {@link GaolerHand hands} and opens {@link GaolEye eyes} in
 * the walls. From then on this entity is his head. Away from the dungeon he has no walls to break and stays as he is.
 */
public class GaolerKing extends Boss {
	/** How much larger than the models the parts of him are that come through the walls. */
	public static final float GIANT = 1.5f;
	private static final EntityDimensions HEAD = EntityDimensions.scalable(5.5f, 7.0f).withEyeHeight(3.2f);
	/** His health, as a share, at the end of his first and second phase. */
	private static final float[] ENDS = {0.5f, 0.25f, 0.0f};

	private static final int ATTACK = 26;
	private static final int ATTACKS = 14;
	private static final double HAMMER = 3.6;
	private static final int CHAIN = 40;
	private static final int THROWS = 24;
	private static final int DRAGS_TO = 33;
	private static final double CHAIN_FAR = 15.0;
	private static final double CHAIN_NEAR = 5.0;
	private static final double CHAIN_WIDE = 0.9;
	private static final int TRANSFORM = 60;
	private static final int OUTSIDE = 50;
	private static final int EMERGE = 32;
	/** When his crown meets the wall. */
	private static final int BREAKS = 5;
	private static final int ROAR = 40;
	private static final int ROARS = 16;
	/** How long the lane of his breath is marked before he even opens his mouth. */
	private static final int BREATH_WARNS = 22;
	private static final double BREATH_WIDE = 3.6;
	/** Blocks a tick. */
	private static final double BREATH_SPEED = 1.7;
	private static final int LATTICE = 72;
	/** When the chains come out of the floor. */
	public static final int LATTICE_FIRST = 32;
	public static final int LATTICE_SECOND = 56;
	/** Away from his gaol: how far they reach. */
	private static final float LATTICE_FAR = 10.0f;
	/** The iron mask lets through so much of a blow. */
	private static final float MASK = 0.5f;

	private enum Stage { SMALL, GROWING, OUTSIDE, BREAKING, GREETING, GIANT }

	private static final EntityDataAccessor<Boolean> GROWN = SynchedEntityData.defineId(GaolerKing.class, EntityDataSerializers.BOOLEAN);
	/** Where the ends of his chains are, seen from his feet; there while they are not on his back. */
	private static final EntityDataAccessor<Vector3fc> CHAINS = SynchedEntityData.defineId(GaolerKing.class, EntityDataSerializers.VECTOR3);

	private Stage stage = Stage.SMALL;
	private Breach breach;
	private boolean doomed;
	private int chainIn = 80;
	/** Somebody was dragged to him: the hammer follows. */
	private boolean follows;
	private final List<LivingEntity> dragged = new ArrayList<>();
	private int left;
	private final List<GaolerHand> hands = new ArrayList<>();
	private int handIn;
	private int hand;
	private int eyesIn;
	/** How often he has opened them. */
	private int looks;
	private int breathIn;
	private int breathWarns;
	private final Set<UUID> burnt = new HashSet<>();

	public GaolerKing(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
		this.xpReward = 250;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(GROWN, false);
		builder.define(CHAINS, new Vector3f());
	}

	/** Whether he has outgrown the room, so that only his head is here. */
	public boolean isGrown() {
		return this.entityData.get(GROWN);
	}

	/** Whether he looks in and can be fought as a giant. */
	public boolean isGiant() {
		return stage == Stage.GIANT;
	}

	/** Whether nothing hurts him because he is just growing or breaking in. */
	public boolean isChanging() {
		return stage != null && stage != Stage.SMALL && stage != Stage.GIANT;
	}

	/** The last quarter: both hands at once, more eyes, and their lines follow. */
	public boolean isFurious() {
		return phase() >= 3;
	}

	public Breach breach() {
		return breach;
	}

	public List<GaolerHand> hands() {
		return List.copyOf(hands);
	}

	/** Where his chains end, seen from his feet, or null while they hang on his back. */
	public Vec3 chains() {
		Vec3 end = new Vec3(this.entityData.get(CHAINS));
		return end.lengthSqr() < 0.01 ? null : end;
	}

	// ---------------------------------------------------------------- what the fight tells him

	/** These are the walls he can break. */
	public void holds(Breach walls) {
		breach = walls;
	}

	@Override
	public float phaseEnds(int phase) {
		return ENDS[phase - 1];
	}

	@Override
	public String phaseText(int phase) {
		return "dungeon.delversrealm.gaoler.phase" + phase;
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		super.onDungeonPhase(newPhase);
		if (newPhase >= 2 && breach != null && stage == Stage.SMALL) {
			grow();
		} else if (newPhase >= 3 && stage == Stage.GIANT) {
			eyesIn = 40;
		}
	}

	@Override
	public boolean usesRoomHazards() {
		return false;
	}

	@Override
	protected String kin() {
		return "abyss_king";
	}

	private void tell(String what) {
		for (LivingEntity e : breach.within()) {
			if (e instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.gaoler." + what).withStyle(net.minecraft.ChatFormatting.GOLD), true);
			}
		}
	}

	// ---------------------------------------------------------------- as he is at first

	@Override
	public void sweep() {
		startAction(Action.ATTACK, ATTACK, ATTACKS);
	}

	@Override
	protected boolean ripples() {
		return true;
	}

	public void chain() {
		chainIn = 130 + this.random.nextInt(40);
		dragged.clear();
		startAction(Action.CHAIN, CHAIN, THROWS);
	}

	/** Chains come up through the floor in a grid, and then once more where it was safe. */
	@Override
	public void infusedAttack() {
		follows = false;
		startAction(Action.LATTICE, LATTICE, LATTICE_FIRST);
		if (breach != null) {
			tell("lattice");
		}
	}

	private void lattice(ServerLevel level, int ticks) {
		if (ticks == 2 || ticks == LATTICE_FIRST + 2) {
			boolean second = ticks > LATTICE_FIRST;
			Vec3 middle = breach == null ? this.position() : breach.at(breach.forward(), 0.0, 0.0, 0.0);
			ChainLattice.mark(level, this, middle, breach == null ? LATTICE_FAR : (float) breach.wall(breach.forward()), second, (second ? LATTICE_SECOND : LATTICE_FIRST) - ticks);
		} else if (ticks == LATTICE_SECOND) { // the first time it is the blow of the action, and sounds by itself
			sounds("lattice.blow", 0.9f);
		}
	}

	@Override
	protected int committed(Action what) {
		return isGrown() ? Integer.MAX_VALUE / 2 : what == Action.CHAIN ? 7 : super.committed(what);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		double distance = this.distanceTo(target);
		if (follows) {
			follows = false;
			if (distance < HAMMER + 1.5) {
				sweep();
				return true;
			}
		}
		if (--chainIn <= 0 && distance > CHAIN_NEAR && distance < CHAIN_FAR && this.hasLineOfSight(target)) {
			chain();
			return true;
		}
		return false;
	}

	/** How far the chains fly before they meet a wall. */
	private double flight(ServerLevel level) {
		Vec3 from = this.position().add(0.0, 1.4, 0.0);
		HitResult wall = level.clip(new ClipContext(from, inDirection(0.0, CHAIN_FAR, 1.4), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return wall.getLocation().distanceTo(from);
	}

	private void chains(ServerLevel level, int ticks) {
		if (ticks < THROWS) {
			if (ticks % 3 == 1) {
				double far = flight(level);
				for (double away = 1.5; away <= far; away += 0.6) {
					for (int sign = -1; sign <= 1; sign += 2) {
						Vec3 at = before(away, CHAIN_WIDE * sign);
						level.sendParticles(SoulFire.BLUE, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		if (ticks == THROWS) {
			double far = flight(level);
			Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(far), this::isFoe)) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
				double ahead = way.dot(facing);
				if (ahead > 0.0 && ahead < far + 0.5 && way.subtract(facing.scale(ahead)).length() < CHAIN_WIDE + e.getBbWidth() / 2.0
						&& Math.abs(e.getY() - this.getY()) < 3.0 && this.hasLineOfSight(e) && strike(level, e, 0.5f, 0.0)) {
					dragged.add(e);
				}
			}
			Vec3 end = dragged.isEmpty() ? inDirection(0.0, far, 1.2) : dragged.get(0).getBoundingBox().getCenter();
			this.entityData.set(CHAINS, end.subtract(this.position()).toVector3f());
			return;
		}
		dragged.removeIf(e -> !e.isAlive() || e.level() != level);
		if (ticks <= DRAGS_TO) {
			Vec3 to = before(2.6, 0.0);
			for (LivingEntity e : dragged) {
				Vec3 way = to.subtract(e.position()).multiply(1.0, 0.0, 1.0);
				Vec3 pull = way.length() < 0.8 ? Vec3.ZERO : way.normalize().scale(Math.min(1.5, way.length() * 0.35));
				e.setDeltaMovement(pull.x, e.onGround() ? 0.12 : Math.min(0.0, e.getDeltaMovement().y), pull.z);
				e.hurtMarked = true;
			}
			if (!dragged.isEmpty()) {
				this.entityData.set(CHAINS, dragged.get(0).getBoundingBox().getCenter().subtract(this.position()).toVector3f());
			}
		}
		if (ticks == DRAGS_TO) {
			follows = !dragged.isEmpty();
			dragged.clear();
			this.entityData.set(CHAINS, new Vector3f());
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.CHAIN) {
			chains(level, ticks);
		} else if (what == Action.LATTICE) {
			lattice(level, ticks);
		} else if (what == Action.ROAR && stage == Stage.GIANT) {
			breathe(level, ticks);
		} else if (what == Action.TRANSFORM) {
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 2.5, this.getZ(), 2 + ticks / 5, 1.0, 1.6, 1.0, 0.03 + ticks * 0.001);
			if (ticks % 12 == 0) {
				sounds("beat", 0.7f + ticks * 0.008f);
			}
			if (ticks > 20 && ticks % 4 == 0) {
				ring(level, SoulFire.BLUE, this.position(), 1.0 + ticks * 0.08);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		if (what == Action.ATTACK) {
			for (LivingEntity e : foesInFront(level, HAMMER - this.getBbWidth() / 2.0, 40)) {
				strike(level, e, 1.2f, 0.9);
			}
			Vec3 at = before(HAMMER - 0.6, 0.0);
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 3, 0.5, 0.1, 0.5, 0.0);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.3, at.z, 20, 0.7, 0.2, 0.7, 0.05);
			sounds("slash.blow", 0.75f);
		}
	}

	// ---------------------------------------------------------------- how he grows

	private void grow() {
		stopAction();
		this.entityData.set(CHAINS, new Vector3f());
		dragged.clear();
		follows = false;
		stage = Stage.GROWING;
		this.getNavigation().stop();
		startAction(Action.TRANSFORM, TRANSFORM, 0);
	}

	/** He is gone, and something heavy moves outside. */
	private void leaveRoom(ServerLevel level) {
		level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 2.5, this.getZ(), 20, 1.8, 2.2, 1.8, 0.0);
		level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 2.5, this.getZ(), 80, 1.5, 2.5, 1.5, 0.12);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 2.5, this.getZ(), 80, 1.6, 2.5, 1.6, 0.05);
		sounds("wave.blow", 0.7f);
		for (LivingEntity e : foesAround(level, this.position(), 7.0)) {
			Vec3 away = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			GaolerHand.throwTo(e, (away.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : away.normalize()).scale(1.2), 0.4);
		}
		stopAction();
		this.setInvisible(true);
		this.setNoGravity(true);
		this.noPhysics = true;
		this.entityData.set(GROWN, true);
		this.refreshDimensions();
		hold();
		stage = Stage.OUTSIDE;
		left = OUTSIDE;
	}

	/** His head stays where it is, whatever pulls or pushes. */
	private void hold() {
		Direction forward = breach.forward();
		Vec3 at = breach.at(forward, breach.wall(forward), 0.0, 1.6);
		float yaw = forward.getOpposite().toYRot();
		this.setDeltaMovement(Vec3.ZERO);
		if (this.position().distanceToSqr(at) > 1.0E-4) {
			this.snapTo(at.x, at.y, at.z, yaw, 0.0f);
		}
		this.setYRot(yaw);
		this.yBodyRot = yaw;
		LivingEntity foe = this.getTarget();
		float turn = 0.0f;
		float nod = 0.0f;
		if (foe != null && stage == Stage.GIANT) {
			Vec3 way = foe.getEyePosition().subtract(this.getEyePosition());
			turn = Mth.clamp(Mth.wrapDegrees((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0) - yaw), -14.0f, 14.0f);
			nod = (float) Mth.clamp(-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), 0.0, 10.0);
		}
		this.setYHeadRot(Mth.approachDegrees(this.yHeadRot, yaw + turn, 1.2f));
		this.setXRot(Mth.approach(this.getXRot(), nod, 0.8f));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel && this.isAlive() && (stage == Stage.SMALL || stage == Stage.GIANT && breathWarns <= 0) && infusedTurn()) {
			infusedAttack();
		}
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || stage == Stage.SMALL) {
			return;
		}
		if (isGrown()) {
			hold();
		}
		switch (stage) {
			case GROWING -> {
				if (!busy()) {
					leaveRoom(level);
				}
			}
			case OUTSIDE -> {
				left--;
				breach.tremble(breach.forward(), 0, 6, 10, 1.0 - (double) left / OUTSIDE);
				if (left % 16 == 8) {
					soundsAt("step", this.position(), 0.6f);
					soundsAt("slam.blow", this.position(), 0.5f);
				}
				if (left <= 0) {
					stage = Stage.BREAKING;
					this.setInvisible(false);
					startAction(Action.EMERGE, EMERGE, 0);
				}
			}
			case BREAKING -> {
				if (actionTicks() == BREAKS) {
					breakIn(level);
				}
				if (!busy()) {
					stage = Stage.GREETING;
					startAction(Action.ROAR, ROAR, ROARS);
				}
			}
			case GREETING -> {
				if (actionTicks() == ROARS) {
					sounds("roar", 0.7f);
					for (LivingEntity e : breach.within()) {
						if (isFoe(e)) {
							GaolerHand.throwTo(e, away().scale(0.8), 0.25);
						}
					}
				}
				if (!busy()) {
					stage = Stage.GIANT;
					handIn = 10;
					eyesIn = 160;
					breathIn = 220;
					tell("hands");
				}
			}
			case GIANT -> reign(level);
			default -> {}
		}
	}

	private void breakIn(ServerLevel level) {
		breach.burst(breach.forward(), -6, 6, 9);
		soundsAt("slam.blow", this.position(), 0.6f);
		soundsAt("wave.blow", this.position(), 0.8f);
		for (LivingEntity e : breach.within()) { // who stands where his face will be
			if (isFoe(e) && breach.towards(e.position(), breach.forward()) > breach.wall(breach.forward()) - 5.5
					&& Math.abs(breach.towards(e.position(), breach.forward().getClockWise())) < 5.0) {
				strike(level, e, 0.6f, 0.0);
				GaolerHand.throwTo(e, away().scale(1.6), 0.4);
			}
		}
	}

	/** From his face into the room. */
	private Vec3 away() {
		return Vec3.atLowerCornerOf(breach.forward().getOpposite().getUnitVec3i());
	}

	// ---------------------------------------------------------------- as a giant

	private void reign(ServerLevel level) {
		if (hands.isEmpty()) {
			for (EntityType<GaolerHand> type : List.of(ModEnemies.GAOLER_HAND_RIGHT, ModEnemies.GAOLER_HAND_LEFT)) {
				GaolerHand part = type.create(level, EntitySpawnReason.MOB_SUMMONED);
				part.serve(this, breach);
				part.infuse(this.infusion());
				level.addFreshEntity(part);
				hands.add(part);
			}
		}
		if (this.getTarget() == null || !this.getTarget().isAlive() || this.random.nextInt(200) == 0) {
			this.setTarget(prey());
		}
		reach();
		eyes(level);
		if (breathWarns > 0) {
			if (breathWarns % 4 == 0) {
				markBreath(level);
			}
			if (--breathWarns == 0) {
				burnt.clear();
				startAction(Action.ROAR, ROAR, ROARS);
			}
		} else if (--breathIn <= 0 && !busy()) {
			LivingEntity foe = prey();
			if (foe == null || Math.abs(breach.towards(foe.position(), breach.forward().getClockWise())) > BREATH_WIDE + 2.0) {
				breathIn = 20; // there is nobody before him
				return;
			}
			breathIn = isFurious() ? 170 : 220;
			breathWarns = BREATH_WARNS;
			soundsAt("cast.tell", this.position(), 0.7f);
		}
	}

	/** Somebody in the room, or null. */
	LivingEntity prey() {
		List<LivingEntity> foes = breach.within().stream().filter(this::isFoe).toList();
		return foes.isEmpty() ? null : foes.get(this.random.nextInt(foes.size()));
	}

	/** Sends a hand now and then: one after the other, both at once when he is furious. */
	private void reach() {
		long out = hands.stream().filter(h -> !h.isAway()).count();
		if (out >= (isFurious() ? 2 : 1) || --handIn > 0) {
			return;
		}
		LivingEntity foe = prey();
		if (foe == null) {
			return;
		}
		GaolerHand next = null;
		for (GaolerHand h : hands) { // the one that can get at them
			if (h.isAway() && breach.towards(foe.position(), h.side()) > GaolerHand.reach(breach, h.side())) {
				next = h;
			}
		}
		GaolerHand.Deed deed;
		if (next != null) {
			deed = GaolerHand.Deed.values()[this.random.nextInt(3)];
		} else { // in the middle only the ring of a slam gets at them
			hand = 1 - hand;
			next = hands.get(hand).isAway() ? hands.get(hand) : hands.get(1 - hand);
			deed = GaolerHand.Deed.SLAM;
		}
		if (next.isAway()) {
			next.come(breach, breach.towards(foe.position(), breach.forward()), deed, isFurious() ? 1 : this.random.nextInt(2));
			handIn = isFurious() ? 30 : 24;
		}
	}

	/** A hand was hit so hard that he drew it back: it takes him a moment. */
	void wince() {
		sounds("hurt", 0.6f);
		handIn = Math.max(handIn, 60);
	}

	private void eyes(ServerLevel level) {
		if (--eyesIn > 0) {
			return;
		}
		eyesIn = isFurious() ? 150 : 200;
		List<Breach.Spot> spots = new ArrayList<>(breach.spots());
		Collections.shuffle(spots, new java.util.Random(this.random.nextLong()));
		for (int i = 0; i < (isFurious() ? 4 : 2) + (isInfused() ? 1 : 0); i++) {
			LivingEntity foe = prey();
			if (foe == null) {
				return;
			}
			GaolEye eye = ModEnemies.GAOL_EYE.create(level, EntitySpawnReason.MOB_SUMMONED);
			eye.infuse(this.infusion());
			eye.open(this, breach, spots.get(i), foe);
			level.addFreshEntity(eye);
		}
		if (looks++ < 2) {
			tell("eyes");
		}
	}

	/** Now, for tests and pictures. */
	public void openEyes() {
		eyesIn = 0;
	}

	public void breatheNow() {
		breathIn = 220;
		breathWarns = BREATH_WARNS;
	}

	public void send(boolean right, double where, GaolerHand.Deed deed) {
		handIn = 100;
		hands.get(right ? 0 : 1).come(breach, where, deed, 0);
	}

	private double face() {
		return breach.wall(breach.forward()) - 3.5;
	}

	private void markBreath(ServerLevel level) {
		for (double away = face(); away >= -breach.wall(breach.forward()); away -= 0.7) {
			for (int sign = -1; sign <= 1; sign += 2) {
				Vec3 at = breach.at(breach.forward(), away, BREATH_WIDE * sign, 0.15);
				level.sendParticles(SoulFire.BLUE, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	/** Blue fire rolls out of his mouth through the middle of the room, as far as the door. */
	private void breathe(ServerLevel level, int ticks) {
		if (ticks < ROARS) {
			if (ticks % 4 == 0) {
				markBreath(level);
			}
			return;
		}
		if (ticks == ROARS) {
			sounds("roar", 0.7f);
			sounds("wave.blow", 0.8f);
		}
		double front = face() - (ticks - ROARS) * BREATH_SPEED;
		if (front < -breach.wall(breach.forward())) {
			return;
		}
		for (int i = 0; i < 26; i++) {
			double along = (this.random.nextDouble() * 2.0 - 1.0) * BREATH_WIDE;
			Vec3 at = breach.at(breach.forward(), front + this.random.nextDouble() * 2.0, along, 0.2 + this.random.nextDouble() * 1.8);
			Vec3 way = away();
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 0, way.x, 0.05, way.z, 0.35);
			if (i % 5 == 0) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0.01);
			}
		}
		for (LivingEntity e : breach.within()) {
			double there = breach.towards(e.position(), breach.forward());
			if (isFoe(e) && there >= front - 0.4 && there <= front + BREATH_SPEED + 0.4 && e.getY() < breach.at(breach.forward(), 0.0, 0.0, 3.0).y
					&& Math.abs(breach.towards(e.position(), breach.forward().getClockWise())) <= BREATH_WIDE && burnt.add(e.getUUID()) && strike(level, e, 1.0f, 0.0)) {
				SoulFire.wither(e, this);
				GaolerHand.throwTo(e, away().scale(1.0), 0.3);
			}
		}
	}

	// ---------------------------------------------------------------- what hurts him

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			doomed = true;
			return super.hurtServer(level, source, damage);
		}
		return !isChanging() && super.hurtServer(level, source, isGrown() ? damage * MASK : damage);
	}

	/** A hand or an eye was hit: there is no iron over those. */
	boolean throughPart(ServerLevel level, DamageSource source, float damage) {
		return !isChanging() && super.hurtServer(level, source, damage);
	}

	/** No blow is so hard that he falls before he has grown. */
	@Override
	public void setHealth(float health) {
		boolean kept = !this.level().isClientSide() && breach != null && !doomed && stage != Stage.GIANT && this.isAlive();
		super.setHealth(kept ? Math.max(health, this.getMaxHealth() * ENDS[0]) : health);
	}

	@Override
	protected BossScene scene() {
		return isGrown() ? BossScene.GAOLER_HEAD : super.scene();
	}

	// ---------------------------------------------------------------- what he is while only his head is here

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return isGrown() ? HEAD : super.getDefaultDimensions(pose);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (GROWN.equals(accessor)) {
			this.refreshDimensions();
			this.noPhysics = isGrown();
		}
	}

	@Override
	protected void updateInvisibilityStatus() {
		if (!isGrown()) {
			super.updateInvisibilityStatus();
		}
	}

	@Override
	protected void tickHeadTurn(float yaw) {
		if (isGrown()) {
			this.yBodyRot = this.getYRot();
		} else {
			super.tickHeadTurn(yaw);
		}
	}

	@Override
	protected boolean isImmobile() {
		return isGrown() || super.isImmobile();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isChanging() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPickable() {
		return !(isGrown() && this.isInvisible()) && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return !isGrown() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (!isGrown()) {
			super.pushEntities();
		}
	}

	/** Nobody walks into his face. */
	@Override
	public boolean canBeCollidedWith(Entity other) {
		return isGrown() && !this.isInvisible() && this.isAlive() || super.canBeCollidedWith(other);
	}

	/** Not in the wall behind it. */
	@Override
	public Vec3 getLightProbePosition(float partialTick) {
		return isGrown() ? this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(4.5)).add(0.0, 2.0, 0.0) : super.getLightProbePosition(partialTick);
	}
}
