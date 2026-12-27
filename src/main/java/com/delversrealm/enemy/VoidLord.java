package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * What was inside of the {@link VoidTitan}: hardly larger than a man, and faster than any. All his blows can be stepped out of, but he
 * lies: each trick has a sign that tells it.
 * <ul>
 * <li>A cut that begins like any other and then does not come: the eye in his left hand is open meanwhile.
 * <li>Shapes that look like him: they throw no shadow. Whoever hits him among them brings him to his knees.
 * <li>He is gone, and comes out behind somebody: light on the floor shows where.
 * <li>Where he has dashed along he leaves shapes that burst after a while.
 * <li>He waits, sword upright, eye open: whoever hits him now is hit. If nobody does he loses his balance.
 * </ul>
 * After a while, and whenever he has lost much, he rises in the middle: beams turn around him and turn back, rings run outwards, and then
 * everything bursts but a few circles. One with a pillar of light is safe, one that flickers is a lie. After that he is tired.
 */
public class VoidLord extends VoidBlade {
	private static final double HEALTH = 900.0;
	private static final float ANGRY = 0.5f;
	/** When he has only so much left he does what he can do best once more at once. */
	private static final float LAST = 0.2f;

	private static final int EMERGE = 60;
	private static final int LANDS = 24;
	private static final int EMERGE_CUTS = 44;
	private static final double EMERGE_REACH = 5.5;

	private static final int SLASH = 16;
	private static final int SLASHES = 8;
	private static final int DELAY = 40;
	private static final int DELAYED = 29;
	private static final int COMBO = 44;
	private static final List<Integer> CUTS = List.of(8, 16, 29);
	private static final double REACH = 2.8;
	private static final double SPIN_REACH = 3.4;

	static final int APPEAR = 6;
	private static final int VANISH = 22;
	private static final int GONE = 8;
	/** Until then the place where he will come out moves with whom he is after. */
	private static final int CHOSEN = 14;
	private static final int BACKSTAB = 18;
	private static final int STABS = 10;
	private static final double BEHIND = 2.6;

	private static final int CAST = 28;
	private static final List<Integer> CASTS = List.of(14, 19, 24);
	private static final double CAST_RADIUS = 2.4;
	private static final int CAST_RIPE = 24;

	private static final int SPLIT = 28;
	private static final int SPLITS = 14;
	/** How far from whom they are after they all are, and how fast they go around. */
	static final double RING = 6.5;
	static final double CIRCLES = 0.3;
	/** They go around so long, and then one after the other dashes. */
	private static final int SHOWN = 34;
	private static final int DASH_EVERY = 12;
	private static final int FOUND = 70;

	private static final int COUNTER = 44;
	private static final int GUARDS_FROM = 6;
	private static final int GUARDS_TO = 36;
	private static final int COUNTER_HIT = 16;
	private static final int COUNTERS = 4;
	private static final int FOOLED = 44;

	private static final int STORM_RISE = 36;
	private static final int WINDS = 24;
	private static final int STORM = 292;
	private static final int STORM_BURST = 60;
	private static final int BURSTS = 44;
	private static final int STORM_END = 24;
	private static final int STORM_TIRED = 130;
	private static final int STORM_FIRST = 7;
	private static final int STORM_AGAIN = 9;
	/** The beams are seen, burn, stand still, turn back, and are gone. */
	private static final int LIT = 26;
	private static final int STANDS = 88;
	private static final int BACK = 106;
	private static final int OUT = 166;
	private static final double BEAM_WIDE = 0.65;
	private static final double BEAM_HIGH = 1.9;
	/** Nobody stays that near to him while he floats. */
	private static final double CALM = 4.5;
	private static final List<Integer> RINGS = List.of(178, 202, 219, 244);
	private static final List<Integer> RINGS_ANGRY = List.of(174, 194, 210, 232, 248);
	private static final int RING_TAKES = 32;
	public static final double SAFE = 3.0;

	private static final int DEATH = 120;
	private static final int SHATTERS = 92;

	/** Degrees the first beam points to the right of north, and what there is of beams: how many times 4, plus 1 while they warn and 2 while they burn. */
	private static final EntityDataAccessor<Float> SPIN = SynchedEntityData.defineId(VoidLord.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> BEAMS = SynchedEntityData.defineId(VoidLord.class, EntityDataSerializers.INT);

	public enum Deed { SLASH, DELAY, COMBO, DASH, BACKSTAB, CAST, SPLIT, COUNTER, STORM }

	private final Deque<Deed> deck = new ArrayDeque<>();
	/** What comes after what he is doing. */
	private final Deque<Runnable> then = new ArrayDeque<>();
	private final List<VoidShade> shapes = new ArrayList<>();
	private Deed deed;
	private boolean everything;
	private int rest;
	private int patience;
	private int untilStorm = STORM_FIRST;
	private boolean enraged;
	private boolean last;
	private boolean only;
	/** He has just been hit so often. */
	private int pressed;
	/** Ticks until he dashes out from among his shapes; -1 when there are none. */
	private int hidesFor = -1;
	private Vec3 stage;
	private Vec3 comesOut;
	private final List<Vec3> safe = new ArrayList<>();
	/** Client side. */
	private float spin;
	private float spinBefore;

	public VoidLord(EntityType<? extends VoidLord> type, Level level) {
		super(type, level);
		this.xpReward = 500;
	}

	/** He comes out of what is left of the titan, with so many times his usual health. */
	public static VoidLord wake(ServerLevel level, Hollow hollow, double tougher) {
		VoidLord lord = new VoidLord(ModEnemies.VOID_LORD, level);
		lord.hollow = hollow;
		lord.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * tougher);
		lord.setHealth(lord.getMaxHealth());
		lord.setPersistenceRequired();
		Vec3 at = comes(hollow);
		lord.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
		lord.face(180.0f);
		lord.startAction(Action.EMERGE, EMERGE, EMERGE_CUTS);
		level.addFreshEntity(lord);
		return lord;
	}

	/** Where he comes down. */
	public static Vec3 comes(Hollow hollow) {
		return hollow.point(0.0, 0.0, 10.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SPIN, 0.0f);
		builder.define(BEAMS, 0);
	}

	public boolean isAngry() {
		return this.getHealth() <= this.getMaxHealth() * ANGRY;
	}

	public boolean isEmerging() {
		return isDoing(Action.EMERGE);
	}

	/** Whether whoever hits him now is hit instead. */
	public boolean isGuarding() {
		return isDoing(Action.COUNTER) && actionTicks() >= GUARDS_FROM && actionTicks() <= GUARDS_TO;
	}

	/** Whether nothing reaches him: he is not there, or the storm is around him. */
	public boolean isAway() {
		return isEmerging() || isDoing(Action.VANISH) && actionTicks() >= GONE || isStorming();
	}

	public boolean isStorming() {
		return isDoing(Action.STORM_RISE) || isDoing(Action.STORM_IDLE) || isDoing(Action.STORM_BURST) || isDoing(Action.STORM_END);
	}

	/** The shapes that fight beside him now. */
	public List<VoidShade> shapes() {
		return List.copyOf(shapes);
	}

	/** Around which place he and his shapes go. */
	Vec3 stage() {
		return stage;
	}

	/** Where nothing happens to one when everything bursts. */
	public List<Vec3> safePlaces() {
		return List.copyOf(safe);
	}

	/** For tests: that next, and then nothing by himself. */
	public void rather(String what) {
		deed = Deed.valueOf(what);
		patience = 200;
		untilStorm = 1000;
		enraged = isAngry();
		last = this.getHealth() <= this.getMaxHealth() * LAST;
		pressed = 0;
		rest = 0;
		only = true;
	}

	/** For tests: again whatever he likes. */
	public void asHeLikes() {
		only = false;
		rest = 0;
		untilStorm = STORM_FIRST;
	}

	/** For tests: whether that is over. */
	public boolean isDone() {
		return !busy() && deed == null && then.isEmpty() && hidesFor <= 0 && shapes.isEmpty();
	}

	// ---------------------------------------------------------------- what comes next

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel) {
			shapes.removeIf(VoidShade::isRemoved);
			if (this.tickCount % 12 == 0 && pressed > 0) {
				pressed--;
			}
		} else {
			spinBefore = spin;
			spin = this.entityData.get(SPIN);
			if (this.entityData.get(BEAMS) == 0) {
				spinBefore = spin;
			}
		}
	}

	private boolean isPrey(LivingEntity e) {
		return isFoe(e) && e.level() == this.level() && hollow.bounds().contains(e.position());
	}

	private List<LivingEntity> foes(ServerLevel level) {
		return level.getEntitiesOfClass(LivingEntity.class, hollow.bounds(), this::isPrey);
	}

	private LivingEntity choose(ServerLevel level) {
		List<LivingEntity> foes = foes(level);
		List<LivingEntity> players = foes.stream().filter(Player.class::isInstance).toList();
		List<LivingEntity> of = players.isEmpty() || this.random.nextInt(5) == 0 ? foes : players;
		return of.isEmpty() ? null : of.get(this.random.nextInt(of.size()));
	}

	private Deed draw() {
		if (deck.isEmpty()) {
			List<Deed> all = new ArrayList<>(List.of(Deed.SLASH, Deed.DELAY, Deed.COMBO, Deed.DASH, Deed.BACKSTAB, Deed.CAST));
			if (everything || isAngry()) {
				all.addAll(List.of(Deed.SPLIT, Deed.COUNTER));
			}
			everything = true;
			Collections.shuffle(all, new java.util.Random(this.random.nextLong()));
			deck.addAll(all);
		}
		return deck.poll();
	}

	@Override
	protected void next(ServerLevel level) {
		if (prey != null && !isPrey(prey)) {
			prey = null;
		}
		if (prey == null) {
			prey = choose(level);
		}
		if (hidesFor > 0) {
			hidesFor--;
			circle(stage, RING, CIRCLES);
			if (prey != null) {
				face(prey.position());
			}
			return;
		}
		if (!then.isEmpty()) {
			then.poll().run();
			return;
		}
		hidesFor = -1;
		if (prey == null) {
			run(hollow.point(0.0, 0.0, 0.0).subtract(this.position()), 0.0);
			return;
		}
		boolean angry = isAngry();
		if (angry && !enraged || !last && this.getHealth() <= this.getMaxHealth() * LAST) {
			last = this.getHealth() <= this.getMaxHealth() * LAST;
			enraged = true;
			untilStorm = 0;
			rest = 0;
			deed = Deed.STORM;
		} else if (pressed >= 4) { // enough of that
			deed = Deed.BACKSTAB;
			pressed = 0;
			rest = 0;
		}
		if (rest > 0) {
			rest--;
			circle(prey.position(), RING - 0.5, angry ? 0.42 : 0.34);
			return;
		}
		if (deed == null) {
			if (untilStorm-- <= 0) {
				deed = Deed.STORM;
			} else {
				deed = draw();
			}
			patience = 30;
			LivingEntity other = choose(level);
			prey = other == null ? prey : other;
		}
		if (begin(level, deed)) {
			deed = null;
			rest = only ? 100_000 : (angry ? 5 : 13) + this.random.nextInt(angry ? 8 : 10);
			around = this.random.nextBoolean() ? 1 : -1;
		}
	}

	/** Gets as near as it takes and does it; false while he is still on his way. */
	private boolean begin(ServerLevel level, Deed what) {
		double away = prey.position().subtract(this.position()).horizontalDistance();
		if (what == Deed.SLASH || what == Deed.DELAY || what == Deed.COMBO) {
			if (away > 3.2) {
				run(prey.position().subtract(this.position()), isAngry() ? 0.62 : 0.52);
				face(prey.position());
				if (--patience <= 0) {
					dashes(1);
					return true;
				}
				return false;
			}
			face(prey.position());
			rush(Vec3.ZERO, 0.0);
			switch (what) {
				case SLASH -> startAction(Action.SLASH, SLASH, SLASHES);
				case DELAY -> startAction(Action.DELAY_SLASH, DELAY, DELAYED);
				default -> startAction(Action.COMBO, COMBO, CUTS.getLast());
			}
			loud(SoundEvents.PLAYER_ATTACK_SWEEP, this.position(), 0.7f, 0.6f);
			return true;
		}
		face(prey.position());
		switch (what) {
			case DASH -> dashes(isAngry() ? 3 : this.random.nextInt(2) + 1);
			case BACKSTAB -> {
				vanish();
				if (isAngry() && this.random.nextBoolean()) {
					then.add(this::vanish);
				}
			}
			case CAST -> {
				startAction(Action.CAST, CAST, CASTS.getFirst());
				loud(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, this.position(), 1.2f, 1.2f);
			}
			case SPLIT -> split();
			case COUNTER -> {
				if (away > 6.0 && --patience > 0) {
					run(prey.position().subtract(this.position()), 0.5);
					return false;
				}
				startAction(Action.COUNTER, COUNTER, 0);
				loud(SoundEvents.ILLUSIONER_PREPARE_MIRROR, this.position(), 1.2f, 0.7f);
				then.add(() -> tired(FOOLED));
			}
			default -> storm();
		}
		return true;
	}

	private void dashes(int times) {
		dash();
		for (int i = 1; i < times; i++) {
			then.add(() -> {
				if (prey != null) {
					face(prey.position());
				}
				dash();
			});
		}
	}

	private void tired(int ticks) {
		startAction(Action.TIRED, ticks, 0);
		loud(SoundEvents.WARDEN_HEARTBEAT, this.position(), 1.5f, 0.7f);
	}

	// ---------------------------------------------------------------- what happens meanwhile

	@Override
	protected int committed(Action what) {
		return switch (what) {
			case SLASH -> 2;
			case EMERGE, VANISH, COUNTER_HIT, STORM_RISE, STORM_IDLE, STORM_BURST, STORM_END, TIRED -> Integer.MAX_VALUE / 2;
			default -> super.committed(what);
		};
	}

	@Override
	protected void setsOut(ServerLevel level, Vec3 from, Vec3 to) {
		VoidShade.behind(level, this, hollow, from, this.getYRot());
		if (from.distanceTo(to) > 5.0) {
			VoidShade.behind(level, this, hollow, from.lerp(to, 0.55), this.getYRot());
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		switch (what) {
			case EMERGE -> emerge(level, ticks);
			case DELAY_SLASH -> {
				if (ticks >= DELAYED - 3 && ticks <= DELAYED) {
					lunge(0.6);
				} else if (ticks == 10) { // the eye in his hand
					loud(SoundEvents.AMETHYST_BLOCK_CHIME, this.position(), 1.4f, 0.6f);
				}
			}
			case COMBO -> {
				for (int cut : CUTS) {
					if (ticks >= cut - 3 && ticks <= cut) {
						lunge(0.38);
					}
				}
				if (CUTS.indexOf(ticks) == 0 || CUTS.indexOf(ticks) == 1) {
					cut(level, REACH, 75.0, 0.6f, 0.15);
				}
			}
			case VANISH -> vanishing(level, ticks);
			case BACKSTAB -> {
				if (ticks >= STABS - 4 && ticks <= STABS) {
					lunge(0.32);
				}
			}
			case CAST -> {
				if (CASTS.contains(ticks)) {
					cast(level);
				}
			}
			case SPLIT -> {
				if (ticks == SPLIT - 1) {
					hide(level);
				}
			}
			case COUNTER -> {
				if (ticks >= GUARDS_FROM && ticks <= GUARDS_TO && ticks % 3 == 0) {
					level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 1.4, this.getZ(), 4, 0.5, 0.8, 0.5, 0.0);
				}
			}
			case STORM_RISE -> rise(level, ticks);
			case STORM_IDLE -> beams(level, ticks);
			case STORM_BURST -> gathers(level, ticks);
			case STORM_END -> {
				if (ticks == 16) {
					loud(SoundEvents.MACE_SMASH_GROUND, this.position(), 1.5f, 0.6f);
				}
			}
			default -> {}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		switch (what) {
			case EMERGE -> {
				for (LivingEntity e : foesNear(level, this.position(), EMERGE_REACH)) {
					hit(level, e, 1.0f, this.position(), 0.9, 0.4);
				}
				loud(SoundEvents.PLAYER_ATTACK_SWEEP, this.position(), 3.0f, 0.5f);
				loud(SoundEvents.WARDEN_ROAR, this.position(), 3.0f, 1.3f);
			}
			case SLASH -> cut(level, REACH, 65.0, 0.75f, 0.35);
			case DELAY_SLASH -> cut(level, REACH + 0.4, 65.0, 1.2f, 0.7);
			case COMBO -> cut(level, SPIN_REACH, 180.0, 1.0f, 0.8);
			case BACKSTAB -> cut(level, 3.7, 35.0, 1.1f, 0.5);
			case COUNTER_HIT -> cut(level, 4.0, 75.0, 1.0f, 0.9);
			case SPLIT -> steps(level);
			case STORM_BURST -> burst(level);
			default -> {}
		}
	}

	private void cut(ServerLevel level, double reach, double arc, float strength, double push) {
		for (LivingEntity e : foesInFront(level, reach, arc)) {
			hit(level, e, strength, this.position(), push, 0.15);
		}
		loud(SoundEvents.PLAYER_ATTACK_SWEEP, this.position(), 1.4f, strength > 0.9f ? 0.7f : 1.1f);
		Vec3 at = before(1.8, 0.0);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.2, at.z, 14, 0.9, 0.4, 0.9, 0.08);
	}

	private void emerge(ServerLevel level, int ticks) {
		Vec3 at = this.position();
		if (ticks < LANDS) {
			VoidKing.spray(level, ParticleTypes.PORTAL, at.x, at.y + 3.0, at.z, 20, 0.5, 0.5, 0.5, 1.5);
		} else if (ticks == LANDS) {
			loud(SoundEvents.MACE_SMASH_GROUND_HEAVY, at, 3.0f, 0.7f);
			shake(at, 60.0, 2.0f, 16);
			VoidKing.spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.3, at.z, 80, 1.5, 0.3, 1.5, 0.3);
			VoidMark.circle(level, this, at, EMERGE_REACH, EMERGE_CUTS - LANDS);
		}
	}

	// ---------------------------------------------------------------- behind somebody

	private void vanish() {
		startAction(Action.VANISH, VANISH, 0);
		then.addFirst(() -> {
			if (prey != null) {
				face(prey.position());
			}
			startAction(Action.BACKSTAB, BACKSTAB, STABS);
			loud(SoundEvents.ENDERMAN_TELEPORT, this.position(), 1.0f, 0.6f);
		});
		loud(SoundEvents.ILLUSIONER_MIRROR_MOVE, this.position(), 1.0f, 0.8f);
	}

	/** Only when he does that alone: among his shapes he comes out where it was arranged. */
	private void vanishing(ServerLevel level, int ticks) {
		if (ticks == GONE) {
			puff(level, this.position());
		}
		if (ticks == CHOSEN && comesOut != null) {
			this.setPos(comesOut);
			comesOut = null;
			return;
		}
		if (ticks != CHOSEN || prey == null) {
			return;
		}
		Vec3 back = Vec3.directionFromRotation(0.0f, prey.getYRot()).scale(-BEHIND);
		Vec3 at = hollow.within(prey.position().add(back), ROOM);
		if (at.subtract(prey.position()).horizontalDistance() < 1.5) { // with their back to the wall: then from in front
			at = hollow.within(prey.position().subtract(back), ROOM);
		}
		this.setPos(at);
		face(prey.position());
		VoidMark.circle(level, this, at, 1.2, VANISH - CHOSEN + 2);
		loud(SoundEvents.AMETHYST_BLOCK_CHIME, at, 1.5f, 0.5f);
	}

	// ---------------------------------------------------------------- lights that come late

	private void cast(ServerLevel level) {
		List<LivingEntity> foes = foes(level);
		for (LivingEntity e : foes.subList(0, Math.min(5, foes.size()))) {
			VoidMark.blast(level, this, hollow.within(e.position(), ROOM), CAST_RADIUS, CAST_RIPE, 0.8f);
		}
		loud(SoundEvents.EVOKER_CAST_SPELL, this.position(), 1.0f, 1.4f);
	}

	// ---------------------------------------------------------------- among his shapes

	private void split() {
		startAction(Action.SPLIT, SPLIT, SPLITS);
		loud(SoundEvents.ILLUSIONER_CAST_SPELL, this.position(), 1.5f, 0.7f);
	}

	/** They leap out of him to the sides. */
	private void steps(ServerLevel level) {
		int many = isAngry() ? 3 : 2;
		for (int i = 0; i < many; i++) {
			VoidShade shape = VoidShade.beside(level, this, hollow, this.position(), this.getYRot());
			shape.leaps(Vec3.directionFromRotation(0.0f, this.getYRot() + (many == 2 ? i * 180.0f - 90.0f : i * 90.0f - 90.0f)));
			shapes.add(shape);
		}
		puff(level, this.position());
	}

	/** All of them are gone for a moment, and then stand around somebody: nobody has seen which is which. */
	private void hide(ServerLevel level) {
		if (prey == null || shapes.isEmpty()) {
			return;
		}
		stage = hollow.within(prey.position(), ROOM - RING);
		int all = shapes.size() + 1;
		double begins = this.random.nextDouble() * 360.0;
		int way = this.random.nextBoolean() ? 1 : -1;
		List<Integer> places = new ArrayList<>();
		List<Integer> turns = new ArrayList<>();
		for (int i = 0; i < all; i++) {
			places.add(i);
			turns.add(i);
		}
		Collections.shuffle(places, new java.util.Random(this.random.nextLong()));
		Collections.shuffle(turns, new java.util.Random(this.random.nextLong()));
		then.addFirst(() -> {
			for (int i = 0; i < shapes.size(); i++) {
				shapes.get(i).appears(way, SHOWN + turns.get(i) * DASH_EVERY);
			}
			if (prey != null) {
				face(prey.position());
			}
			this.around = way;
			hidesFor = SHOWN + turns.get(all - 1) * DASH_EVERY;
			startAction(Action.APPEAR, APPEAR, 0);
			then.addFirst(this::dash);
			loud(SoundEvents.ILLUSIONER_MIRROR_MOVE, stage, 1.5f, 0.6f);
		});
		Vec3 mine = place(begins, places.get(all - 1), all);
		then.addFirst(() -> {
			for (int i = 0; i < shapes.size(); i++) {
				shapes.get(i).vanishes(VANISH, CHOSEN, place(begins, places.get(i), all));
			}
			comesOut = mine;
			startAction(Action.VANISH, VANISH, 0);
		});
	}

	private Vec3 place(double begins, int which, int of) {
		return stage.add(Vec3.directionFromRotation(0.0f, (float) (begins + 360.0 * which / of)).scale(RING));
	}

	/** Whether he goes around among shapes that look like him. */
	public boolean isHiding() {
		return hidesFor > 0 && !shapes.isEmpty();
	}

	/** Somebody knows which of them he is. */
	private void found(ServerLevel level) {
		List.copyOf(shapes).forEach(shape -> shape.pop(level));
		shapes.clear();
		then.clear();
		hidesFor = -1;
		tired(FOUND);
		loud(SoundEvents.WARDEN_HURT, this.position(), 2.0f, 1.4f);
	}

	// ---------------------------------------------------------------- the storm

	private void storm() {
		untilStorm = STORM_AGAIN;
		pressed = 0;
		comesOut = hollow.point(0.0, 0.0, 0.0);
		startAction(Action.VANISH, VANISH, 0);
		then.clear();
		then.add(() -> startAction(Action.APPEAR, APPEAR, 0));
		then.add(() -> startAction(Action.STORM_RISE, STORM_RISE, WINDS));
		then.add(() -> startAction(Action.STORM_IDLE, STORM, 0));
		then.add(() -> startAction(Action.STORM_BURST, STORM_BURST, BURSTS));
		then.add(() -> startAction(Action.STORM_END, STORM_END, 0));
		then.add(() -> tired(STORM_TIRED));
	}

	private void rise(ServerLevel level, int ticks) {
		if (ticks == 1) {
			loud(SoundEvents.WARDEN_SONIC_CHARGE, this.position(), 4.0f, 0.6f);
			for (ServerPlayer player : level.getPlayers(p -> hollow.bounds().contains(p.position()))) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed.storm").withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		} else if (ticks == WINDS) {
			wind(level, 9.0, 0.9);
			loud(SoundEvents.WIND_CHARGE_BURST.value(), this.position(), 3.0f, 0.5f);
			shake(this.position(), 60.0, 1.2f, 14);
		}
	}

	/** Blows away whoever is that near. */
	private void wind(ServerLevel level, double radius, double speed) {
		for (LivingEntity e : foesNear(level, this.position(), radius)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			way = way.lengthSqr() < 0.01 ? new Vec3(0.0, 0.0, -1.0) : way.normalize();
			e.push(way.x * speed, 0.05, way.z * speed);
			e.hurtMarked = true;
		}
	}

	public int beams() {
		return this.entityData.get(BEAMS) >> 2;
	}

	/** Whether they burn; before that they only show where they will. */
	public boolean beamsBurn() {
		return (this.entityData.get(BEAMS) & 3) == 2;
	}

	/** Degrees to the right of north. */
	public float spin(float partialTick) {
		return this.level().isClientSide() ? Mth.lerp(partialTick, spinBefore, spin) : this.entityData.get(SPIN);
	}

	private void beams(ServerLevel level, int ticks) {
		if (ticks % 2 == 0) {
			wind(level, CALM, 0.22);
		}
		boolean angry = isAngry();
		int many = angry ? 3 : 2;
		boolean stands = ticks >= STANDS && ticks < BACK;
		if (ticks == 1) {
			this.entityData.set(SPIN, this.random.nextFloat() * 360.0f);
			around = this.random.nextBoolean() ? 1 : -1;
		}
		if (ticks < OUT) {
			boolean burns = ticks >= LIT && !stands;
			this.entityData.set(BEAMS, many * 4 + (burns ? 2 : 1));
			// slowly at first, and then not too fast to run ahead of them near the middle
			float most = angry ? 1.75f : 2.1f;
			float speed = burns ? Math.min(most, 0.7f + (ticks - (ticks < STANDS ? LIT : BACK)) * 0.05f) : ticks < LIT ? 0.4f : 0.0f;
			int way = ticks < STANDS ? around : -around;
			float now = this.entityData.get(SPIN) + way * speed;
			this.entityData.set(SPIN, now);
			if (burns) {
				burn(level, now, many);
			}
			if (ticks == LIT || ticks == BACK) {
				loud(SoundEvents.WARDEN_SONIC_BOOM, this.position(), 2.5f, 1.4f);
			} else if (ticks == STANDS) { // they will turn back
				loud(SoundEvents.BEACON_DEACTIVATE, this.position(), 3.0f, 1.3f);
			} else if (burns && ticks % 8 == 0) {
				loud(SoundEvents.BEACON_AMBIENT, this.position(), 3.0f, 1.8f);
			}
		} else if (ticks == OUT) {
			this.entityData.set(BEAMS, 0);
		}
		if ((angry ? RINGS_ANGRY : RINGS).contains(ticks)) {
			VoidMark.wave(level, this, this.position(), 1.5, Hollow.NARROW, RING_TAKES, 0.6f);
			loud(SoundEvents.WIND_CHARGE_BURST.value(), this.position(), 3.0f, 0.7f);
		}
	}

	private void burn(ServerLevel level, float degrees, int many) {
		for (LivingEntity e : foesNear(level, this.position(), Hollow.NARROW)) {
			Vec3 to = e.position().subtract(this.position());
			if (to.y > BEAM_HIGH) {
				continue;
			}
			for (int i = 0; i < many; i++) {
				double angle = Math.toRadians(degrees + 360.0 * i / many);
				Vec3 way = new Vec3(Math.sin(angle), 0.0, -Math.cos(angle));
				if (to.dot(way) > 0.0 && Math.abs(to.x * way.z - to.z * way.x) < BEAM_WIDE + e.getBbWidth() / 2.0) {
					hit(level, e, 0.8f, this.position(), 0.2, 0.1);
					break;
				}
			}
		}
	}

	private void gathers(ServerLevel level, int ticks) {
		if (ticks == 1) {
			VoidMark.circle(level, this, this.position(), Hollow.NARROW, BURSTS - 1);
			safe.clear();
			List<LivingEntity> foes = foes(level);
			for (LivingEntity e : foes.subList(0, Math.min(4, foes.size()))) {
				Vec3 real = near(e.position(), e.position(), 0.0);
				Vec3 lie = near(e.position(), real, 8.0);
				safe.add(real);
				VoidMark.safe(level, this, real, SAFE, BURSTS - 1, true);
				VoidMark.safe(level, this, lie, SAFE, BURSTS - 1, false);
			}
			loud(SoundEvents.WARDEN_SONIC_CHARGE, this.position(), 4.0f, 0.8f);
		}
		if (ticks < BURSTS && ticks % 3 == 0) {
			VoidKing.spray(level, ParticleTypes.PORTAL, this.getX(), this.getY() + 2.4, this.getZ(), 40, 0.6, 0.6, 0.6, 3.0);
			shake(this.position(), 60.0, 0.2f + ticks * 0.015f, 6);
		}
	}

	/** Somewhere they can get to in time, not at the wall, and that far from another place. */
	private Vec3 near(Vec3 who, Vec3 other, double apart) {
		Vec3 middle = this.position();
		Vec3 best = hollow.within(who, ROOM - SAFE);
		double most = -1.0;
		for (int i = 0; i < 40; i++) {
			Vec3 at = hollow.within(who, ROOM).add(Vec3.directionFromRotation(0.0f, this.random.nextFloat() * 360.0f).scale(6.0 + this.random.nextDouble() * 2.5));
			double out = at.subtract(middle).horizontalDistance();
			if (out < CALM + SAFE || out > ROOM - 1.0) {
				continue;
			}
			double off = at.subtract(other).horizontalDistance();
			if (off >= apart) {
				return at;
			}
			if (off > most) {
				most = off;
				best = at;
			}
		}
		return best;
	}

	private void burst(ServerLevel level) {
		Vec3 at = this.position();
		for (LivingEntity e : foesNear(level, at, Hollow.NARROW + 1.0)) {
			if (safe.stream().noneMatch(s -> s.subtract(e.position()).horizontalDistance() < SAFE)) {
				hit(level, e, 1.6f, at, 0.7, 0.6);
			}
		}
		loud(SoundEvents.GENERIC_EXPLODE.value(), at, 6.0f, 0.6f);
		loud(SoundEvents.WARDEN_SONIC_BOOM, at, 5.0f, 0.6f);
		shake(at, 60.0, 3.5f, 24);
		VoidKing.spray(level, ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 2.0, at.z, 2, 0.5, 0.5, 0.5, 0.0);
		for (int i = 0; i < 26; i++) {
			Vec3 there = at.add(Vec3.directionFromRotation(0.0f, this.random.nextFloat() * 360.0f).scale(4.0 + 15.0 * Math.sqrt(this.random.nextDouble())));
			if (safe.stream().noneMatch(s -> s.subtract(there).horizontalDistance() < SAFE + 1.0)) {
				VoidKing.spray(level, ParticleTypes.EXPLOSION, there.x, there.y + 0.7, there.z, 1, 0.0, 0.0, 0.0, 0.0);
				VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, there.x, there.y + 0.4, there.z, 14, 1.0, 0.6, 1.0, 0.3);
			}
		}
	}

	// ---------------------------------------------------------------- what he takes

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, damage);
		}
		if (isAway()) {
			return false;
		}
		LivingEntity by = source.getEntity() instanceof LivingEntity e && isFoe(e) ? e : null;
		if (by != null && isGuarding()) {
			counter(level, by);
			return false;
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && by != null && this.isAlive()) {
			if (isHiding()) {
				found(level);
			} else if (!isDoing(Action.TIRED)) {
				pressed++;
			}
		}
		return hurt;
	}

	/** Whoever has hit him while he was waiting for that; if they are far away he is suddenly there. */
	private void counter(ServerLevel level, LivingEntity by) {
		prey = by;
		then.clear();
		if (by.distanceTo(this) > 3.6) {
			Vec3 way = this.position().subtract(by.position()).multiply(1.0, 0.0, 1.0).normalize().scale(2.4);
			puff(level, this.position());
			this.setPos(hollow.within(by.position().add(way), ROOM));
		}
		face(by.position());
		startAction(Action.COUNTER_HIT, COUNTER_HIT, COUNTERS);
		loud(SoundEvents.TRIDENT_HIT_GROUND, this.position(), 2.0f, 0.7f);
		loud(SoundEvents.SHIELD_BLOCK.value(), this.position(), 1.5f, 0.6f);
	}

	@Override
	public boolean isPickable() {
		return !(isDoing(Action.VANISH) && actionTicks() >= GONE) && super.isPickable();
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		this.entityData.set(BEAMS, 0);
		if (this.level() instanceof ServerLevel level) {
			List.copyOf(shapes).forEach(shape -> shape.pop(level));
			loud(SoundEvents.WARDEN_DEATH, this.position(), 4.0f, 0.8f);
		}
	}

	@Override
	protected void tickDeath() {
		this.deathTime++;
		if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
			return;
		}
		Vec3 at = this.position().add(0.0, 1.2, 0.0);
		if (this.deathTime < SHATTERS && this.deathTime % 5 == 0) {
			VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 6 + this.deathTime / 4, 0.3, 0.6, 0.3, 0.1 + this.deathTime * 0.002);
			VoidKing.spray(level, ParticleTypes.END_ROD, at.x, at.y, at.z, 1 + this.deathTime / 20, 0.3, 0.6, 0.3, 0.06);
		} else if (this.deathTime == SHATTERS) {
			loud(SoundEvents.GENERIC_EXPLODE.value(), at, 4.0f, 0.7f);
			loud(SoundEvents.GLASS_BREAK, at, 4.0f, 0.5f);
			shake(at, 60.0, 2.6f, 30);
			VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 400, 0.4, 0.8, 0.4, 1.0);
			VoidKing.spray(level, ParticleTypes.END_ROD, at.x, at.y, at.z, 120, 0.4, 0.8, 0.4, 0.35);
			VoidKing.spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), at.x, at.y, at.z, 80, 0.5, 0.8, 0.5, 0.3);
		}
		if (this.deathTime >= DEATH) {
			level.broadcastEntityEvent(this, EntityEvent.POOF);
			this.remove(RemovalReason.KILLED);
		}
	}
}
