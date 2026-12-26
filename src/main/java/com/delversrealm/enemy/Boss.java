package com.delversrealm.enemy;

import com.delversrealm.dungeon.DungeonBoss;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.EnemyRole;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The boss of a dungeon. Three attacks: a sweep of its weapon across its front, a slam that breaks up the floor (who is
 * in the air when it does is not hurt), and from the second phase on a call that raises two soldiers of its theme at
 * its sides. Some have a fourth, a {@link Breath} for those who keep away; in the last phase it comes twice. The lord of the storm has a {@link Flash} and a {@link Flurry} instead. How it appears and dies is its {@link BossScene}.
 */
public class Boss extends DungeonMonster implements DungeonBoss {
	private static final int CALL_EVERY = 20 * 22;
	private static final int SOLDIERS = 2;
	/** Between two slams thrown at somebody who keeps their distance. */
	private static final int FAR_SLAM_EVERY = 180;
	private static final int BREATH_EVERY = 170;
	private static final int FLASH_EVERY = 160;
	private static final int FLASHES = 3;
	/** Ticks from the end of a rush until lightning follows it, and how far to the sides that reaches. */
	private static final int FOLLOWS_AFTER = 16;
	private static final double LANE = 1.6;
	/** Blocks a tick the ring of water after a slam runs. */
	private static final double RIPPLE_SPEED = 0.35;

	/** The sweep: {@code reach} blocks beyond its body, within {@code arc} degrees. */
	public record Sweep(int length, int blow, double reach, double arc) {}

	/**
	 * The slam: it hits who stands within {@code radius} of the point {@code ahead} blocks in front (0: all around the
	 * boss), and, if that is in front, also under the weapon on the way there.
	 *
	 * @param ripple from the second phase on a ring of water runs outwards from there until it is this wide; it passes
	 *               under whoever jumps. 0: none
	 */
	public record Slam(int length, int blow, double ahead, double radius, boolean burns, ParticleOptions mark, ParticleOptions burst, double ripple) {
		public Slam(int length, int blow, double ahead, double radius, boolean burns, ParticleOptions mark, ParticleOptions burst) {
			this(length, blow, ahead, radius, burns, mark, burst, 0.0);
		}
	}

	/** The call: the helpers appear {@code side} blocks to its sides and {@code ahead} of it. */
	public record Call(int length, int blow, double side, double ahead, Supplier<EntityType<? extends DungeonMonster>> soldier,
			Supplier<EntityType<? extends DungeonMonster>> acolyte, ParticleOptions sparks) {}

	/**
	 * A jet of water from its mouth to the floor, from tick {@code from} to {@code to} swept from {@code yaw} degrees to its
	 * right as far to its left. It comes from high up: whoever is nearer than {@code near} blocks stands below it.
	 */
	public record Breath(int length, int from, int to, double yaw, double near, double far, double halfWidth) {
		/** Where the jet points at a tick, in degrees to its right. */
		double yawAt(int tick) {
			return yaw * (1.0 - 2.0 * (tick - from) / (to - from));
		}
	}

	/**
	 * It rushes along a marked lane and cuts everybody on it, up to {@code distance} blocks far or to the next wall. The
	 * lane is fixed {@code locked} ticks before the {@code blow}; the rush itself lasts {@code rush} ticks. From the second
	 * phase on lightning runs along the lane a moment later, in the last phase there are three of them in a row, and all
	 * but the last are over after {@code chained} ticks.
	 */
	public record Flash(int length, int chained, int blow, int locked, int rush, double distance, double near) {}

	/** Several cuts across its front, the last of them the widest; it does not turn in between. */
	public record Flurry(int length, List<Integer> blows, double reach, double lastReach, double arc) {}

	/**
	 * @param slam   null for those who have none, as are {@code call}, {@code breath}, {@code flash} and {@code flurry}
	 * @param voice  heard now and then, at {@code pitch}
	 */
	public record Style(Sweep sweep, Slam slam, Call call, Breath breath, Flash flash, Flurry flurry, BossScene scene, SoundEvent voice, float pitch) {
		public Style(Sweep sweep, Slam slam, Call call, BossScene scene, SoundEvent voice, float pitch) {
			this(sweep, slam, call, null, null, null, scene, voice, pitch);
		}

		public Style(Sweep sweep, Slam slam, Call call, Breath breath, BossScene scene, SoundEvent voice, float pitch) {
			this(sweep, slam, call, breath, null, null, scene, voice, pitch);
		}
	}

	/** By phase: ticks until one from the harder form of its dungeon does again what only such a one does. */
	private static final int[] INFUSED_EVERY = {0, 280, 230, 180};

	private final Style style;
	/** The helpers it called who may still be standing. */
	private final List<UUID> soldiers = new ArrayList<>();
	private final List<UUID> acolytes = new ArrayList<>();
	private int phase = 1;
	private int callIn;
	private int farSlamIn = 100;
	private int breathIn = 80;
	/** Whom the present breath has already hit. */
	private final Set<UUID> drenched = new HashSet<>();
	/** In the last phase a second breath follows the first. */
	private boolean breathesAgain;
	/** Whom the ring of water, or the slam before it, has already hit. */
	private final Set<UUID> rippled = new HashSet<>();
	/** Whether a wave crosses the room: it neither slams nor breathes then. */
	private boolean wave;
	private int swings;
	private int infusedIn = 140;
	private int flashIn = 60;
	/** How many more rushes follow the present one. */
	private int flashes;
	/** How far this rush can go. */
	private double run;
	private Vec3 rushedFrom;
	private final Set<UUID> cut = new HashSet<>();
	private final List<Lane> lanes = new ArrayList<>();

	/** Where it has rushed along, and in how many ticks lightning does the same. */
	private static final class Lane {
		private final Vec3 from;
		private final Vec3 to;
		private int in = FOLLOWS_AFTER;

		Lane(Vec3 from, Vec3 to) {
			this.from = from;
			this.to = to;
		}
	}

	public Boss(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look);
		this.style = style;
		this.xpReward = 100;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 20, this::attack));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 320.0).add(Attributes.ATTACK_DAMAGE, 11.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ARMOR, 6.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 40.0).add(Attributes.STEP_HEIGHT, 1.0);
	}

	public Style style() {
		return style;
	}

	protected int phase() {
		return phase;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
		SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group);
		appear();
		return result;
	}

	/** Makes its entrance, facing whoever is nearest. Until that is over it does not move and nothing hurts it. */
	public void appear() {
		Player nearest = this.level().getNearestPlayer(this, 40.0);
		if (nearest != null) {
			Vec3 way = nearest.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
		}
		this.yRotO = this.getYRot();
		this.setYBodyRot(this.getYRot());
		this.setYHeadRot(this.getYRot());
		startAction(Action.SPAWN, style.scene().spawnTicks(), 0);
	}

	/** Whether it is still making its entrance. */
	public boolean isAppearing() {
		return isDoing(Action.SPAWN);
	}

	/** How much of its entrance is over, from 0 to 1. */
	public float appeared() {
		return isAppearing() ? (float) actionTicks() / style.scene().spawnTicks() : 1.0f;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return (!isAppearing() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) && super.hurtServer(level, source, damage);
	}

	@Override
	protected boolean isImmobile() {
		return isAppearing() || super.isImmobile();
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isAppearing() && super.canBeSeenAsEnemy(); // companions wait for it
	}

	@Override
	protected void tickDeath() {
		this.deathTime++;
		if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
			return;
		}
		scene().death().at(new BossScene.Stage(level, this), this.deathTime);
		if (this.deathTime >= scene().deathTicks()) {
			level.broadcastEntityEvent(this, EntityEvent.POOF);
			this.remove(RemovalReason.KILLED);
		}
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		phase = newPhase;
		if (newPhase > 1) {
			callIn = 0; // calls as soon as its hands are free
			if (!sounds("roar", 1.0f)) {
				sounds("toll", 1.0f); // it has no voice to roar with
			}
		}
	}

	@Override
	public boolean usesRoomHelpers() {
		return false;
	}

	@Override
	public boolean leavesRoomForWave() {
		return !isDoing(Action.BREATH) && !isDoing(Action.SLAM) && !isDoing(Action.DASH) && flashes == 0;
	}

	@Override
	public void onWave(boolean coming) {
		wave = coming;
	}

	/** The next swing when somebody is in reach: two sweeps, then a slam; the last phase has no pause between them. */
	protected void attack() {
		if (style.flurry() != null) { // cut, flurry, cut, slam
			swings++;
			if (swings % 2 == 0 && (wave || swings % 4 == 2)) {
				flurry();
			} else if (swings % 4 == 0) {
				slam();
			} else {
				sweep();
			}
			return;
		}
		if (!wave && ++swings % 3 == 0) {
			slam();
		} else {
			sweep();
		}
	}

	public void sweep() {
		startAction(Action.SLASH, style.sweep().length() - (phase >= 3 ? 4 : 0), style.sweep().blow());
	}

	public void slam() {
		farSlamIn = FAR_SLAM_EVERY;
		startAction(Action.SLAM, style.slam().length() - (phase >= 3 ? 4 : 0), style.slam().blow());
	}

	/** What only one from the harder form of its dungeon does. */
	public void infusedAttack() {}

	/** To be asked once a tick: whether it is time for that. Counted while it swings as well, or it would never come beside somebody who stays there. */
	protected final boolean infusedTurn() {
		if (!isInfused() || this.getTarget() == null || isAppearing() || --infusedIn > 0 || busy()) {
			return false;
		}
		infusedIn = INFUSED_EVERY[phase()];
		return true;
	}

	/** Whether a ring runs outwards from its slam. */
	protected boolean ripples() {
		return phase > 1;
	}

	/** How it comes and goes. */
	protected BossScene scene() {
		return style.scene();
	}

	public void breathe() {
		breathesAgain = phase >= 3 && !breathesAgain;
		breathIn = BREATH_EVERY;
		drenched.clear();
		startAction(Action.BREATH, style.breath().length(), style.breath().from());
	}

	public void flurry() {
		startAction(Action.FLURRY, style.flurry().length(), style.flurry().blows().get(0));
	}

	public void flash() {
		flash(phase >= 3 ? FLASHES - 1 : 0);
	}

	private void flash(int more) {
		flashes = more;
		flashIn = FLASH_EVERY;
		cut.clear();
		startAction(Action.DASH, more > 0 ? style.flash().chained() : style.flash().length(), style.flash().blow());
	}

	@Override
	protected int committed(Action what) {
		return what == Action.DASH ? style.flash().locked() : super.committed(what);
	}

	public void call() {
		callIn = CALL_EVERY;
		startAction(Action.SUMMON, style.call().length(), style.call().blow());
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!lanes.isEmpty() && this.level() instanceof ServerLevel level) {
			lanes.removeIf(lane -> follow(level, lane));
		}
		LivingEntity target = this.getTarget();
		if (!(this.level() instanceof ServerLevel level) || busy() || target == null || !this.isAlive()) {
			return;
		}
		if (flashes > 0) {
			flash(flashes - 1);
			return;
		}
		if (breathesAgain) {
			if (canBreatheAt(target)) {
				breathe();
				return;
			}
			breathesAgain = false;
		}
		if (phase > 1 && style.call() != null && --callIn <= 0) {
			forgetTheFallen(level);
			if (soldiers.size() < SOLDIERS || phase >= 3 && acolytes.isEmpty()) {
				call();
				return;
			}
			callIn = 100;
		}
		if (startsOther(level, target)) {
			return;
		}
		if (wave) {
			return;
		}
		Breath breath = style.breath();
		if (breath != null && --breathIn <= 0 && canBreatheAt(target)) {
			breathe();
			return;
		}
		Flash flash = style.flash();
		if (flash != null && --flashIn <= 0) {
			double distance = this.distanceTo(target);
			// at those who stay away, and after a while at anybody
			if (!wave && distance < flash.distance() + 2.0 && (distance > flash.near() || flashIn < -80) && this.hasLineOfSight(target)) {
				flash();
				return;
			}
		}
		// A slam that reaches far in front is also thrown at somebody who stays away.
		double ahead = style.slam() == null ? 0.0 : style.slam().ahead();
		if (ahead > 0 && !(this instanceof Reaper) && --farSlamIn <= 0) { // who throws his axe further
			double distance = this.distanceTo(target);
			if (distance > ahead - 1.0 && distance < ahead + style.slam().radius() && this.hasLineOfSight(target)) {
				slam();
			}
		}
	}

	/** Called while its hands are free: the place for attacks that only one of them has. True if it started one. */
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		return false;
	}

	private boolean canBreatheAt(LivingEntity target) {
		double distance = this.distanceTo(target);
		return !wave && distance > style.breath().near() && distance < style.breath().far() && this.hasLineOfSight(target);
	}

	private void forgetTheFallen(ServerLevel level) {
		for (List<UUID> called : List.of(soldiers, acolytes)) {
			called.removeIf(id -> {
				Entity e = level.getEntity(id);
				return e == null || !e.isAlive();
			});
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.SPAWN) {
			style.scene().spawn().at(new BossScene.Stage(level, this), ticks);
		}
		Slam slam = style.slam();
		if (what == Action.SLAM && ticks < slam.blow() && ticks % 4 == 1) {
			ring(level, slam.mark(), before(slam.ahead(), 0.0), slam.radius());
		}
		if (what == Action.SLAM && ticks > slam.blow() && ripples()) {
			ripple(level, slam, slam.radius() + (ticks - slam.blow()) * RIPPLE_SPEED);
		}
		if (what == Action.BREATH) {
			breath(level, style.breath(), ticks);
		}
		if (what == Action.DASH) {
			rush(level, style.flash(), ticks);
		}
		if (what == Action.FLURRY) {
			flurry(level, style.flurry(), ticks);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		switch (what) {
			case SLASH -> {
				foesInFront(level, style.sweep().reach(), style.sweep().arc()).forEach(e -> strike(level, e, 1.0f, 0.8));
				soundsLike(what, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.5f);
			}
			case SLAM -> slamBlow(level);
			case SUMMON -> callBlow(level);
			default -> {}
		}
	}

	private void flurry(ServerLevel level, Flurry flurry, int ticks) {
		int n = flurry.blows().indexOf(ticks);
		boolean last = n == flurry.blows().size() - 1;
		if (ticks < flurry.blows().get(flurry.blows().size() - 1) && ticks % 5 == 1) { // as far as the last one will reach
			double away = flurry.lastReach() + this.getBbWidth() / 2.0;
			for (double yaw = -flurry.arc(); yaw <= flurry.arc(); yaw += 6.0) {
				mark(level, style.slam().mark(), yaw, away);
			}
		}
		if (n < 0) {
			return;
		}
		foesInFront(level, last ? flurry.lastReach() : flurry.reach(), flurry.arc()).forEach(e -> {
			if (n > 0) {
				e.invulnerableTime = 0; // too quick for the usual pause between two hits
			}
			strike(level, e, last ? 1.1f : 0.5f, last ? 1.0 : 0.1);
		});
		for (double yaw = -flurry.arc(); yaw <= flurry.arc(); yaw += 8.0) {
			Vec3 at = inDirection(yaw, (last ? flurry.lastReach() : flurry.reach()) * 0.8 + this.getBbWidth() / 2.0, 1.2);
			level.sendParticles(style.slam().burst(), at.x, at.y, at.z, 2, 0.15, 0.3, 0.15, 0.1);
		}
		if (last) {
			sounds("flurry.last", 1.0f);
		} else if (n > 0) { // the first is the blow of the action, and sounds by itself
			sounds("flurry.blow", 1.0f + n * 0.08f);
		}
	}

	/** How far it can go straight ahead before something is in its way. */
	protected double wayAhead(ServerLevel level, double furthest) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		AABB body = this.getBoundingBox().deflate(0.05, 0.05, 0.05);
		for (double away = 0.5; away <= furthest; away += 0.5) {
			if (!level.noBlockCollision(this, body.move(facing.scale(away)))) {
				return away - 0.5;
			}
		}
		return furthest;
	}

	private void rush(ServerLevel level, Flash flash, int ticks) {
		if (ticks < flash.blow()) {
			if (ticks % 4 == 1 || ticks == flash.blow() - flash.locked()) {
				lane(level, before(0.0, 0.0), before(wayAhead(level, flash.distance()) + this.getBbWidth() / 2.0, 0.0));
			}
			if (ticks == flash.blow() - flash.locked()) {
			}
			return;
		}
		if (ticks == flash.blow()) {
			run = wayAhead(level, flash.distance());
			rushedFrom = this.position();
			return;
		}
		if (ticks > flash.blow() + flash.rush()) {
			return;
		}
		AABB swept = this.getBoundingBox();
		this.move(MoverType.SELF, Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(run / flash.rush()));
		swept = swept.minmax(this.getBoundingBox());
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, swept, this::isFoe)) {
			// the box around a slanting way is wider than the way
			if (aside(e.position(), rushedFrom, this.position()) <= LANE + e.getBbWidth() / 2.0 && cut.add(e.getUUID())) {
				strike(level, e, 1.3f, 0.5);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 1.5, this.getZ(), 24, 0.6, 1.2, 0.6, 0.3);
		if (ticks == flash.blow() + flash.rush() && phase > 1) {
			lanes.add(new Lane(rushedFrom, this.position()));
		}
	}

	/** How far from the line between two points something is, seen from above. */
	private static double aside(Vec3 at, Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from).multiply(1.0, 0.0, 1.0);
		Vec3 there = at.subtract(from).multiply(1.0, 0.0, 1.0);
		double along = way.lengthSqr() < 1.0E-4 ? 0.0 : Mth.clamp(there.dot(way) / way.lengthSqr(), 0.0, 1.0);
		return there.subtract(way.scale(along)).length();
	}

	/** Marks both edges of a lane. */
	private void lane(ServerLevel level, Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from).multiply(1.0, 0.0, 1.0);
		if (way.lengthSqr() < 0.01) {
			return;
		}
		Vec3 side = new Vec3(-way.z, 0.0, way.x).normalize().scale(LANE);
		Sparks.line(level, from.add(side).add(0.0, 0.15, 0.0), to.add(side).add(0.0, 0.15, 0.0));
		Sparks.line(level, from.subtract(side).add(0.0, 0.15, 0.0), to.subtract(side).add(0.0, 0.15, 0.0));
	}

	/** Lightning after a rush. True when it is over. */
	private boolean follow(ServerLevel level, Lane lane) {
		lane.in--;
		if (!this.isAlive()) {
			return true;
		}
		if (lane.in > 0) {
			if (lane.in % 4 == 2) {
				lane(level, lane.from, lane.to);
			}
			return false;
		}
		Vec3 up = new Vec3(0.0, 0.5, 0.0);
		Sparks.bolt(level, lane.from.add(up), lane.to.add(up));
		int strikes = (int) Math.max(1, lane.from.distanceTo(lane.to) / 2.0);
		for (int i = 0; i <= strikes; i++) {
			Sparks.strike(level, lane.from.lerp(lane.to, (double) i / strikes));
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(lane.from, lane.to).inflate(LANE + 1.0, 2.0, LANE + 1.0), this::isFoe)) {
			if (aside(e.position(), lane.from, lane.to) <= LANE) {
				strike(level, e, 0.7f, 0.2);
			}
		}
		Vec3 middle = lane.from.lerp(lane.to, 0.5);
		soundsAt("dash.follow", middle, 1.0f);
		return true;
	}

	/** The ring of water, or of lightning, as wide as it is now: it hits whoever stands on the floor where it passes, once. */
	private void ripple(ServerLevel level, Slam slam, double radius) {
		if (radius > slam.ripple()) {
			return;
		}
		Vec3 centre = before(slam.ahead(), 0.0);
		for (LivingEntity e : foesOnRing(level, centre, radius, RIPPLE_SPEED)) {
			if (rippled.add(e.getUUID()) && strike(level, e, 0.6f, 0.7)) {
				e.extinguishFire();
			}
		}
		int points = (int) Math.round(radius * 5.0);
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2.0 * i / points;
			double x = centre.x + Math.cos(angle) * radius;
			double z = centre.z + Math.sin(angle) * radius;
			level.sendParticles(slam.burst(), x, centre.y + 0.2, z, 4, 0.15, 0.1, 0.15, 0.1);
			if (i % 3 == 0 && slam.burst() == ParticleTypes.SPLASH) {
				level.sendParticles(ParticleTypes.CLOUD, x, centre.y + 0.2, z, 0, Math.cos(angle), 0.1, Math.sin(angle), 0.15);
			}
		}
	}

	/**
	 * First all the jet will sweep is outlined, and a line runs across it the way the jet will; then it hits everybody it
	 * passes, once.
	 */
	private void breath(ServerLevel level, Breath breath, int ticks) {
		if (ticks < breath.from()) {
			ParticleOptions mark = style.slam().mark();
			if (ticks % 4 == 1) {
				for (double away = breath.near(); away <= breath.far(); away += 0.5) {
					mark(level, mark, breath.yaw(), away);
					mark(level, mark, -breath.yaw(), away);
				}
				for (double yaw = -breath.yaw(); yaw <= breath.yaw(); yaw += 4.0) {
					mark(level, mark, yaw, breath.near());
					mark(level, mark, yaw, breath.far());
				}
			}
			double yaw = breath.yaw() * (1.0 - 2.0 * ticks / breath.from());
			for (double away = breath.near(); ticks % 2 == 0 && away <= breath.far(); away += 0.8) {
				mark(level, ParticleTypes.SPLASH, yaw, away);
				mark(level, mark, yaw, away);
			}
			return;
		}
		if (ticks > breath.to()) {
			return;
		}
		double yaw = breath.yawAt(ticks);
		// it turns about four degrees a tick: what lies between this tick and the last is hit as well
		double turned = 2.0 * breath.yaw() / (breath.to() - breath.from());
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(breath.far()), this::isFoe)) {
			Vec3 way = e.position().subtract(this.position());
			double away = way.horizontalDistance();
			if (away < breath.near() || away > breath.far() || way.y > 2.5 || way.y < -2.5 || drenched.contains(e.getUUID())) {
				continue;
			}
			double to = Mth.wrapDegrees(Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0 - this.yBodyRot);
			double reach = Math.toDegrees(Math.atan2(breath.halfWidth() + e.getBbWidth() / 2.0, away)) + turned / 2.0;
			if (Math.abs(to - (yaw + turned / 2.0)) <= reach && this.hasLineOfSight(e)) {
				drenched.add(e.getUUID());
				if (strike(level, e, 1.0f, 1.4)) {
					e.extinguishFire();
				}
			}
		}
		Vec3 lands = inDirection(yaw, breath.far() - 1.0, 0.0);
		level.sendParticles(ParticleTypes.SPLASH, lands.x, lands.y + 0.2, lands.z, 30, 0.6, 0.2, 0.6, 0.3);
		level.sendParticles(ParticleTypes.POOF, lands.x, lands.y + 0.2, lands.z, 2, 0.4, 0.1, 0.4, 0.02);
	}

	private void mark(ServerLevel level, ParticleOptions particle, double yaw, double away) {
		Vec3 at = inDirection(yaw, away, 0.0);
		level.sendParticles(particle, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	/** A point {@code away} blocks off, {@code yaw} degrees to the right of where it faces. */
	protected Vec3 inDirection(double yaw, double away, double up) {
		return this.position().add(Vec3.directionFromRotation(0.0f, this.yBodyRot + (float) yaw).scale(away)).add(0.0, up, 0.0);
	}

	private void slamBlow(ServerLevel level) {
		Slam slam = style.slam();
		Vec3 centre = before(slam.ahead(), 0.0);
		Set<LivingEntity> hit = new HashSet<>(foesAround(level, centre, slam.radius()));
		if (slam.ahead() > 0) {
			hit.addAll(foesInFront(level, slam.ahead() - this.getBbWidth() / 2.0, 20)); // under the weapon
		}
		rippled.clear();
		for (LivingEntity e : hit) {
			rippled.add(e.getUUID()); // whoever jumped over it need not jump again at once
			if (e.onGround() && strike(level, e, 1.25f, 1.0)) {
				e.push(0.0, 0.45, 0.0);
				if (slam.burns()) {
					e.igniteForSeconds(3);
				}
			}
		}
		if (slam.burst() != ParticleTypes.LARGE_SMOKE) { // white clouds do not go with darkness
			level.sendParticles(ParticleTypes.EXPLOSION, centre.x, centre.y + 0.3, centre.z, 12, slam.radius() / 2.0, 0.1, slam.radius() / 2.0, 0.0);
		}
		level.sendParticles(slam.burst(), centre.x, centre.y + 0.3, centre.z, 40, slam.radius() / 2.0, 0.5, slam.radius() / 2.0, 0.02);
		soundsLike(Action.SLAM, SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
	}

	protected void callBlow(ServerLevel level) {
		Call call = style.call();
		forgetTheFallen(level);
		for (int i = soldiers.size(); i < SOLDIERS; i++) {
			raise(level, call.soldier().get(), EnemyRole.FRONT, i == 0 ? call.side() : -call.side(), call.ahead());
		}
		if (phase >= 3 && acolytes.isEmpty()) {
			raise(level, call.acolyte().get(), EnemyRole.SUPPORT, 0.0, -2.0);
		}
		soundsLike(Action.SUMMON, SoundEvents.EVOKER_CAST_SPELL, 1.5f, 0.7f);
	}

	/** One helper; it counts as part of the fight if the boss does. */
	private void raise(ServerLevel level, EntityType<? extends DungeonMonster> type, EnemyRole role, double side, double ahead) {
		DungeonMonster helper = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (helper == null) {
			return;
		}
		Vec3 spot = before(ahead, side);
		helper.snapTo(spot.x, spot.y, spot.z, this.yBodyRot, 0.0f);
		if (!level.noCollision(helper)) {
			helper.snapTo(this.getX(), this.getY(), this.getZ(), this.yBodyRot, 0.0f);
		}
		if (this.entityTags().contains(DungeonFight.TAG)) {
			DungeonFight.join(helper, this);
			helper.addTag(role.entityTag());
			helper.setPersistenceRequired();
		}
		helper.infuse(this.infusion());
		helper.setTarget(this.getTarget());
		level.addFreshEntity(helper);
		level.sendParticles(style.call().sparks(), helper.getX(), helper.getY() + 0.6, helper.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
		(role == EnemyRole.FRONT ? soldiers : acolytes).add(helper.getUUID());
	}

	@Override
	protected float loudness() {
		return 2.5f;
	}

	@Override
	protected float getSoundVolume() {
		return own("idle") != null ? 2.0f : super.getSoundVolume();
	}

	@Override
	public int getAmbientSoundInterval() {
		return 100;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		SoundEvent own = super.getAmbientSound();
		return own != null ? own : style.voice();
	}

	@Override
	public float getVoicePitch() {
		return own("idle") != null ? super.getVoicePitch() : style.pitch();
	}
}
