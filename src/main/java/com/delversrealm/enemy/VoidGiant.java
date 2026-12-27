package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.network.ShakePayload;
import com.delversrealm.world.ModDimensions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * The Void King of a Thousand Eyes as he was sealed: forty blocks tall, in a pit he looks out of with his head, shoulders and arms.
 * This entity stands on the axis of his body at the height of the floor and never leaves that place; he is hit at his face and his
 * hands, which are {@link VoidPart entities of their own} and follow his animations (see {@link VoidTrack}). His shell turns most of a blow aside,
 * except where he has laid his hand and his face on the floor after a slam. When a third of his health is left he breaks that floor.
 */
public class VoidGiant extends DungeonMonster {
	/** How many times as large as his model he is, and how far above the feet of it the floor is that he looks out of, in blocks. */
	public static final float SIZE = 4.0f;
	public static final double PIT_FLOOR = 29.5;
	private static final double HEALTH = 900.0;
	/** The share of his health that is left when he breaks the floor, and that at which he becomes angry. */
	public static final float BREAKS = 1.0f / 3.0f;
	private static final float ANGRY = 2.0f / 3.0f;
	/** How much of a blow gets through the shell of a hand, and of his face. */
	private static final float HAND = 0.3f;
	private static final float FACE = 0.5f;

	private static final int EMERGE = 120;
	private static final List<Integer> GRIPS = List.of(32, 48);
	private static final int ROARS = 92;
	private static final int SLAM = 48;
	public static final int SLAMS = 26;
	/** His hand and his face stay down that long. */
	public static final int DOWN = 120;
	private static final int LIFT = 20;
	/** From here on it is settled where the hand comes down. */
	private static final int AIMED = 8;
	private static final double PALM = 6.0;
	private static final int SWEEP = 60;
	private static final int SWEEP_FROM = 26;
	private static final int SWEEP_TO = 43;
	/** Whoever is nearer than that is below his arm. */
	public static final double SWEEP_NEAR = 16.0;
	private static final double SWEEP_FAR = 32.0;
	/** Degrees from straight ahead: where it begins, and beyond where it ends. */
	private static final double SWEEP_BEGINS = 88.0;
	private static final double SWEEP_ENDS = -48.0;
	private static final int CLAP = 56;
	private static final int CLAPS = 30;
	private static final int LASER = 72;
	public static final int LASER_FROM = 28;
	private static final int LASER_TO = 60;
	private static final double BEAM = 1.3;
	/** To either side of the line on the floor along which the beam goes. */
	private static final double BEAM_DEEP = 1.9;
	private static final int THROW = 64;
	private static final int THROWS = 44;
	private static final int FLIES = 22;
	private static final int RUBBLE = 60;
	private static final int RUBBLES = 24;
	private static final int COLLAPSE = 100;
	private static final List<Integer> COLLAPSES = List.of(28, 48, 68);
	/** Degrees he turns at most, and in a tick. */
	private static final float TURNS = 26.0f;
	private static final float TURN = 2.4f;

	/** What his eye looks at, seen from where he stands; there while he uses it. */
	private static final EntityDataAccessor<Vector3fc> GAZE = SynchedEntityData.defineId(VoidGiant.class, EntityDataSerializers.VECTOR3);

	private enum Deed { SLAM, SWEEP, CLAP, LASER, THROW, RUBBLE }

	private Hollow hollow;
	private Vec3 home;
	private final List<VoidPart> parts = new ArrayList<>();
	private final Deque<Deed> deeds = new ArrayDeque<>();
	/** What follows as soon as this is over. */
	private Action then;
	private int rest = 30;
	private float turn;
	private float aim;
	private LivingEntity prey;
	/** The hand he uses now. */
	private boolean right;
	/** Where the beam goes along, as steps from where he stands to the front, for each pass; and from which side the first one comes. */
	private final double[] lines = new double[2];
	private double from;
	/** Whether it comes back along the second. */
	private boolean doubled;
	/** At which angle the hand that sweeps was a tick ago. */
	private double swept;
	/** Where the rock he throws is going to land. */
	private Vec3 target;
	private final Set<UUID> hit = new HashSet<>();
	private final Set<UUID> told = new HashSet<>();
	private boolean doomed;
	private boolean spent;
	/** Client side: where he looked a tick ago. */
	private Vec3 lookedAt = Vec3.ZERO;
	private Vec3 looksAt = Vec3.ZERO;

	public VoidGiant(EntityType<? extends VoidGiant> type, Level level) {
		super(type, level, new Look(SoundEvents.WARDEN_HURT, SoundEvents.WARDEN_DEATH));
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 15.0).add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ARMOR, 4.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 64.0);
	}

	/** Lets him climb up into view, with so many times his usual health. */
	public static VoidGiant wake(ServerLevel level, Hollow hollow, double tougher) {
		VoidGiant giant = new VoidGiant(ModEnemies.VOID_GIANT, level);
		giant.hollow = hollow;
		giant.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * tougher);
		giant.setHealth(giant.getMaxHealth());
		giant.setPersistenceRequired();
		giant.home = hollow.point(0.0, Hollow.CHAMBER, Hollow.KING);
		giant.snapTo(giant.home.x, giant.home.y, giant.home.z, 180.0f, 0.0f);
		giant.face();
		giant.startAction(Action.PIT_EMERGE, EMERGE, 0);
		level.addFreshEntity(giant);
		for (VoidPart.Which which : VoidPart.Which.values()) {
			giant.parts.add(VoidPart.of(giant, which, level));
		}
		return giant;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(GAZE, new Vector3f());
	}

	@Override
	protected void registerGoals() {}

	public Hollow hollow() {
		return hollow;
	}

	public List<VoidPart> parts() {
		return List.copyOf(parts);
	}

	/** Whether he still climbs up. */
	public boolean isEmerging() {
		return isDoing(Action.PIT_EMERGE);
	}

	/** Whether he has lost so much that he will break the floor. */
	public boolean isSpent() {
		return spent;
	}

	public boolean isAngry() {
		return this.getHealth() <= this.getMaxHealth() * ANGRY;
	}

	public boolean canBeHurt() {
		return this.isAlive() && !spent && !isEmerging() && !isDoing(Action.PIT_COLLAPSE);
	}

	/** Whether that part of him lies on the floor, where his shell does not help him. */
	public boolean isOpen(VoidPart.Which which) {
		Action now = busy() ? shownAction() : null;
		boolean one = now == Action.PIT_DOWN_RIGHT || now == Action.PIT_LIFT_RIGHT || now == Action.PIT_SLAM_RIGHT && actionTicks() > SLAMS;
		boolean other = now == Action.PIT_DOWN_LEFT || now == Action.PIT_LIFT_LEFT || now == Action.PIT_SLAM_LEFT && actionTicks() > SLAMS;
		return switch (which) {
			case FACE -> one || other;
			case RIGHT -> one;
			case LEFT -> other;
		};
	}

	// ---------------------------------------------------------------- where he is

	/** From steps to his right, up and behind him to a place in the world. */
	private Vec3 world(Vec3 local) {
		double c = Math.cos(Math.toRadians(turn));
		double s = Math.sin(Math.toRadians(turn));
		return this.position().add(local.x * c - local.z * s, local.y, local.x * s + local.z * c);
	}

	/** Where that point of him is at this moment. */
	Vec3 where(String point) {
		return world(busy() ? VoidTrack.at(shownAction().animation(), point, actionTicks()) : VoidTrack.at("pit_idle", point, this.tickCount % 80));
	}

	/** Where that point will be when an action has gone on for so long. */
	private Vec3 then(Action what, String point, int ticks) {
		return VoidTrack.at(what.animation(), point, ticks);
	}

	/** Where his eye is while he looks at that place: his head turns after it. Both seen from where he stands. For clients as well. */
	public static Vec3 eye(Vec3 gaze, float ticks) {
		Vec3 neck = VoidTrack.at("pit_laser", "neck", ticks);
		Vec3 eye = VoidTrack.at("pit_laser", "eye", ticks).subtract(neck);
		return neck.add(eye.yRot((float) -Math.toRadians(gazeTurn(gaze))));
	}

	/** How many degrees to his right that is. */
	public static float gazeTurn(Vec3 gaze) {
		return (float) Mth.clamp(Math.toDegrees(Math.atan2(gaze.x, -gaze.z)), -62.0, 62.0);
	}

	/** Where he looks with all his might, seen from where he stands, or null. */
	public @Nullable Vec3 gaze(float partialTick) {
		return looksAt.lengthSqr() < 0.01 || lookedAt.lengthSqr() < 0.01 ? null : lookedAt.lerp(looksAt, partialTick);
	}

	private void face() {
		float yaw = 180.0f + turn;
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
	}

	/** Degrees he has to turn so that something of him that is there comes to where {@code at} is. */
	private float aimed(Vec3 local, Vec3 at) {
		Vec3 way = at.subtract(this.position());
		double angle = Math.toDegrees(Math.atan2(way.x, -way.z) - Math.atan2(local.x, -local.z));
		return Mth.clamp(Mth.wrapDegrees((float) angle), -TURNS, TURNS);
	}

	// ---------------------------------------------------------------- what he does

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			lookedAt = looksAt;
			looksAt = new Vec3(this.entityData.get(GAZE));
		}
	}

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
		if (prey != null && (!isFoe(prey) || prey.level() != level || !hollow.inChamber(prey.position()))) {
			prey = null;
		}
		if (!busy()) {
			next(level);
		}
		turn = Mth.approach(turn, aim, busy() ? TURN : TURN / 4.0f);
		face();
		look();
	}

	/** His head follows whoever he is after. */
	private void look() {
		float yaw = 0.0f;
		float nod = 0.0f;
		if (prey != null) {
			Vec3 way = prey.getEyePosition().subtract(where("eye"));
			yaw = Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(way.x, -way.z)) - turn), -35.0f, 35.0f);
			nod = (float) Mth.clamp(-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) - 15.0, 0.0, 20.0);
		}
		this.setYHeadRot(Mth.approachDegrees(this.yHeadRot, this.getYRot() + yaw, 2.0f));
		this.setXRot(Mth.approach(this.getXRot(), nod, 1.0f));
	}

	private List<LivingEntity> foes(ServerLevel level) {
		return level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), e -> isFoe(e) && hollow.inChamber(e.position()));
	}

	private LivingEntity choose(ServerLevel level) {
		List<LivingEntity> foes = foes(level);
		List<LivingEntity> players = foes.stream().filter(Player.class::isInstance).toList();
		List<LivingEntity> of = players.isEmpty() || this.random.nextInt(5) == 0 ? foes : players;
		return of.isEmpty() ? null : of.get(this.random.nextInt(of.size()));
	}

	private void next(ServerLevel level) {
		if (then != null) {
			Action what = then;
			then = null;
			if (what == Action.PIT_DOWN_RIGHT || what == Action.PIT_DOWN_LEFT) {
				then = right ? Action.PIT_LIFT_RIGHT : Action.PIT_LIFT_LEFT;
				startAction(what, spent ? 10 : DOWN, 0);
			} else {
				startAction(what, LIFT, 0);
			}
			return;
		}
		this.entityData.set(GAZE, new Vector3f());
		aim = 0.0f;
		if (spent || rest-- > 0) {
			return;
		}
		prey = choose(level);
		if (prey == null) {
			return;
		}
		if (deeds.isEmpty()) {
			List<Deed> others = new ArrayList<>(List.of(Deed.SWEEP, Deed.CLAP, Deed.LASER, Deed.THROW));
			Collections.shuffle(others, new Random(this.random.nextLong()));
			deeds.addAll(List.of(Deed.RUBBLE, Deed.SLAM, others.get(0), Deed.SLAM, others.get(1), others.get(2), Deed.SLAM, others.get(3), Deed.SLAM));
		}
		rest = isAngry() ? 8 : 22;
		begin(deeds.poll());
	}

	/** Does that next, whatever it was going to do; for tests. */
	public void rather(String deed) {
		deeds.addFirst(Deed.valueOf(deed));
		rest = 0;
	}

	private void begin(Deed deed) {
		hit.clear();
		Vec3 at = prey.position();
		double aside = at.x - this.getX();
		right = Math.abs(aside) < 3.0 ? this.random.nextBoolean() : aside > 0.0;
		switch (deed) {
			case SLAM -> {
				then = right ? Action.PIT_DOWN_RIGHT : Action.PIT_DOWN_LEFT;
				startAction(right ? Action.PIT_SLAM_RIGHT : Action.PIT_SLAM_LEFT, SLAM, SLAMS);
			}
			case SWEEP -> startAction(right ? Action.PIT_SWEEP_RIGHT : Action.PIT_SWEEP_LEFT, SWEEP, SWEEP_FROM);
			case CLAP -> startAction(Action.PIT_CLAP, CLAP, CLAPS);
			case LASER -> {
				double nearest = Hollow.KING - Hollow.PIT + 3.0;
				double furthest = Hollow.KING - Hollow.BACK - 3.0;
				lines[0] = Mth.clamp(this.getZ() - at.z, nearest, furthest);
				lines[1] = lines[0] + (lines[0] - 8.0 < nearest || lines[0] + 8.0 < furthest && this.random.nextBoolean() ? 8.0 : -8.0);
				from = right ? -Hollow.SIDE : Hollow.SIDE;
				startAction(Action.PIT_LASER, LASER, LASER_FROM);
			}
			case THROW -> startAction(Action.PIT_THROW, THROW, THROWS);
			case RUBBLE -> startAction(Action.PIT_RUBBLE, RUBBLE, RUBBLES);
		}
	}

	/** He no longer waits: three blows, and the floor is gone, and he with it. The one who sees to the floor calls this. */
	public void collapse() {
		then = null;
		aim = 0.0f;
		this.entityData.set(GAZE, new Vector3f());
		startAction(Action.PIT_COLLAPSE, COLLAPSE, COLLAPSES.getFirst());
		loud(SoundEvents.WARDEN_ROAR, where("eye"), 4.0f, 0.5f);
	}

	@Override
	protected int committed(Action what) {
		return Integer.MAX_VALUE / 2; // he turns in his own way
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (hollow == null) {
			return;
		}
		switch (what) {
			case PIT_EMERGE -> emerge(level, ticks);
			case PIT_SLAM_RIGHT, PIT_SLAM_LEFT -> slam(level, what, ticks);
			case PIT_DOWN_RIGHT, PIT_DOWN_LEFT -> {
				if (ticks % 30 == 5) {
					loud(SoundEvents.WARDEN_SNIFF, where("face"), 2.0f, 0.5f);
				}
			}
			case PIT_SWEEP_RIGHT, PIT_SWEEP_LEFT -> sweep(level, ticks);
			case PIT_CLAP -> clap(level, ticks);
			case PIT_LASER -> laser(level, ticks);
			case PIT_THROW -> hurl(level, ticks);
			case PIT_RUBBLE -> rubble(level, ticks);
			case PIT_COLLAPSE -> pound(level, ticks);
			default -> {}
		}
	}

	private void emerge(ServerLevel level, int ticks) {
		if (ticks == 2) {
			loud(SoundEvents.WARDEN_EMERGE, this.position(), 4.0f, 0.5f);
		}
		if (GRIPS.contains(ticks)) {
			Vec3 at = where(ticks == GRIPS.get(0) ? "right_palm" : "left_palm");
			thud(level, new Vec3(at.x, this.getY(), at.z), 1.4f);
		}
		if (ticks == ROARS) {
			loud(SoundEvents.WARDEN_ROAR, where("eye"), 5.0f, 0.5f);
			shake(this.position(), 90.0, 2.2f, 36);
			Vec3 mouth = where("eye");
			level.sendParticles(ParticleTypes.SONIC_BOOM, mouth.x, mouth.y - 2.0, mouth.z - 2.0, 4, 1.5, 1.0, 1.5, 0.0);
			for (LivingEntity e : foes(level)) {
				Vec3 away = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
				e.push(away.x * 0.9, 0.25, away.z * 0.9);
				e.hurtMarked = true;
				if (e instanceof ServerPlayer player) {
					ModDimensions.showTitle(player, Component.translatable("dungeon.delversrealm.sealed.title").withStyle(ChatFormatting.LIGHT_PURPLE), Component.translatable("dungeon.delversrealm.sealed.form1").withStyle(ChatFormatting.GRAY));
				}
			}
		}
	}

	private void slam(ServerLevel level, Action what, int ticks) {
		String hand = right ? "right_" : "left_";
		Vec3 lands = then(what, hand + "palm", SLAMS + 2).lerp(then(what, hand + "tips", SLAMS + 2), 0.35).multiply(1.0, 0.0, 1.0);
		if (ticks <= AIMED && prey != null) {
			aim = aimed(lands, prey.position());
		}
		if (ticks == AIMED) {
			VoidMark.circle(level, this, landing(lands), PALM, SLAMS - AIMED);
			loud(SoundEvents.WARDEN_ATTACK_IMPACT, where(hand + "palm"), 3.0f, 0.5f);
		} else if (ticks == SLAMS) {
			turn = aim;
			blow(level, world(lands), PALM, 1.2f, 17.0);
		}
	}

	/** Where that will be when he has turned as far as he is going to. */
	private Vec3 landing(Vec3 local) {
		float now = turn;
		turn = aim;
		Vec3 at = world(local);
		turn = now;
		return at;
	}

	/** Something as large as a house comes down on the floor. */
	private void blow(ServerLevel level, Vec3 at, double radius, float strength, double wave) {
		for (LivingEntity e : foesNear(level, at, radius)) {
			hit(level, e, strength, at, 1.0, 0.5);
		}
		hollow.crush(at, radius);
		thud(level, at, 2.0f);
		VoidMark.wave(level, this, at, radius, wave, (int) ((wave - radius) / 0.5), 0.5f);
	}

	private void thud(ServerLevel level, Vec3 at, float strength) {
		loud(SoundEvents.MACE_SMASH_GROUND_HEAVY, at, 4.0f, 0.5f);
		loud(SoundEvents.GENERIC_EXPLODE.value(), at, 2.0f, 0.5f);
		shake(at, 60.0, strength, 16);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 3, 3.0, 0.2, 3.0, 0.0);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.3, at.z, 120, 3.0, 0.3, 3.0, 0.3);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, 30, 3.5, 0.2, 3.5, 0.04);
	}

	/** One arm goes across the floor. Below it, close to the pit, there is room enough, and beyond its reach. */
	private void sweep(ServerLevel level, int ticks) {
		int side = right ? 1 : -1;
		if (ticks == 1) {
			VoidMark.sector(level, this, SWEEP_NEAR, SWEEP_FAR, SWEEP_BEGINS * side, SWEEP_ENDS * side, SWEEP_FROM);
			loud(SoundEvents.WARDEN_ANGRY, where("eye"), 4.0f, 0.5f);
		}
		if (ticks < SWEEP_FROM || ticks > SWEEP_TO) {
			return;
		}
		if (ticks == SWEEP_FROM) {
			loud(SoundEvents.ENDER_DRAGON_FLAP, where(right ? "right_palm" : "left_palm"), 5.0f, 0.5f);
			shake(this.position(), 60.0, 0.9f, 24);
		}
		double now = side * angle(where(right ? "right_palm" : "left_palm"));
		double before = side * swept;
		swept = side * now;
		if (ticks == SWEEP_FROM) {
			before = SWEEP_BEGINS;
		}
		for (LivingEntity e : foes(level)) {
			double far = e.position().subtract(this.position()).horizontalDistance();
			double at = side * angle(e.position());
			if (far > SWEEP_NEAR && far < SWEEP_FAR && at < before + 3.0 && at > Math.max(now - 7.0, SWEEP_ENDS) && e.getY() < this.getY() + 5.0 && hit.add(e.getUUID())) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
				Vec3 along = new Vec3(way.z, 0.0, -way.x).scale(side); // the way his hand goes
				hit(level, e, 1.2f, e.position().subtract(along.scale(2.0)).subtract(way), 1.5, 0.45);
			}
		}
		Vec3 palm = where(right ? "right_palm" : "left_palm");
		Vec3 floor = new Vec3(palm.x, this.getY(), palm.z);
		hollow.crush(floor, 4.0);
		level.sendParticles(ParticleTypes.POOF, floor.x, floor.y + 0.4, floor.z, 24, 2.5, 0.3, 2.5, 0.1);
	}

	/** How many degrees to his right that is, if he looks straight ahead. */
	private double angle(Vec3 at) {
		return Math.toDegrees(Math.atan2(at.x - this.getX(), this.getZ() - at.z));
	}

	private void clap(ServerLevel level, int ticks) {
		Vec3 lands = new Vec3(0.0, 0.0, -25.0);
		if (ticks <= AIMED + 2 && prey != null) {
			aim = aimed(lands, prey.position());
		}
		if (ticks == AIMED + 2) {
			VoidMark.circle(level, this, landing(lands), 6.5, CLAPS - ticks);
		} else if (ticks == CLAPS) {
			turn = aim;
			blow(level, world(lands), 6.5, 1.3f, 22.0);
		} else if (ticks == CLAPS + 12 && isAngry()) {
			VoidMark.wave(level, this, world(lands), 1.0, 22.0, 42, 0.5f);
		}
	}

	/** The beam goes along a line across the whole floor. When he is angry it comes back along another. Rocks stop it. */
	private void laser(ServerLevel level, int ticks) {
		int half = (LASER_TO - LASER_FROM) / 2;
		if (ticks == 4) {
			VoidMark.band(level, this, this.position().add(0.0, 0.0, -lines[0]), Hollow.SIDE, BEAM_DEEP, LASER_FROM - ticks);
			loud(SoundEvents.WARDEN_SONIC_CHARGE, where("eye"), 4.0f, 0.5f);
			doubled = isAngry();
			if (doubled) {
				VoidMark.band(level, this, this.position().add(0.0, 0.0, -lines[1]), Hollow.SIDE, BEAM_DEEP, LASER_FROM + half - ticks);
			}
		}
		if (ticks < 4 || ticks > LASER_TO) {
			this.entityData.set(GAZE, new Vector3f());
			return;
		}
		boolean back = doubled && ticks >= LASER_FROM + half;
		double done = Mth.clamp((double) (ticks - LASER_FROM) / (LASER_TO - LASER_FROM), 0.0, 1.0);
		double across = !doubled ? done : back ? 2.0 - 2.0 * done : 2.0 * done;
		Vec3 floor = new Vec3(Mth.lerp(across, from, -from), 0.0, -lines[back ? 1 : 0]);
		Vec3 eye = this.position().add(eye(floor, ticks));
		Vec3 aimsAt = this.position().add(floor);
		HitResult wall = level.clip(new ClipContext(eye, aimsAt.add(aimsAt.subtract(eye).normalize()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? aimsAt : wall.getLocation();
		this.entityData.set(GAZE, end.subtract(this.position()).toVector3f());
		if (ticks < LASER_FROM) {
			return;
		}
		if (ticks == LASER_FROM) {
			loud(SoundEvents.WARDEN_SONIC_BOOM, eye, 5.0f, 0.5f);
			shake(this.position(), 90.0, 0.9f, LASER_TO - LASER_FROM);
		}
		if (doubled && ticks == LASER_FROM + half) {
			hit.clear();
		}
		if (ticks % 6 == 0) {
			loud(SoundEvents.BEACON_DEACTIVATE, end, 2.5f, 0.5f);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(BEAM + 1.0), this::isFoe)) {
			double off = off(e.getBoundingBox().getCenter(), eye, end);
			if (off < BEAM + e.getBbWidth() / 2.0 + 0.2 && hit.add(e.getUUID())) {
				hit(level, e, 1.0f, end, 0.6, 0.35);
			}
		}
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, end.x, end.y + 0.3, end.z, 24, 0.8, 0.3, 0.8, 0.2);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, end.x, end.y + 0.2, end.z, 5, 0.8, 0.1, 0.8, 0.02);
	}

	/** How far that is from the line between those two. */
	private static double off(Vec3 at, Vec3 a, Vec3 b) {
		Vec3 way = b.subtract(a);
		double t = Mth.clamp(at.subtract(a).dot(way) / way.lengthSqr(), 0.0, 1.0);
		return at.distanceTo(a.add(way.scale(t)));
	}

	private void hurl(ServerLevel level, int ticks) {
		if (ticks == 20) {
			thud(level, where("rock").multiply(1.0, 0.0, 1.0).add(0.0, this.getY(), 0.0), 1.0f);
		}
		if (ticks <= THROWS - 6 && prey != null) {
			target = hollow.onFloor(prey.position());
			aim = aimed(new Vec3(0.0, 0.0, -25.0), target);
		}
		if (ticks == THROWS) {
			Vec3 to = target == null ? hollow.onFloor(this.position()) : target;
			VoidBoulder.hurl(level, this, where("rock"), to, FLIES);
			loud(SoundEvents.ENDER_DRAGON_FLAP, where("rock"), 4.0f, 0.5f);
			if (isAngry()) {
				for (int i = 0; i < 3; i++) {
					double angle = this.random.nextDouble() * Math.PI * 2.0;
					VoidBoulder.drop(level, this, hollow.onFloor(to.add(Math.cos(angle) * 7.0, 0.0, Math.sin(angle) * 7.0)), 34 + i * 6, false);
				}
			}
		}
	}

	private void rubble(ServerLevel level, int ticks) {
		boolean again = isAngry() && ticks == RUBBLES + 20;
		if (ticks == 4) {
			loud(SoundEvents.WARDEN_ANGRY, where("eye"), 4.0f, 0.6f);
		}
		if (ticks == RUBBLES) {
			Vec3 above = this.position().add(0.0, Hollow.HEIGHT - 1.0, 0.0);
			loud(SoundEvents.GENERIC_EXPLODE.value(), above, 5.0f, 0.5f);
			shake(this.position(), 90.0, 1.8f, 30);
			level.sendParticles(ParticleTypes.EXPLOSION, above.x, above.y, above.z, 20, 5.0, 0.3, 2.0, 0.0);
		}
		if (ticks != RUBBLES && !again) {
			return;
		}
		List<Vec3> places = new ArrayList<>();
		for (LivingEntity e : foes(level)) {
			if (places.size() < 6) {
				places.add(hollow.onFloor(e.position()));
			}
		}
		int more = places.size() + (again ? 3 : 5);
		for (int tries = 0; places.size() < more && tries < 60; tries++) {
			Vec3 at = hollow.onFloor(hollow.point(Mth.nextDouble(this.random, -Hollow.SIDE, Hollow.SIDE), Hollow.CHAMBER, Mth.nextDouble(this.random, Hollow.BACK, Hollow.PIT)));
			if (places.stream().noneMatch(other -> other.distanceTo(at) < 6.5)) {
				places.add(at);
			}
		}
		for (int i = 0; i < places.size(); i++) {
			// those that are meant for nobody stay as cover from the beam
			VoidBoulder.drop(level, this, places.get(i), 28 + i * 3 + this.random.nextInt(4), !again && i >= more - 4);
		}
	}

	private void pound(ServerLevel level, int ticks) {
		if (COLLAPSES.contains(ticks)) {
			boolean last = ticks == COLLAPSES.getLast();
			for (String hand : new String[] {"right_palm", "left_palm"}) {
				Vec3 at = where(hand).multiply(1.0, 0.0, 1.0).add(0.0, this.getY(), 0.0);
				for (LivingEntity e : foesNear(level, at, 5.0)) {
					hit(level, e, 0.4f, at, 1.0, 0.5);
				}
				hollow.crush(at, 80.0);
				if (!last) {
					VoidMark.wave(level, this, at, 5.0, 20.0, 30, 0.2f);
				}
				thud(level, at, last ? 3.6f : 2.2f);
			}
		} else if (ticks >= COLLAPSE) {
			this.discard();
		}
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

	// ---------------------------------------------------------------- what he takes

	/** Somebody has hit his face or a hand. */
	boolean throughPart(ServerLevel level, VoidPart part, DamageSource source, float damage) {
		if (!canBeHurt()) {
			return false;
		}
		boolean open = isOpen(part.which());
		boolean hurt = super.hurtServer(level, source, open ? damage : damage * (part.which() == VoidPart.Which.FACE ? FACE : HAND));
		if (hurt && !open) {
			loud(SoundEvents.HEAVY_CORE_HIT, part.position(), 1.5f, 0.7f);
			if (source.getEntity() instanceof ServerPlayer player && told.add(player.getUUID())) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed.shell").withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		return hurt;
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

	/** He does not fall up here. */
	@Override
	public void setHealth(float health) {
		float least = this.getMaxHealth() * BREAKS;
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

	@Override
	public void playAmbientSound() {}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
