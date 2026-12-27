package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.dungeon.VoidCannon;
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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * All of the Void King, on his feet at the end of the cavern. Nothing gets through his shell. But each of his attacks, which reach across most of
 * the floor, tires him: then he leans on his hands, and some of the seven eyes in his body open. A {@link VoidCannon} can shoot them. Each eye
 * that is shot leaves his hands without protection for a while; if all that were open are shot he falls on his knees, with his head on the floor.
 * When half of his health is gone he shrinks into himself.
 */
public class VoidTitan extends VoidKing {
	public static final int EYES = 7;
	/** What he keeps: his next form begins with it. */
	public static final float KEEPS = 0.5f;
	private static final float ANGRY = 0.75f;
	private static final double HEALTH = 900.0;

	private static final int RISE = 120;
	private static final List<Integer> HANDS = List.of(26, 41);
	private static final int ROARS = 92;
	private static final int CANNONS = 50;

	private static final int SWEEP = 96;
	private static final int SWEEP_FROM = 42;
	private static final int SWEEP_TO = 66;
	/** Below his elbow there is room, and beyond that not even the storm his arm makes is felt. */
	public static final double SWEEP_NEAR = 11.0;
	public static final double SWEEP_FAR = 42.0;
	private static final double SWEEP_BEGINS = 104.0;
	private static final double SWEEP_ENDS = -66.0;

	private static final int STOMP = 76;
	private static final int STOMPS = 40;
	/** Where his foot comes down, and how far from there it hits. */
	private static final Vec3 FOOT = new Vec3(5.75, 0.0, -6.0);
	private static final double SOLE = 9.0;
	private static final double RINGS_REACH = 72.0;

	private static final int QUAKE = 88;
	private static final int QUAKES = 46;
	private static final int CRACKS_SHOWN = 16;
	private static final Vec3 FISTS = new Vec3(0.0, 0.0, -21.0);
	private static final double FISTS_REACH = 8.0;
	/** Degrees from one crack to the next. */
	private static final int CRACK_EVERY = 24;

	private static final int RAIN = 84;
	private static final List<Integer> RAINS = List.of(32, 52, 72);
	private static final int RAIN_ROCKS = 24;

	/** So long the eyes stay open, and so long the shell stays soft for each that was shot. */
	public static final int OPEN = 170;
	private static final int SOFT = 120;
	private static final int FLINCH = 16;
	private static final int RECOVER = 32;
	private static final int KNEEL = 44;
	/** From here on his hands and his head are on the floor. */
	private static final int DOWN = 26;
	private static final int KNEEL_IDLE = 230;
	private static final int KNEEL_RISE = 48;
	private static final int PUSHES = 32;
	private static final int SHRINK = 120;
	private static final int BURSTS = 96;
	/** The share of his health that a shot into an eye costs. */
	private static final float SHOT = 0.02f;
	/** How near to the middle of an eye a shot has to be. */
	private static final double EYE = 2.6;
	private static final double BODY = 5.0;

	/** Which eyes are open, and from {@link #EYES} on which have been shot. */
	private static final EntityDataAccessor<Integer> SEEN = SynchedEntityData.defineId(VoidTitan.class, EntityDataSerializers.INT);

	private enum Deed { SWEEP, STOMP, QUAKE, RAIN }

	private final Deque<Deed> deeds = new ArrayDeque<>();
	private final Deque<Action> then = new ArrayDeque<>();
	private final List<VoidCannon> cannons = new ArrayList<>();
	private final Set<UUID> hit = new HashSet<>();
	private final Set<UUID> told = new HashSet<>();
	private Deed last;
	private int rest = 24;
	private int attacks;
	private boolean right;
	/** At which angle the hand that sweeps was a tick ago. */
	private double swept;
	/** Degrees the first crack runs to his right. */
	private double crack;
	/** He has attacked, and leans on his hands as soon as that is over; or he does already. */
	private boolean worn;
	private boolean weary;
	/** The ticks at which the eyes shut and the shell is whole again. */
	private int shuts;
	private int hardens;
	/** Whether every eye that was open has been shot. */
	private boolean blinded;
	/** Client side: how far each eye is open, from 0 to 1, now and a tick ago. */
	private final float[] lids = new float[EYES];
	private final float[] lidsBefore = new float[EYES];

	public VoidTitan(EntityType<? extends VoidTitan> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 16.0).add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ARMOR, 4.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 64.0);
	}

	/** He gets up from where he has come down, with so many times his usual health. */
	public static VoidTitan wake(ServerLevel level, Hollow hollow, double tougher) {
		VoidTitan titan = new VoidTitan(ModEnemies.VOID_TITAN, level);
		titan.begin(level, hollow, hollow.point(0.0, 0.0, Hollow.TITAN), HEALTH * tougher, Action.RISE, RISE, ModEnemies.VOID_PALM);
		return titan;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SEEN, 0);
	}

	@Override
	protected boolean reaches(Vec3 at) {
		return !hollow.inChamber(at);
	}

	@Override
	protected String resting() {
		return "idle";
	}

	@Override
	protected float least() {
		return KEEPS;
	}

	public boolean isRising() {
		return isDoing(Action.RISE);
	}

	public boolean isAngry() {
		return this.getHealth() <= this.getMaxHealth() * ANGRY;
	}

	/** Cannons and swords reach him, whether or not they do him any harm. */
	@Override
	public boolean canBeHurt() {
		return this.isAlive() && !spent && !isRising() && !isDoing(Action.SHRINK);
	}

	public boolean isKneeling() {
		return isDoing(Action.KNEEL) && actionTicks() >= DOWN || isDoing(Action.KNEEL_IDLE);
	}

	@Override
	public boolean isOpen(VoidPart.Which which) {
		return isKneeling() || which != VoidPart.Which.FACE && weary && (isDoing(Action.TIRED) || isDoing(Action.FLINCH)) && this.tickCount < hardens;
	}

	// ---------------------------------------------------------------- his eyes

	public boolean isEyeOpen(int eye) {
		return (this.entityData.get(SEEN) >> eye & 1) != 0;
	}

	public boolean isEyeShot(int eye) {
		return (this.entityData.get(SEEN) >> eye + EYES & 1) != 0;
	}

	private void eye(int eye, boolean open, boolean shot) {
		int seen = this.entityData.get(SEEN) & ~(1 << eye | 1 << eye + EYES);
		this.entityData.set(SEEN, seen | (open ? 1 << eye : 0) | (shot ? 1 << eye + EYES : 0));
	}

	/** Those that are open, from 0 to 6. */
	public List<Integer> openEyes() {
		List<Integer> open = new ArrayList<>();
		for (int i = 0; i < EYES; i++) {
			if (isEyeOpen(i)) {
				open.add(i);
			}
		}
		return open;
	}

	/** Where that eye is; only while he leans on his hands. */
	public Vec3 eye(int eye) {
		return where("eye_" + (eye + 1));
	}

	/** Lets some open that have not been shot yet; if too few are left they have all healed. */
	private void openEyes(int count) {
		List<Integer> whole = new ArrayList<>();
		for (int i = 0; i < EYES; i++) {
			if (!isEyeShot(i)) {
				whole.add(i);
			}
		}
		if (whole.size() < count) {
			whole.clear();
			for (int i = 0; i < EYES; i++) {
				eye(i, false, false);
				whole.add(i);
			}
		}
		Collections.shuffle(whole, new Random(this.random.nextLong()));
		whole.subList(0, count).forEach(i -> eye(i, true, false));
		loud(SoundEvents.WARDEN_TENDRIL_CLICKS, where("torso"), 5.0f, 0.5f);
	}

	private void shutEyes() {
		openEyes().forEach(i -> eye(i, false, false));
	}

	/** Whether a shot that flies from there to there is stopped by him; it may have met an open eye. */
	public boolean shot(ServerLevel level, Vec3 from, Vec3 to, LivingEntity gunner) {
		if (!canBeHurt()) {
			return false;
		}
		int best = -1;
		double off = EYE;
		if (weary && busy() && (isDoing(Action.TIRED) || isDoing(Action.FLINCH))) {
			for (int i : openEyes()) {
				double distance = off(eye(i), from, to);
				if (distance < off) {
					off = distance;
					best = i;
				}
			}
		}
		if (best >= 0) {
			shootEye(level, best, gunner);
			return true;
		}
		if (off(where("hips"), from, to) < BODY || off(where("torso"), from, to) < BODY || off(where("face"), from, to) < BODY) {
			loud(SoundEvents.HEAVY_CORE_HIT, to, 4.0f, 0.5f);
			if (openEyes().isEmpty() && gunner instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed.closed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
			return true;
		}
		return false;
	}

	private void shootEye(ServerLevel level, int eye, LivingEntity gunner) {
		Vec3 at = eye(eye);
		eye(eye, false, true);
		blinded = openEyes().isEmpty();
		hardens = Math.max(hardens, this.tickCount) + SOFT;
		spray(level, ParticleTypes.EXPLOSION, at.x, at.y, at.z, 6, 1.0, 1.0, 1.0, 0.0);
		spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState()), at.x, at.y, at.z, 140, 1.2, 1.2, 1.2, 0.3);
		spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 160, 1.0, 1.0, 1.0, 0.6);
		loud(SoundEvents.WARDEN_HURT, at, 6.0f, 0.5f);
		loud(SoundEvents.GLASS_BREAK, at, 6.0f, 0.5f);
		shake(this.position(), 100.0, 1.2f, 14);
		for (LivingEntity e : foes(level)) {
			if (e instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed." + (blinded ? "blinded" : "soft")).withStyle(blinded ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		this.invulnerableTime = 0;
		take(level, this.damageSources().mobAttack(gunner == null ? this : gunner), this.getMaxHealth() * SHOT);
		this.invulnerableTime = 0;
		startAction(Action.FLINCH, FLINCH, 0);
	}

	// ---------------------------------------------------------------- what he does

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			boolean stares = this.shownAction() == Action.SHRINK && this.shownActionTicks(0.0f) > 15.0f;
			for (int i = 0; i < EYES; i++) {
				lidsBefore[i] = lids[i];
				lids[i] = Mth.approach(lids[i], stares && !isEyeShot(i) || isEyeOpen(i) ? 1.0f : 0.0f, 0.2f);
			}
		}
	}

	/** Client side: how far that eye is open, from 0 to 1. */
	public float lid(int eye, float partialTick) {
		return Mth.lerp(partialTick, lidsBefore[eye], lids[eye]);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || hollow == null) {
			return;
		}
		if (weary && this.tickCount >= shuts && !openEyes().isEmpty()) {
			shutEyes();
		}
		if (this.tickCount % 3 == 0 && isDoing(Action.TIRED)) { // so that one finds them from the cannons
			for (int i : openEyes()) {
				Vec3 at = eye(i);
				spray(level, ParticleTypes.END_ROD, at.x, at.y, at.z - 1.2, 2, 0.7, 0.7, 0.2, 0.06);
				spray(level, ParticleTypes.WITCH, at.x, at.y, at.z - 1.2, 3, 0.8, 0.8, 0.2, 0.0);
			}
		}
		if (spent && isDoing(Action.KNEEL_IDLE)) { // he waits for nothing any more
			then.clear();
			startAction(Action.KNEEL_RISE, KNEEL_RISE, PUSHES);
		} else if (spent && isDoing(Action.TIRED)) {
			weary = false;
			shutEyes();
			startAction(Action.RECOVER, RECOVER, 0);
		}
	}

	@Override
	protected void next(ServerLevel level) {
		if (!then.isEmpty()) {
			Action what = then.poll();
			startAction(what, what == Action.KNEEL_IDLE ? KNEEL_IDLE : KNEEL_RISE, what == Action.KNEEL_RISE ? PUSHES : 0);
			return;
		}
		if (worn) {
			worn = false;
			weary = true;
			blinded = false;
			shuts = this.tickCount + OPEN;
			hardens = 0;
			openEyes(attacks > 2 ? 3 : 2);
			if (attacks == 1) {
				tell(level, "eyes");
			}
		}
		if (weary) {
			if (blinded && !spent) {
				weary = false;
				then.add(Action.KNEEL_IDLE);
				then.add(Action.KNEEL_RISE);
				startAction(Action.KNEEL, KNEEL, DOWN);
				return;
			}
			int left = Math.max(shuts, hardens) - this.tickCount;
			if (!spent && !(blinded || left <= 0)) {
				startAction(Action.TIRED, left, 0);
				return;
			}
			weary = false;
			shutEyes();
			startAction(Action.RECOVER, RECOVER, 0);
			return;
		}
		aim = 0.0f;
		if (spent) {
			cannons.forEach(VoidCannon::sink);
			startAction(Action.SHRINK, SHRINK, BURSTS);
			return;
		}
		if (rest-- > 0) {
			return;
		}
		prey = choose(level);
		if (prey == null) {
			return;
		}
		if (deeds.isEmpty()) {
			List<Deed> all = new ArrayList<>(List.of(Deed.values()));
			do {
				Collections.shuffle(all, new Random(this.random.nextLong()));
			} while (all.getFirst() == last);
			deeds.addAll(all);
		}
		rest = isAngry() ? 6 : 20;
		begin(deeds.poll());
	}

	/** Does that next, whatever it was going to do; for tests. */
	public void rather(String deed) {
		deeds.addFirst(Deed.valueOf(deed));
		rest = 0;
	}

	private void begin(Deed deed) {
		last = deed;
		worn = true;
		attacks++;
		hit.clear();
		double aside = prey.getX() - this.getX();
		right = Math.abs(aside) < 3.0 ? this.random.nextBoolean() : aside > 0.0;
		switch (deed) {
			case SWEEP -> startAction(right ? Action.SWEEP_RIGHT : Action.SWEEP_LEFT, SWEEP, SWEEP_FROM);
			case STOMP -> startAction(Action.TREAD, STOMP, STOMPS);
			case QUAKE -> startAction(Action.QUAKE, QUAKE, QUAKES);
			case RAIN -> startAction(Action.RAIN, RAIN, RAINS.getFirst());
		}
	}

	private void tell(ServerLevel level, String what) {
		for (LivingEntity e : foes(level)) {
			if (e instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed." + what).withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (hollow == null) {
			return;
		}
		switch (what) {
			case RISE -> rise(level, ticks);
			case SWEEP_RIGHT, SWEEP_LEFT -> sweep(level, ticks);
			case TREAD -> stomp(level, ticks);
			case QUAKE -> quake(level, ticks);
			case RAIN -> rain(level, ticks);
			case TIRED -> {
				if (ticks % 30 == 5) {
					loud(SoundEvents.WARDEN_SNIFF, where("face"), 4.0f, 0.5f);
				}
			}
			case KNEEL -> {
				if (ticks == DOWN || ticks == DOWN + 6) {
					thud(level, floor(where(ticks == DOWN ? "hips" : "face")), 1.8f);
				}
			}
			case KNEEL_RISE -> push(level, ticks);
			case SHRINK -> shrink(level, ticks);
			default -> {}
		}
	}

	private Vec3 floor(Vec3 at) {
		return new Vec3(at.x, this.getY(), at.z);
	}

	private void rise(ServerLevel level, int ticks) {
		if (ticks < 60 && ticks % 5 == 1) { // whoever has come down next to him is blown away
			for (LivingEntity e : foesNear(level, this.position(), 17.0)) {
				Vec3 away = new Vec3(Mth.clamp((e.getX() - this.getX()) * 0.05, -0.6, 0.6), 0.0, -1.0);
				e.push(away.x, 0.3, away.z);
				e.hurtMarked = true;
			}
			spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), this.getX(), this.getY() + 4.0, this.getZ() - 4.0, 160, 8.0, 3.0, 6.0, 0.3);
			spray(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 1.0, this.getZ() - 4.0, 16, 9.0, 0.6, 7.0, 0.04);
		}
		if (ticks == 2) {
			loud(SoundEvents.WARDEN_EMERGE, this.position(), 6.0f, 0.5f);
		}
		if (HANDS.contains(ticks)) {
			thud(level, floor(where(ticks == HANDS.getFirst() ? "right_palm" : "left_palm")), 1.8f);
		}
		if (ticks == CANNONS) {
			for (Vec3 at : hollow.cannons()) {
				Vec3 way = this.position().subtract(at);
				cannons.add(VoidCannon.rise(level, at, (float) Math.toDegrees(Math.atan2(-way.x, way.z))));
			}
		}
		if (ticks == ROARS) {
			loud(SoundEvents.WARDEN_ROAR, where("eye"), 8.0f, 0.5f);
			shake(this.position(), 110.0, 2.6f, 40);
			for (LivingEntity e : foes(level)) {
				if (e instanceof ServerPlayer player) {
					ModDimensions.showTitle(player, Component.translatable("dungeon.delversrealm.sealed.title").withStyle(ChatFormatting.LIGHT_PURPLE), Component.translatable("dungeon.delversrealm.sealed.form2").withStyle(ChatFormatting.GRAY));
				}
			}
		}
	}

	/** One arm goes around, from one side of the cavern to the other: whoever is at his feet, far behind, or where it ends is safe. */
	private void sweep(ServerLevel level, int ticks) {
		int side = right ? 1 : -1;
		String palm = right ? "right_palm" : "left_palm";
		if (ticks == 6) {
			VoidMark.sector(level, this, SWEEP_NEAR, SWEEP_FAR, SWEEP_BEGINS * side, SWEEP_ENDS * side, SWEEP_FROM - ticks);
			loud(SoundEvents.WARDEN_ANGRY, where("eye"), 6.0f, 0.5f);
		}
		if (ticks == SWEEP_FROM && isAngry()) { // it does not help to run away as far as one can
			strew(level, 9, at -> at.z < this.getZ() - 34.0, 26);
		}
		if (ticks < SWEEP_FROM || ticks > SWEEP_TO) {
			return;
		}
		if (ticks == SWEEP_FROM) {
			loud(SoundEvents.ENDER_DRAGON_FLAP, where(palm), 8.0f, 0.5f);
			shake(this.position(), 100.0, 1.4f, 30);
		}
		double now = angle(where(palm));
		double before = ticks == SWEEP_FROM ? SWEEP_BEGINS : side * swept;
		swept = now;
		now *= side;
		for (LivingEntity e : foes(level)) {
			double far = e.position().subtract(this.position()).horizontalDistance();
			double at = side * angle(e.position());
			if (far > SWEEP_NEAR && far < SWEEP_FAR && at < before + 3.0 && at > Math.max(now - 7.0, SWEEP_ENDS) && e.getY() < this.getY() + 9.0 && hit.add(e.getUUID())) {
				Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
				Vec3 along = new Vec3(way.z, 0.0, -way.x).scale(side);
				hit(level, e, 1.3f, e.position().subtract(along.scale(2.0)).subtract(way), 1.9, 0.6);
			}
		}
		Vec3 out = where(palm).subtract(this.position()).multiply(1.0, 0.0, 1.0).normalize();
		for (double far = 18.0; far < SWEEP_FAR; far += 4.0) {
			Vec3 at = this.position().add(out.scale(far));
			spray(level, ParticleTypes.POOF, at.x, at.y + 0.6, at.z, 10, 1.8, 0.5, 1.8, 0.12);
			spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_TILES.defaultBlockState()), at.x, at.y + 0.4, at.z, 14, 1.8, 0.3, 1.8, 0.2);
		}
	}

	/** Rings that run from his foot to the walls: one has to jump over each. */
	private void stomp(ServerLevel level, int ticks) {
		Vec3 foot = this.position().add(FOOT);
		if (ticks == 14) {
			VoidMark.circle(level, this, foot, SOLE, STOMPS - ticks);
			loud(SoundEvents.WARDEN_ANGRY, where("eye"), 6.0f, 0.5f);
		} else if (ticks == STOMPS) {
			for (LivingEntity e : foesNear(level, foot, SOLE)) {
				hit(level, e, 1.5f, foot, 1.4, 0.7);
			}
			thud(level, foot, 3.0f);
		}
		int since = ticks - STOMPS;
		int every = isAngry() ? 11 : 15;
		if (since >= 0 && since % every == 0 && since / every < (isAngry() ? 4 : 3)) {
			VoidMark.wave(level, this, foot, SOLE - 1.0, RINGS_REACH, (int) (RINGS_REACH - SOLE), 0.55f);
			shake(this.position(), 100.0, 1.2f, 10);
		}
	}

	/** Both fists, and cracks that run from there to the walls. When he is angry others follow between them. */
	private void quake(ServerLevel level, int ticks) {
		Vec3 fists = this.position().add(FISTS);
		if (ticks == CRACKS_SHOWN) {
			Vec3 way = (prey == null ? this.position().add(0.0, 0.0, -40.0) : prey.position()).subtract(fists);
			crack = Math.toDegrees(Math.atan2(way.x, -way.z));
			VoidMark.circle(level, this, fists, FISTS_REACH, QUAKES - ticks);
			cracks(level, fists, crack, QUAKES - ticks);
			loud(SoundEvents.WARDEN_SONIC_CHARGE, where("eye"), 6.0f, 0.5f);
		} else if (ticks == QUAKES) {
			for (LivingEntity e : foesNear(level, fists, FISTS_REACH)) {
				hit(level, e, 1.5f, fists, 1.2, 0.8);
			}
			thud(level, fists, 3.2f);
			if (isAngry()) {
				cracks(level, fists, crack + CRACK_EVERY / 2.0, 26);
			}
		}
	}

	private void cracks(ServerLevel level, Vec3 from, double first, int ticks) {
		for (int i = 0; i < 360 / CRACK_EVERY; i++) {
			double degrees = Mth.wrapDegrees(first + i * CRACK_EVERY);
			if (Math.abs(degrees) < 135.0) { // behind them he stands himself
				VoidMark.crack(level, this, from, FISTS_REACH - 1.0, hollow.toWall(from, degrees), degrees, ticks, 1.0f);
			}
		}
	}

	/** The ceiling comes down, everywhere. */
	private void rain(ServerLevel level, int ticks) {
		if (ticks == 6) {
			loud(SoundEvents.WARDEN_AGITATED, where("eye"), 6.0f, 0.5f);
		}
		if (ticks == RAINS.getFirst()) {
			loud(SoundEvents.WARDEN_ROAR, where("eye"), 8.0f, 0.6f);
			shake(this.position(), 110.0, 2.2f, 60);
		}
		if (RAINS.contains(ticks)) {
			strew(level, RAIN_ROCKS + (isAngry() ? 8 : 0), at -> true, 30);
		}
	}

	/** Rocks from above, one for each foe that is where they may fall and others anywhere there. */
	private void strew(ServerLevel level, int count, java.util.function.Predicate<Vec3> where, int ticks) {
		List<Vec3> places = new ArrayList<>();
		for (LivingEntity e : foes(level)) {
			if (e instanceof Player && where.test(e.position())) {
				places.add(hollow.onGround(e.position()));
			}
		}
		for (int tries = 0; places.size() < count && tries < count * 8; tries++) {
			double angle = this.random.nextDouble() * Math.PI * 2.0;
			double far = Math.sqrt(this.random.nextDouble()) * (Hollow.RADIUS - 3.0);
			Vec3 at = hollow.point(Math.cos(angle) * far, 0.0, Math.sin(angle) * far);
			if (where.test(at) && at.subtract(this.position()).horizontalDistance() > 9.0 && places.stream().noneMatch(other -> other.distanceTo(at) < 6.0)) {
				places.add(at);
			}
		}
		for (int i = 0; i < places.size(); i++) {
			VoidBoulder.drop(level, this, places.get(i), 44.0, ticks + i % 5 * 3, false);
		}
	}

	/** He gets up again, and nobody stays next to him. */
	private void push(ServerLevel level, int ticks) {
		if (ticks == 8) {
			VoidMark.circle(level, this, this.position().add(0.0, 0.0, -10.0), 20.0, PUSHES - ticks);
		} else if (ticks == PUSHES) {
			Vec3 middle = this.position().add(0.0, 0.0, -10.0);
			for (LivingEntity e : foesNear(level, middle, 20.0)) {
				hit(level, e, 0.3f, this.position(), 1.8, 0.6);
			}
			loud(SoundEvents.WARDEN_ROAR, where("eye"), 6.0f, 0.6f);
			loud(SoundEvents.WIND_CHARGE_BURST.value(), middle, 5.0f, 0.5f);
			spray(level, ParticleTypes.POOF, middle.x, middle.y + 0.5, middle.z, 200, 9.0, 0.4, 9.0, 0.5);
			shake(this.position(), 100.0, 1.6f, 16);
		}
	}

	private void shrink(ServerLevel level, int ticks) {
		Vec3 core = this.position().add(0.0, 23.0, -3.5);
		if (ticks == 2) {
			loud(SoundEvents.WARDEN_ROAR, where("eye"), 8.0f, 0.5f);
		}
		if (ticks > 20 && ticks < BURSTS && ticks % 6 == 0) {
			loud(SoundEvents.DEEPSLATE_BREAK, core, 5.0f, 0.5f);
			shake(this.position(), 110.0, 0.6f + ticks * 0.012f, 10);
			spray(level, ParticleTypes.PORTAL, core.x, core.y, core.z, 200, 6.0, 8.0, 5.0, 2.0);
			spray(level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), core.x, core.y, core.z, 80, 6.0, 9.0, 4.0, 0.2);
		} else if (ticks == BURSTS) {
			loud(SoundEvents.GENERIC_EXPLODE.value(), core, 8.0f, 0.5f);
			loud(SoundEvents.WARDEN_DEATH, core, 8.0f, 0.5f);
			spray(level, ParticleTypes.EXPLOSION_EMITTER, core.x, core.y, core.z, 2, 1.0, 1.0, 1.0, 0.0);
			spray(level, ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 500, 1.0, 1.0, 1.0, 1.4);
			shake(this.position(), 110.0, 3.2f, 30);
		} else if (ticks >= SHRINK) {
			this.discard();
		}
	}

	// ---------------------------------------------------------------- what he takes

	@Override
	boolean throughPart(ServerLevel level, VoidPart part, DamageSource source, float damage) {
		if (!canBeHurt()) {
			return false;
		}
		if (isOpen(part.which())) {
			return take(level, source, damage);
		}
		if (source.getEntity() instanceof ServerPlayer player) {
			loud(SoundEvents.HEAVY_CORE_HIT, player.position(), 1.5f, 0.6f);
			if (told.add(player.getUUID()) || this.tickCount % 5 == 0) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.sealed.whole").withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		return false;
	}
}
