package com.delversrealm.enemy;

import com.delversrealm.ally.Allies;
import com.delversrealm.dungeon.Chancel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The master of the cathedral. He strikes with his crosier, lets light fall where he beats the floor with it, and sends a ray of light from
 * each of his four wings. When he has lost a quarter of his health, and again when he is down to 40%, he rises to his pulpit, where
 * nothing hurts him, and passes {@link Judgment judgment}: he shows a colour, and all of the floor that has another one burns. If nobody was
 * burnt he is stunned for a while when he comes down. Away from the cathedral he has no pulpit and only fights.
 */
public class JudgmentArchbishop extends Boss {
	/** His health, as a share, at the end of his first and second phase. */
	private static final float[] ENDS = {0.75f, 0.4f, 0.0f};

	private static final int ATTACK = 26;
	private static final int ATTACKS = 14;
	private static final double CROSIER = 3.7;

	private static final int RAYS = 40;
	/** When the rays leave his wings, and until when they burn. */
	public static final int RAYS_FROM = 24;
	public static final int RAYS_TO = 34;
	private static final int RAYS_LOCKED = 9;
	private static final double RAY_WIDE = 0.6;
	private static final double RAY_FAR = 24.0;
	/** Where the rays go, in degrees to his right: those of the red, violet, yellow and blue wing. The second time they go where there was room between them. */
	private static final double[] FAN = {33.0, 11.0, -11.0, -33.0};
	public static final Judgment.Hue[] FAN_HUES = {Judgment.Hue.RED, Judgment.Hue.VIOLET, Judgment.Hue.YELLOW, Judgment.Hue.BLUE};
	private static final double SHIFT = 11.0;

	private static final int CROSS = 100;
	/** From when to when the four rays around him burn, and when they turn back in the last phase. */
	public static final int CROSS_FROM = 24;
	public static final int CROSS_TO = 88;
	private static final int TURNS_BACK = 58;
	private static final int HALTS = 8;
	/** Degrees a tick, and how long it takes them to get so fast. */
	private static final double TURNS = 1.2;
	private static final double STARTS = 10.0;
	/** Nobody is burnt again so soon. */
	private static final int SPARES = 12;

	private static final int ASCEND = 32;
	private static final int DESCEND = 24;
	/** The ticks of those during which he is in the air. */
	private static final int UP_FROM = 21;
	private static final int UP_TO = 28;
	private static final int DOWN_FROM = 4;
	private static final int DOWN_TO = 18;
	private static final int CALL = 20;
	private static final int CALLS = 10;
	/** His pose on the pulpit begins anew after so many ticks: that is when he can go on to something else. */
	private static final int IDLE = 40;
	private static final int FOR_EVER = Integer.MAX_VALUE;
	/** How long he rests when he has come down, and how long if nobody was burnt. */
	private static final int RESTS = 30;
	public static final int STUNNED = 110;

	/** One floor: how it is divided, and the ticks from the colour to the fire. */
	public record Trial(Judgment.Pattern pattern, int limit) {}

	/** What he asks the first time, and the second. */
	private static final List<List<Trial>> TRIALS = List.of(
			List.of(new Trial(Judgment.Pattern.QUARTERS, 84), new Trial(Judgment.Pattern.STRIPES, 72), new Trial(Judgment.Pattern.PATCHES, 66)),
			List.of(new Trial(Judgment.Pattern.TRIANGLES, 80), new Trial(Judgment.Pattern.PATCHES, 60), new Trial(Judgment.Pattern.RINGS, 56), new Trial(Judgment.Pattern.STRIPES, 52)));

	private enum Stage { FREE, RISING, JUDGING, COMING_DOWN }

	/** Which of his wings shines: 0 to 3, 4 for none and -1 for all. */
	private static final EntityDataAccessor<Integer> WING = SynchedEntityData.defineId(JudgmentArchbishop.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SHIFTED = SynchedEntityData.defineId(JudgmentArchbishop.class, EntityDataSerializers.BOOLEAN);
	/** How the cross turns: 1 to his right, -1 to his left; 2 and -2 if it also turns back. */
	private static final EntityDataAccessor<Integer> TURN = SynchedEntityData.defineId(JudgmentArchbishop.class, EntityDataSerializers.INT);

	private Stage stage = Stage.FREE;
	private Chancel chancel;
	private boolean doomed;
	private Judgment judgment;
	private List<Trial> trials = List.of();
	private int trial;
	/** Ticks until the next thing happens: while he waits on the pulpit, and until the floor burns. */
	private int wait;
	private int burnsIn;
	private Judgment.Hue last;
	private boolean flawless;
	private Vec3 from;
	private int raysIn = 110;
	private boolean raysAgain;
	private final Set<UUID> pierced = new HashSet<>();
	/** When the cross last burnt them. */
	private final Map<UUID, Integer> crossed = new HashMap<>();

	public JudgmentArchbishop(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
		this.xpReward = 250;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WING, -1);
		builder.define(SHIFTED, false);
		builder.define(TURN, 1);
	}

	/** Whether he is on his way to the pulpit, stands there or comes back; nothing hurts him then. */
	public boolean isJudging() {
		return stage != null && stage != Stage.FREE;
	}

	public boolean isStunned() {
		return isDoing(Action.STAGGER);
	}

	/** The floor on which he passes judgment, or null. */
	public Judgment judgment() {
		return judgment;
	}

	public static List<List<Trial>> trials() {
		return TRIALS;
	}

	public int wing() {
		return this.entityData.get(WING);
	}

	// ---------------------------------------------------------------- what the fight tells him, and what it hears from him

	/** This is his church. */
	public void serves(Chancel where) {
		chancel = where;
	}

	@Override
	public float phaseEnds(int phase) {
		return ENDS[phase - 1];
	}

	@Override
	public String phaseText(int phase) {
		return "dungeon.delversrealm.archbishop.phase" + phase;
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		super.onDungeonPhase(newPhase);
		if (newPhase >= 2 && chancel != null && !isJudging()) {
			rise(TRIALS.get(newPhase - 2));
		}
	}

	@Override
	public boolean usesRoomHazards() {
		return false;
	}

	@Override
	public Component barText() {
		if (stage != Stage.JUDGING || judgment == null || trial >= trials.size()) {
			return null;
		}
		Judgment.Hue hue = burnsIn > 0 ? judgment.called() : null;
		return hue == null ? Component.translatable("dungeon.delversrealm.archbishop.wait", trial + 1, trials.size())
				: Component.translatable("dungeon.delversrealm.archbishop.go", trial + 1, trials.size(), order(hue));
	}

	@Override
	public float barLeft() {
		return burnsIn > 0 && judgment != null && judgment.called() != null ? (float) burnsIn / judgment.limit() : 1.0f;
	}

	@Override
	public BossEvent.BossBarColor barColour() {
		Judgment.Hue hue = judgment == null || burnsIn <= 0 ? null : judgment.called();
		return hue == null ? BossEvent.BossBarColor.WHITE : hue.bar;
	}

	private static Component order(Judgment.Hue hue) {
		return Component.translatable("dungeon.delversrealm.archbishop." + hue.id()).withStyle(hue.text, ChatFormatting.BOLD);
	}

	private void tell(Component text) {
		for (LivingEntity e : chancel.within()) {
			if (e instanceof ServerPlayer player) {
				player.sendSystemMessage(text, true);
			}
		}
	}

	/** Heard by everybody in the room as if it was beside them: their ears are high above it. */
	private void toll(String what, float pitch) {
		for (LivingEntity e : chancel.within()) {
			if (e instanceof ServerPlayer player) {
				chancel.level().playSound(null, player.getX(), player.getY(), player.getZ(), com.delversrealm.sound.ModSounds.get(what), SoundSource.HOSTILE, 3.0f, pitch);
			}
		}
	}

	@Override
	protected String kin() {
		return "mist_sovereign";
	}

	// ---------------------------------------------------------------- how he fights

	@Override
	public boolean busy() {
		return super.busy() || isJudging();
	}

	@Override
	public void sweep() {
		startAction(Action.ATTACK, ATTACK, ATTACKS);
	}

	@Override
	protected boolean ripples() {
		return false;
	}

	/** Light from his wings, in front of him and as far as the walls. */
	public void rays() {
		raysAgain = phase() >= 2 && !raysAgain;
		raysIn = phase() >= 3 ? 110 : 150;
		this.entityData.set(SHIFTED, phase() >= 2 && !raysAgain);
		pierced.clear();
		startAction(Action.RAYS, RAYS, RAYS_FROM);
	}

	/** Four rays, one to each side, that turn around him for a while. */
	@Override
	public void infusedAttack() {
		raysAgain = false;
		crossed.clear();
		this.entityData.set(TURN, (this.random.nextBoolean() ? 1 : -1) * (phase() >= 3 ? 2 : 1));
		startAction(Action.CROSS, CROSS, CROSS_FROM);
		if (chancel != null) {
			tell(Component.translatable("dungeon.delversrealm.archbishop.cross").withStyle(ChatFormatting.LIGHT_PURPLE));
		}
	}

	/** How far something has turned that slowly gets faster. */
	private static double turned(double ticks) {
		double t = Math.max(0.0, ticks);
		return TURNS * (t < STARTS ? t * t / (2.0 * STARTS) : t - STARTS / 2.0);
	}

	/** One of the four rays of the cross, that many ticks after it began. Known on both sides. */
	public Vec3[] cross(int which, double ticks) {
		int turn = this.entityData.get(TURN);
		double t = Math.min(ticks, CROSS_TO);
		double angle = turned((Math.abs(turn) == 2 ? Math.min(t, TURNS_BACK) : t) - CROSS_FROM) - (Math.abs(turn) == 2 ? turned(t - TURNS_BACK - HALTS) : 0.0);
		return beam(this.yBodyRot + 90.0 * which + Math.signum(turn) * angle);
	}

	private void turnCross(ServerLevel level, int ticks) {
		for (int i = 0; i < 4; i++) {
			Vec3[] ray = cross(i, ticks);
			for (LivingEntity e : along(level, ray)) {
				if (ticks - crossed.getOrDefault(e.getUUID(), -SPARES) >= SPARES && strike(level, e, 0.8f, 0.2)) {
					crossed.put(e.getUUID(), ticks);
				}
			}
			if (this.tickCount % 3 == 0) {
				level.sendParticles(new DustParticleOptions(FAN_HUES[i].colour, 1.4f), ray[1].x, ray[1].y, ray[1].z, 3, 0.2, 0.3, 0.2, 0.0);
			}
		}
		if ((ticks - CROSS_FROM) % 16 == 8) {
			sounds("cross.turn", 1.0f);
		}
	}

	@Override
	protected int committed(Action what) {
		return isJudging() || what == Action.STAGGER || what == Action.CROSS ? Integer.MAX_VALUE / 2 : what == Action.RAYS ? RAYS_LOCKED : super.committed(what);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		if (raysAgain || --raysIn <= 0 && this.distanceTo(target) < 18.0 && this.hasLineOfSight(target)) {
			rays();
			return true;
		}
		return false;
	}

	/** Where a ray goes: from before him to the next wall. Known on both sides. */
	public Vec3[] ray(int which) {
		return beam(this.yBodyRot + FAN[which] + (this.entityData.get(SHIFTED) ? SHIFT : 0.0));
	}

	/** In that direction, in degrees. */
	private Vec3[] beam(double degrees) {
		Vec3 begin = this.position().add(0.0, 1.0, 0.0);
		double yaw = Math.toRadians(degrees);
		Vec3 way = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		HitResult wall = this.level().clip(new ClipContext(begin, begin.add(way.scale(RAY_FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return new Vec3[] {begin.add(way.scale(this.getBbWidth() / 2.0 + 0.6)), wall.getLocation()};
	}

	/** Whoever stands in that ray. */
	private List<LivingEntity> along(ServerLevel level, Vec3[] ray) {
		Vec3 way = ray[1].subtract(ray[0]);
		return level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(ray[0], ray[1]).inflate(1.5), e -> {
			Vec3 there = e.position().subtract(ray[0]).multiply(1.0, 0.0, 1.0);
			double along = Math.clamp(there.dot(way) / way.lengthSqr(), 0.0, 1.0);
			return isFoe(e) && there.subtract(way.scale(along)).horizontalDistance() < RAY_WIDE + e.getBbWidth() / 2.0 && Math.abs(e.getY() + 1.0 - ray[0].y) < 1.6;
		});
	}

	private void burnAlong(ServerLevel level) {
		for (int i = 0; i < FAN.length; i++) {
			Vec3[] ray = ray(i);
			for (LivingEntity e : along(level, ray)) {
				if (pierced.add(e.getUUID())) {
					strike(level, e, 1.0f, 0.3);
				}
			}
			if (this.tickCount % 2 == 0) {
				level.sendParticles(new DustParticleOptions(FAN_HUES[i].colour, 1.4f), ray[1].x, ray[1].y, ray[1].z, 4, 0.2, 0.3, 0.2, 0.0);
			}
		}
	}

	/** Light falls where his foes stand and in some other places. */
	private void lights(ServerLevel level, int others, int falls) {
		List<Vec3> places = new ArrayList<>();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(18.0, 6.0, 18.0), this::isFoe)) {
			if (!Allies.is(e) && (chancel == null ? this.hasLineOfSight(e) : chancel.inside().contains(e.position()))) {
				places.add(e.position());
			}
		}
		for (int i = 0, tries = 0; i < others && tries < 40; tries++) {
			double angle = this.random.nextDouble() * Math.PI * 2.0;
			double away = 3.0 + this.random.nextDouble() * 8.0;
			Vec3 at = this.position().add(Math.cos(angle) * away, 0.0, Math.sin(angle) * away);
			if (places.stream().allMatch(p -> p.distanceToSqr(at) > 9.0)) {
				places.add(at);
				i++;
			}
		}
		for (Vec3 at : places) {
			BlockPos floor = BlockPos.containing(at.x, this.getY() + 0.1, at.z);
			if (!level.getBlockState(floor).isSolidRender() && level.getBlockState(floor.below()).isSolidRender()) {
				LightPillar.mark(level, this, new Vec3(at.x, floor.getY(), at.z), Judgment.Hue.values()[this.random.nextInt(4)], falls);
			}
		}
	}

	/** A light has fallen there. */
	void falls(Vec3 at) {
		soundsAt("volley.blow", at, 0.9f + this.random.nextFloat() * 0.3f);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.SLAM && ticks == 3) {
			lights(level, phase() >= 2 ? 6 : 3, style().slam().blow() - 3);
		} else if (what == Action.SLAM && ticks == style().slam().blow() + 2 && phase() >= 3) {
			lights(level, 2, 18);
		} else if (what == Action.RAYS && ticks >= RAYS_FROM && ticks <= RAYS_TO) {
			burnAlong(level);
		} else if (what == Action.CROSS && ticks >= CROSS_FROM && ticks <= CROSS_TO) {
			turnCross(level, ticks);
		} else if (what == Action.STAGGER && ticks % 5 == 0) {
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 4.2, this.getZ(), 6, 0.5, 0.2, 0.5, 0.05);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		if (what == Action.ATTACK) {
			for (LivingEntity e : foesInFront(level, CROSIER - this.getBbWidth() / 2.0, 36)) {
				strike(level, e, 1.1f, 0.8);
			}
			Vec3 at = before(CROSIER - 0.6, 0.0);
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 16, 0.5, 0.2, 0.5, 0.08);
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.3, 0.1, 0.3, 0.0);
			sounds("slash.blow", 0.8f);
		} else if (what == Action.RAYS) {
			sounds("volley.blow", 0.7f);
			sounds("toll", 1.3f);
		}
	}

	// ---------------------------------------------------------------- how he passes judgment

	private float inwards() {
		return chancel.forward().getOpposite().toYRot();
	}

	private void face(float yaw) {
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	private void rise(List<Trial> asked) {
		stopAction();
		trials = asked;
		trial = 0;
		flawless = true;
		last = null;
		raysAgain = false;
		stage = Stage.RISING;
		this.setTarget(null);
		this.getNavigation().stop();
		from = this.position();
		face(inwards());
		startAction(Action.ASCEND, ASCEND, UP_FROM);
		sounds("ward.raise", 1.0f);
	}

	/** Along an arc; {@code done} from 0 to 1. */
	private void fly(Vec3 to, double done, double arc) {
		double s = done * done * (3.0 - 2.0 * done);
		Vec3 at = from.lerp(to, s).add(0.0, Math.sin(Math.PI * s) * arc, 0.0);
		this.setNoGravity(true);
		this.noPhysics = true;
		this.setDeltaMovement(Vec3.ZERO);
		this.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0f);
	}

	private void land(Vec3 at) {
		this.setNoGravity(false);
		this.noPhysics = false;
		this.setDeltaMovement(Vec3.ZERO);
		this.snapTo(at.x, at.y, at.z, this.getYRot(), 0.0f);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel && this.isAlive() && infusedTurn()) {
			infusedAttack();
		}
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || stage == Stage.FREE) {
			return;
		}
		this.getNavigation().stop();
		switch (stage) {
			case RISING -> {
				int t = actionTicks();
				if (super.busy() && t >= UP_FROM && t <= UP_TO) {
					fly(chancel.pulpit(), (double) (t - UP_FROM) / (UP_TO - UP_FROM), 3.0);
					level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 8, 0.6, 0.8, 0.6, 0.02);
				}
				if (t == UP_FROM - 5) {
					judgment = Judgment.begin(this, chancel, trials == TRIALS.get(0));
				}
				if (!super.busy()) {
					land(chancel.pulpit());
					stage = Stage.JUDGING;
					this.entityData.set(WING, 4);
					startAction(Action.JUDGE_IDLE, FOR_EVER, 0);
					paint();
					wait = IDLE;
				}
			}
			case JUDGING -> judge(level);
			case COMING_DOWN -> {
				int t = actionTicks();
				if (super.busy() && t >= DOWN_FROM && t <= DOWN_TO) {
					fly(chancel.middle(), (double) (t - DOWN_FROM) / (DOWN_TO - DOWN_FROM), 1.0);
				}
				if (t == DOWN_TO) {
					land(chancel.middle());
					sounds("slam.blow", 0.9f);
					level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.2, this.getZ(), 40, 1.6, 0.1, 1.6, 0.05);
				}
				if (!super.busy()) {
					stage = Stage.FREE;
					judgment = null;
					raysIn = 90;
					startAction(Action.STAGGER, flawless ? STUNNED : RESTS, 0);
					if (flawless) {
						sounds("ward.break", 1.0f);
						tell(Component.translatable("dungeon.delversrealm.archbishop.flawless").withStyle(ChatFormatting.GOLD));
					}
				}
			}
			default -> {}
		}
	}

	private void paint() {
		judgment.paint(trials.get(trial).pattern(), this.random.nextInt(24));
		toll("boss_floor.warn", 1.2f);
	}

	private void judge(ServerLevel level) {
		if (this.position().distanceToSqr(chancel.pulpit()) > 1.0E-4) { // whatever moves him: he stays in the middle of his pulpit
			land(chancel.pulpit());
		}
		face(inwards());
		if (wait > 0 && --wait == 0) {
			if (trial >= trials.size()) {
				comeDown();
				return;
			}
			startAction(Action.JUDGE_CALL, CALL, CALLS);
		}
		if (isDoing(Action.JUDGE_CALL) && actionTicks() == CALLS) {
			show();
		}
		if (!super.busy()) {
			startAction(Action.JUDGE_IDLE, FOR_EVER, 0);
		}
		if (burnsIn > 0) {
			burnsIn--;
			if (burnsIn > 0 && burnsIn <= 40 && burnsIn % 10 == 0) {
				for (LivingEntity e : chancel.within()) {
					if (e instanceof ServerPlayer player) {
						level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 3.0f, burnsIn <= 20 ? 1.4f : 1.0f);
					}
				}
			}
			if (burnsIn == 0) {
				burn(level);
			}
		} else if (wait > 0 && trial < trials.size() && judgment.called() != null && judgment.sinceBurning(0.0f) >= Judgment.BURNING + 6) {
			paint();
		}
	}

	private void show() {
		List<Judgment.Hue> hues = new ArrayList<>(List.of(Judgment.Hue.values()));
		hues.remove(last); // so that nobody can stay where they are and be right every time
		last = hues.get(this.random.nextInt(hues.size()));
		burnsIn = trials.get(trial).limit();
		judgment.call(last, burnsIn);
		this.entityData.set(WING, last.ordinal());
		tell(order(last));
		toll("monster.mist_sovereign.toll", 0.9f + last.ordinal() * 0.12f);
	}

	private void burn(ServerLevel level) {
		Judgment.Hue safe = judgment.called();
		for (LivingEntity e : chancel.within()) {
			Judgment.Hue under = judgment.under(e.position());
			// companions stay close to somebody who cannot tell them where to go
			if (isFoe(e) && !Allies.is(e) && under != safe && !isJustBeside(e, safe)) {
				flawless = false;
				e.invulnerableTime = 0;
				strike(level, e, 1.6f, 0.0);
				e.igniteForSeconds(4.0f);
			}
		}
		toll("boss_floor.fire", 1.0f);
		this.entityData.set(WING, 4);
		trial++;
		int idle = actionTicks(); // since his pose began
		wait = Math.max(1, (idle + (trial < trials.size() ? 36 : 22) + IDLE - 1) / IDLE * IDLE - idle);
	}

	/** Whether some part of them is over the colour that is safe. */
	private boolean isJustBeside(LivingEntity e, Judgment.Hue safe) {
		double half = e.getBbWidth() / 2.0;
		for (int x = -1; x <= 1; x += 2) {
			for (int z = -1; z <= 1; z += 2) {
				if (judgment.under(e.position().add(half * x, 0.0, half * z)) == safe) {
					return true;
				}
			}
		}
		return false;
	}

	private void comeDown() {
		stage = Stage.COMING_DOWN;
		this.entityData.set(WING, -1);
		judgment.end();
		from = this.position();
		startAction(Action.DESCEND, DESCEND, DOWN_TO);
		tell(Component.translatable("dungeon.delversrealm.archbishop.over").withStyle(ChatFormatting.GRAY));
	}

	/** The next thing, now: for tests and pictures. */
	public void hurry() {
		wait = Math.min(wait, 1);
	}

	// ---------------------------------------------------------------- what hurts him

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			doomed = true;
			return super.hurtServer(level, source, damage);
		}
		return !isJudging() && super.hurtServer(level, source, damage);
	}

	/** No blow is so hard that it spares anybody his judgment. */
	@Override
	public void setHealth(float health) {
		boolean kept = !this.level().isClientSide() && chancel != null && !doomed && this.isAlive();
		super.setHealth(kept ? Math.max(health, this.getMaxHealth() * ENDS[phase() - 1]) : health);
	}

	@Override
	public boolean canBeSeenAsEnemy() {
		return !isJudging() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPushable() {
		return !isJudging() && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (!isJudging()) {
			super.pushEntities();
		}
	}
}
