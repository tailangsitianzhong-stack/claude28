package com.delversrealm.enemy;

import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.HolyFires;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The master of the palace whose lights he ate. As long as his shroud of darkness is on him nothing hurts him. In the light of a
 * {@link HolyFires stand} it catches fire; when it has burnt away he kneels for a while with his mouth open, and that is when he can be
 * beaten. He is after whoever carries a flame, and when nobody does he comes to put out the stands that burn. From half his health on it is
 * darker, and shades crawl out of the floor. Away from the palace there is no light to burn him, and he can be hurt as he is.
 */
public class LightEater extends Boss {
	/** His health, as a share, at the end of his first and second phase. */
	private static final float[] ENDS = {0.5f, 0.25f, 0.0f};
	/** For each phase: how far a stand shines, how long a flame lasts, and how long he lets a stand burn. */
	private static final double[] SHINES = {5.0, 4.5, 4.0};
	private static final int[] LASTS = {400, 300, 260};
	private static final int[] PATIENCE = {70, 55, 40};

	private static final int ATTACK = 24;
	private static final int ATTACKS = 13;
	private static final double CLAWS = 3.8;
	private static final int DEVOUR = 48;
	private static final int DRAWS_FROM = 18;
	private static final int DRAWS_TO = 38;
	private static final int BITES = 40;
	private static final double DRAWS_FAR = 9.0;
	private static final double DRAWS_WIDE = 50.0;
	private static final double DRAW = 0.17;
	private static final double BITE = 2.6;
	/** So much of his health a flame that he swallows gives back. */
	private static final float NOURISHES = 0.05f;
	private static final int LUNGE = 28;
	private static final int LUNGES = 16;
	private static final int LUNGE_FROM = 12;
	private static final int LUNGE_LOCKED = 6;
	private static final double LUNGE_FAR = 6.0;
	private static final double LUNGE_REACH = 4.4;
	private static final double LUNGE_WIDE = 1.5;
	private static final int SNUFF = 24;
	/** When the flame begins to go out, so that it is gone when his palm closes on it. */
	private static final int SNUFFS = 10;
	private static final int CLOSES = 14;
	private static final double SNUFF_FROM = 3.1;
	private static final int VANISH = 20;
	private static final int APPEAR = 20;
	private static final int APPEARS = 14;
	/** How long nothing but a mark on the floor is to be seen of him. */
	private static final int AWAY = 22;
	private static final double APPEARS_WIDE = 2.4;

	private static final int GRASP = 68;
	/** His arms are in the floor from then on, and every so often hands come out of it elsewhere. */
	private static final int GRASPS = 16;
	private static final int GRASP_EVERY = 10;
	private static final int GRASP_TO = 48;
	private static final double GRASP_FAR = 24.0;
	/** The harder form leaves less time for everything. */
	private static final float HASTE = 0.8f;

	private static final int BURNED = 24;
	/** When the shroud is gone, and when it is back. */
	private static final int BARE = 6;
	private static final int RECOVER = 24;
	private static final int CLAD = 16;
	/** He kneels for so many ticks: whole rounds of his animation. */
	public static final int EXPOSED = 160;
	/** Ticks in the light after which the shroud burns away, and what the flare of a stand that is just lit counts for. */
	public static final int BURNS_AFTER = 36;
	public static final int FLARE = 16;

	private enum Stage { FREE, BURNT, VANISHING, AWAY, APPEARING }

	private static final EntityDataAccessor<Boolean> SHROUDED = SynchedEntityData.defineId(LightEater.class, EntityDataSerializers.BOOLEAN);
	/** How dark he makes the hall: 0 not at all, else his phase. */
	private static final EntityDataAccessor<Integer> DARK = SynchedEntityData.defineId(LightEater.class, EntityDataSerializers.INT);

	private Stage stage = Stage.FREE;
	private HolyFires fires;
	private boolean doomed;
	private float scorched;
	/** The stands that burnt a tick ago. */
	private Set<FirePlace> burning = Set.of();
	private FirePlace snuffed;
	private int lungeIn = 60;
	private int devourIn = 120;
	private int vanishIn = 100;
	private boolean lungesAgain;
	private double run;
	private final Set<UUID> grazed = new HashSet<>();
	private int blind;
	private int wait;
	private Vec3 goesTo;
	private int thrallsIn = -1;
	private int toldAt = -1000;
	private final List<UUID> thralls = new ArrayList<>();

	public LightEater(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
		this.xpReward = 250;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(1, new SnuffGoal());
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SHROUDED, true);
		builder.define(DARK, 0);
	}

	/** Whether the darkness is on him. */
	public boolean isShrouded() {
		return this.entityData.get(SHROUDED);
	}

	public int dark() {
		return this.entityData.get(DARK);
	}

	/** Whether he kneels without his shroud, or is just about to. */
	public boolean isBurnt() {
		return stage == Stage.BURNT;
	}

	/** How much of the shroud has burnt, from 0 to 1. */
	public float scorched() {
		return Math.min(scorched / BURNS_AFTER, 1.0f);
	}

	public HolyFires fires() {
		return fires;
	}

	/** Whether he is in the floor and nowhere to be hit. */
	private boolean isGone() {
		return stage == Stage.AWAY || stage == Stage.VANISHING && actionTicks() > 8 || stage == Stage.APPEARING && actionTicks() < 8;
	}

	private boolean isUntouchable() {
		return stage != null && (isGone() || fires != null && isShrouded());
	}

	// ---------------------------------------------------------------- what the fight tells him, and what it hears from him

	/** This is his hall, and these are the fires in it. */
	public void haunts(HolyFires hall) {
		fires = hall;
		fires.dim(SHINES[0], hurried(LASTS[0]));
	}

	@Override
	public float phaseEnds(int phase) {
		return ENDS[phase - 1];
	}

	@Override
	public String phaseText(int phase) {
		return "dungeon.delversrealm.palace.phase" + phase;
	}

	@Override
	public void onDungeonPhase(int newPhase) {
		super.onDungeonPhase(newPhase);
		if (newPhase < 2) {
			return;
		}
		if (fires != null) {
			fires.dim(SHINES[newPhase - 1], hurried(LASTS[newPhase - 1]));
			fires.douseAll();
			this.entityData.set(DARK, newPhase);
			sounds("wave.blow", 0.7f);
			if (this.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 2.0, this.getZ(), 90, 2.5, 1.5, 2.5, 0.12);
			}
		}
		if (stage == Stage.BURNT && !isDoing(Action.RECOVER)) {
			recover();
		}
		thrallsIn = 50;
	}

	@Override
	public boolean usesRoomHazards() {
		return false;
	}

	@Override
	public Component barText() {
		if (fires == null) {
			return null;
		}
		if (!isShrouded()) {
			return bar("bare").withStyle(ChatFormatting.GOLD);
		}
		return scorched > 0 ? bar("burning", (int) (scorched() * 100)).withStyle(ChatFormatting.YELLOW) : bar("shrouded");
	}

	private net.minecraft.network.chat.MutableComponent bar(String what, Object... with) {
		return Component.translatable("dungeon.delversrealm.palace.bar", this.getDisplayName(), phase(), ENDS.length, Component.translatable("dungeon.delversrealm.palace.bar." + what, with));
	}

	@Override
	public float barLeft() {
		return this.getHealth() / this.getMaxHealth();
	}

	@Override
	public BossEvent.BossBarColor barColour() {
		return !isShrouded() ? BossEvent.BossBarColor.WHITE : scorched > 0 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE;
	}

	private void tell(String what, ChatFormatting colour) {
		for (LivingEntity e : fires.within()) {
			if (e instanceof ServerPlayer player) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.palace." + what).withStyle(colour), true);
			}
		}
	}

	@Override
	protected String kin() {
		return "abyss_king";
	}

	// ---------------------------------------------------------------- how he fights

	@Override
	public boolean busy() {
		return super.busy() || stage != null && stage != Stage.FREE;
	}

	@Override
	protected boolean isImmobile() {
		return stage != null && stage != Stage.FREE || super.isImmobile();
	}

	@Override
	public void sweep() {
		startAction(Action.ATTACK, ATTACK, ATTACKS);
		sounds("slash.tell", 0.8f);
	}

	@Override
	protected boolean ripples() {
		return true;
	}

	/** He throws himself forward, in the last phase twice. */
	public void lunge() {
		lungesAgain = phase() >= 3 && !lungesAgain;
		lungeIn = 130;
		grazed.clear();
		startAction(Action.LUNGE, LUNGE, LUNGES);
		sounds("slash.tell", 0.7f);
	}

	/** The mouth in his belly draws everybody in front of him towards it. */
	public void devour() {
		devourIn = phase() >= 3 ? 170 : 230;
		startAction(Action.DEVOUR, DEVOUR, BITES);
		sounds("wave.tell", 0.7f);
	}

	private int hurried(int ticks) {
		return isInfused() ? Math.round(ticks * HASTE) : ticks;
	}

	/** Hands of shadow come after everybody through the floor, wherever no stand gives light. */
	@Override
	public void infusedAttack() {
		lungesAgain = false;
		startAction(Action.GRASP, GRASP, GRASPS);
		if (fires != null) {
			tell("grasp", ChatFormatting.LIGHT_PURPLE);
		}
	}

	private void grasp(ServerLevel level, int ticks) {
		if (ticks < GRASPS || ticks > GRASP_TO || (ticks - GRASPS) % GRASP_EVERY != 2) {
			return;
		}
		for (LivingEntity e : foesAround(level, this.position(), GRASP_FAR)) {
			hand(level, e.position(), e.getYRot() + 180.0f); // face to face
		}
		for (int i = 0; i < phase(); i++) { // and some for those who run without looking
			double angle = this.random.nextDouble() * Math.PI * 2.0;
			double away = 3.0 + this.random.nextDouble() * 6.0;
			hand(level, this.position().add(Math.cos(angle) * away, 0.0, Math.sin(angle) * away), this.random.nextFloat() * 360.0f);
		}
	}

	private void hand(ServerLevel level, Vec3 at, float yaw) {
		Vec3 floor = new Vec3(at.x, this.getY(), at.z);
		if (fires == null ? level.getBlockState(BlockPos.containing(floor)).getCollisionShape(level, BlockPos.containing(floor)).isEmpty() : fires.isFloor(floor) && !fires.lights(floor)) {
			ShadowHand.reach(level, this, floor, yaw);
		}
	}

	@Override
	protected int committed(Action what) {
		return switch (what) {
			case LUNGE -> LUNGE_LOCKED;
			case DEVOUR -> BITES - DRAWS_FROM + 4;
			case SNUFF, VANISH, APPEAR, BURNED, EXPOSED, RECOVER -> Integer.MAX_VALUE / 2;
			default -> super.committed(what);
		};
	}

	/** Who carries a flame, the nearest first; or null. */
	private LivingEntity carrier() {
		return fires == null ? null : fires.carriers().stream().filter(this::isFoe).min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
	}

	@Override
	protected boolean startsOther(ServerLevel level, LivingEntity target) {
		lungeIn--;
		devourIn--;
		vanishIn--;
		if (this.isNoAi() || toSnuff() != null) {
			return true; // that comes first
		}
		double distance = this.distanceTo(target);
		boolean sees = this.hasLineOfSight(target);
		boolean carries = fires != null && fires.flame(target) != null;
		blind = sees ? 0 : blind + 1;
		if (lungesAgain) {
			if (sees && distance < LUNGE_FAR + LUNGE_REACH) {
				lunge();
				return true;
			}
			lungesAgain = false;
		}
		if (lungeIn <= (carries ? 70 : 0) && sees && distance > 3.6 && distance < LUNGE_FAR + LUNGE_REACH) {
			lunge();
			return true;
		}
		if (devourIn <= 0 && sees && distance > 2.5 && distance < DRAWS_FAR - 1.5) {
			devour();
			return true;
		}
		if (fires != null && (vanishIn <= 0 && distance > 10.5 || blind > 60)) {
			vanishTo(target.position(), 4.0);
			return true;
		}
		return false;
	}

	@Override
	protected boolean strike(ServerLevel level, LivingEntity target, float strength, double push) {
		boolean hurt = super.strike(level, target, strength, push);
		if (hurt && fires != null) {
			fires.putOut(target);
		}
		return hurt;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		switch (what) {
			case SPAWN -> {
				if (ticks == 72 && fires != null) { // the last light of the hall is gone
					this.entityData.set(DARK, 1);
				}
			}
			case LUNGE -> throwHimself(level, ticks);
			case DEVOUR -> draw(level, ticks);
			case GRASP -> grasp(level, ticks);
			case SNUFF -> {
				if (ticks == SNUFFS && snuffed != null) {
					fires.douse(snuffed);
				}
			}
			case APPEAR -> {
				if (ticks < APPEARS && ticks % 4 == 0) {
					ring(level, ParticleTypes.SOUL_FIRE_FLAME, this.position(), APPEARS_WIDE);
				}
			}
			case BURNED -> level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.4, this.getZ(), ticks < BARE + 4 ? 14 : 3, 0.9, 1.2, 0.9, 0.06);
			case EXPOSED -> {
				if (ticks % 6 == 0) {
					level.sendParticles(ParticleTypes.SMALL_FLAME, this.getX(), this.getY() + 1.6, this.getZ(), 5, 0.7, 0.8, 0.7, 0.02);
				}
			}
			default -> {}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		switch (what) {
			case ATTACK -> {
				foesInFront(level, CLAWS - this.getBbWidth() / 2.0, 70).forEach(e -> strike(level, e, 1.0f, 0.7));
				sounds("slash.blow", 0.8f);
			}
			case LUNGE -> {
				reachOut(level, LUNGE_REACH);
				sounds("slam.blow", 1.0f);
				Vec3 at = before(LUNGE_REACH - 0.8, 0.0);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.4, at.z, 20, 0.7, 0.3, 0.7, 0.03);
			}
			case DEVOUR -> bite(level);
			case SNUFF -> {
				foesInFront(level, 2.8 - this.getBbWidth() / 2.0, 35).forEach(e -> strike(level, e, 0.8f, 0.5));
				sounds("slash.blow", 0.7f);
			}
			case APPEAR -> {
				foesAround(level, this.position(), APPEARS_WIDE).forEach(e -> strike(level, e, 0.9f, 0.9));
				sounds("slam.blow", 0.85f);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 40, 1.4, 0.2, 1.4, 0.04);
			}
			default -> {}
		}
	}

	private void reachOut(ServerLevel level, double reach) {
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(reach), this::isFoe)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double ahead = way.dot(facing);
			if (ahead > -0.5 && ahead < reach + e.getBbWidth() / 2.0 && way.subtract(facing.scale(ahead)).length() < LUNGE_WIDE + e.getBbWidth() / 2.0
					&& Math.abs(e.getY() - this.getY()) < 3.0 && this.hasLineOfSight(e) && grazed.add(e.getUUID())) {
				strike(level, e, 1.3f, 1.1);
			}
		}
	}

	private void throwHimself(ServerLevel level, int ticks) {
		if (ticks <= LUNGE_FROM) {
			if (ticks == LUNGES - LUNGE_LOCKED) {
				LivingEntity target = this.getTarget();
				run = wayAhead(level, target == null ? LUNGE_FAR : Math.clamp(this.distanceTo(target) - 2.4, 1.0, LUNGE_FAR));
			}
			if (ticks % 3 == 1) {
				double far = (ticks < LUNGES - LUNGE_LOCKED ? wayAhead(level, LUNGE_FAR) : run) + LUNGE_REACH;
				for (double away = 1.0; away <= far; away += 0.7) {
					for (int sign = -1; sign <= 1; sign += 2) {
						Vec3 at = before(away, LUNGE_WIDE * sign);
						level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.1, at.z, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		if (ticks <= LUNGES) {
			this.move(MoverType.SELF, Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(run / (LUNGES - LUNGE_FROM)));
			if (ticks < LUNGES) {
				reachOut(level, 1.6);
			}
		}
	}

	/** Those his mouth can get at: before him, not behind a pillar. */
	private List<LivingEntity> within(ServerLevel level, double far) {
		return foesInFront(level, far - this.getBbWidth() / 2.0, DRAWS_WIDE);
	}

	private void draw(ServerLevel level, int ticks) {
		if (ticks < DRAWS_FROM - 2 && ticks % 4 == 1) { // so far, and so wide
			for (double yaw = -DRAWS_WIDE; yaw <= DRAWS_WIDE; yaw += 5.0) {
				Vec3 at = inDirection(yaw, DRAWS_FAR, 0.15);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			for (double away = 2.0; away < DRAWS_FAR; away += 0.8) {
				for (int sign = -1; sign <= 1; sign += 2) {
					Vec3 at = inDirection(DRAWS_WIDE * sign, away, 0.15);
					level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
		if (ticks < DRAWS_FROM || ticks > DRAWS_TO) {
			return;
		}
		Vec3 mouth = inDirection(0.0, 0.6, 2.0);
		for (int i = 0; i < 5; i++) {
			Vec3 from = inDirection((this.random.nextDouble() * 2.0 - 1.0) * DRAWS_WIDE, 3.0 + this.random.nextDouble() * (DRAWS_FAR - 3.0), 0.3 + this.random.nextDouble() * 2.5);
			Vec3 way = mouth.subtract(from);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 0, way.x, way.y, way.z, 0.12);
		}
		for (LivingEntity e : within(level, DRAWS_FAR)) {
			Vec3 way = this.position().subtract(e.position()).multiply(1.0, 0.0, 1.0);
			if (way.length() < 1.6) {
				continue;
			}
			Vec3 pull = way.normalize().scale(DRAW);
			e.setDeltaMovement(pull.x, e.getDeltaMovement().y, pull.z);
			e.hurtMarked = true;
			Vec3 at = e.getBoundingBox().getCenter();
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 0, way.x, 0.5, way.z, 0.08);
		}
	}

	private void bite(ServerLevel level) {
		sounds("wave.blow", 0.8f);
		for (LivingEntity e : within(level, BITE)) {
			boolean carried = fires != null && fires.flame(e) != null;
			if (strike(level, e, 1.8f, 1.2) && carried) {
				this.heal(this.getMaxHealth() * NOURISHES);
				if (e instanceof ServerPlayer player) {
					player.sendSystemMessage(Component.translatable("dungeon.delversrealm.palace.swallowed").withStyle(ChatFormatting.RED), true);
				}
			}
		}
	}

	// ---------------------------------------------------------------- how he puts out the light

	/** The stand he is about to put out: one that has burnt for a while, unless somebody carries a flame. */
	private FirePlace toSnuff() {
		if (fires == null || stage != Stage.FREE || !isShrouded() || !fires.carriers().isEmpty()) {
			return null;
		}
		return fires.lit().stream().filter(stand -> stand.ticks(0.0f) > hurried(PATIENCE[phase() - 1])).min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
	}

	private final class SnuffGoal extends Goal {
		private int walks;

		SnuffGoal() {
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return !busy() && toSnuff() != null;
		}

		@Override
		public boolean canContinueToUse() {
			return stage == Stage.FREE && toSnuff() != null;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void start() {
			walks = 0;
		}

		@Override
		public void tick() {
			FirePlace stand = toSnuff();
			if (stand == null || busy()) {
				return;
			}
			double away = stand.position().subtract(position()).horizontalDistance();
			if (away <= SNUFF_FROM) {
				snuff(stand);
			} else if (away > 8.0 || ++walks > 60) {
				vanishTo(stand.position(), SNUFF_FROM - 0.3);
			} else {
				getLookControl().setLookAt(stand);
				getNavigation().moveTo(stand.getX(), stand.getY(), stand.getZ(), 1.2);
			}
		}
	}

	private void snuff(FirePlace stand) {
		snuffed = stand;
		this.getNavigation().stop();
		turnTo(stand.position());
		startAction(Action.SNUFF, SNUFF, CLOSES);
	}

	private void turnTo(Vec3 at) {
		Vec3 way = at.subtract(this.position());
		float yaw = (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0);
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	// ---------------------------------------------------------------- how he goes through the floor

	/** He sinks into the floor and rises out of it beside that place. */
	public void vanishTo(Vec3 where, double beside) {
		Vec3 spot = null;
		double start = this.random.nextDouble() * Math.PI * 2.0;
		for (int i = 0; i < 16 && spot == null; i++) {
			double angle = start + Math.PI / 8.0 * i;
			Vec3 at = new Vec3(where.x + Math.cos(angle) * beside, fires.middle().y, where.z + Math.sin(angle) * beside);
			if (fires.isFloor(at) && this.level().noBlockCollision(this, this.getBoundingBox().move(at.subtract(this.position())))) {
				spot = at;
			}
		}
		goesTo = spot == null ? fires.middle() : spot;
		vanishIn = phase() >= 2 ? 140 : 200;
		blind = 0;
		lungesAgain = false;
		stage = Stage.VANISHING;
		this.getNavigation().stop();
		startAction(Action.VANISH, VANISH, 0);
		sounds("fade", 1.0f);
	}

	private void travel(ServerLevel level) {
		if (stage == Stage.VANISHING && !super.busy()) {
			stage = Stage.AWAY;
			wait = AWAY;
			this.setDeltaMovement(Vec3.ZERO);
			this.snapTo(goesTo.x, goesTo.y, goesTo.z, this.getYRot(), 0.0f);
		} else if (stage == Stage.AWAY) {
			if (wait % 3 == 0) {
				ring(level, ParticleTypes.SOUL_FIRE_FLAME, goesTo, APPEARS_WIDE);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, goesTo.x, goesTo.y + 0.1, goesTo.z, 8, 0.9, 0.05, 0.9, 0.01);
			}
			if (--wait <= 0) {
				stage = Stage.APPEARING;
				FirePlace stand = toSnuffNear();
				LivingEntity target = this.getTarget();
				if (stand != null) {
					turnTo(stand.position());
				} else if (target != null) {
					turnTo(target.position());
				}
				startAction(Action.APPEAR, APPEAR, APPEARS);
				sounds("rise", 1.0f);
			}
		} else if (stage == Stage.APPEARING && !super.busy()) {
			stage = Stage.FREE;
		}
	}

	private FirePlace toSnuffNear() {
		return fires.lit().stream().filter(stand -> stand.position().subtract(this.position()).horizontalDistance() < SNUFF_FROM + 0.5).findFirst().orElse(null);
	}

	// ---------------------------------------------------------------- how he burns

	@Override
	public void aiStep() {
		if (this.level() instanceof ServerLevel && this.isAlive() && !busy()) {
			LivingEntity carrier = carrier();
			if (carrier != null) {
				this.setTarget(carrier);
			}
		}
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || isAppearing()) {
			return;
		}
		if (fires != null) {
			scorch(level);
			travel(level);
			if (stage == Stage.BURNT) {
				kneel(level);
			}
		}
		if (stage == Stage.FREE && toSnuff() == null && infusedTurn()) {
			infusedAttack();
		}
		if (thrallsIn > 0 && !isBurnt() && --thrallsIn == 0) {
			raiseThralls(level);
		}
	}

	private void scorch(ServerLevel level) {
		List<FirePlace> lit = fires.lit();
		boolean fresh = lit.stream().anyMatch(stand -> !burning.contains(stand) && stand.position().subtract(this.position()).horizontalDistance() <= fires.radius() + 0.5);
		burning = Set.copyOf(lit);
		if (stage != Stage.FREE || !isShrouded()) {
			return;
		}
		boolean inLight = fires.lights(this.position()) && !isDoing(Action.SNUFF); // his hand is over it then
		if (inLight || fresh) {
			scorched += (inLight ? 1 : 0) + (fresh ? FLARE : 0);
			level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.6, this.getZ(), 1 + (int) (scorched() * 6), 0.8, 1.1, 0.8, 0.02);
			if (this.tickCount % 5 == 0) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 3.4, this.getZ(), 4, 0.8, 0.5, 0.8, 0.02);
			}
			if (this.tickCount % 12 == 0) {
				soundsAt("soul", this.position(), 0.7f + scorched() * 0.6f);
			}
		} else {
			scorched = Math.max(0.0f, scorched - 0.5f);
		}
		if (scorched >= BURNS_AFTER) {
			burn();
		}
	}

	/** The shroud goes up in flames, now. */
	public void burn() {
		stage = Stage.BURNT;
		scorched = 0.0f;
		lungesAgain = false;
		this.getNavigation().stop();
		startAction(Action.BURNED, BURNED, BARE);
		sounds("hurt", 0.6f);
	}

	private void recover() {
		startAction(Action.RECOVER, RECOVER, CLAD);
		sounds("rise", 0.8f);
	}

	private void kneel(ServerLevel level) {
		if (isDoing(Action.BURNED) && actionTicks() == BARE) {
			this.entityData.set(SHROUDED, false);
			sounds("cracks", 0.8f);
			soundsAt("wave.blow", this.position(), 1.2f);
			level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 2.4, this.getZ(), 90, 1.0, 1.2, 1.0, 0.16);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 2.4, this.getZ(), 50, 1.2, 1.3, 1.2, 0.05);
			tell("bare", ChatFormatting.GOLD);
		} else if (isDoing(Action.RECOVER) && actionTicks() == CLAD) {
			this.entityData.set(SHROUDED, true);
			sounds("wave.blow", 0.9f);
			level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 2.4, this.getZ(), 50, 1.4, 1.0, 1.4, 0.08);
			// the darkness he puts on again takes the light around him with it
			fires.lit().stream().filter(stand -> stand.position().subtract(this.position()).horizontalDistance() <= fires.radius() + 1.5).forEach(fires::douse);
		}
		if (super.busy()) {
			return;
		}
		switch (shownAction()) {
			case BURNED -> startAction(Action.EXPOSED, EXPOSED, 0);
			case EXPOSED -> recover();
			default -> {
				stage = Stage.FREE;
				lungeIn = Math.max(lungeIn, 30);
				devourIn = Math.max(devourIn, 60);
			}
		}
	}

	// ---------------------------------------------------------------- the shades

	private void raiseThralls(ServerLevel level) {
		thrallsIn = phase() >= 3 ? 200 : 260;
		thralls.removeIf(id -> {
			Entity e = level.getEntity(id);
			return e == null || !e.isAlive();
		});
		int most = phase() >= 3 ? 3 : 2;
		for (int i = thralls.size(); i < most; i++) {
			ShadeThrall thrall = ModEnemies.SHADE_THRALL.create(level, EntitySpawnReason.MOB_SUMMONED);
			boolean room = false;
			for (int tries = 0; tries < 60 && !room; tries++) {
				double angle = this.random.nextDouble() * Math.PI * 2.0;
				double away = 2.5 + this.random.nextDouble() * 5.5;
				Vec3 at = (fires == null ? this.position() : fires.middle()).add(Math.cos(angle) * away, 0.0, Math.sin(angle) * away);
				thrall.snapTo(at.x, at.y, at.z, this.random.nextFloat() * 360.0f, 0.0f);
				room = level.noCollision(thrall) && (fires == null || fires.isFloor(at) && !fires.lights(at)) && foesAround(level, at, 2.5).isEmpty();
			}
			if (!room) {
				continue; // later, perhaps
			}
			if (this.entityTags().contains(DungeonFight.TAG)) {
				DungeonFight.join(thrall, this);
				thrall.addTag(EnemyRole.FRONT.entityTag());
				thrall.setPersistenceRequired();
			}
			thrall.infuse(this.infusion());
			thrall.fears(fires);
			thrall.setTarget(this.getTarget());
			level.addFreshEntity(thrall);
			thrall.emerge();
			thralls.add(thrall.getUUID());
		}
		sounds("summon.blow", 1.0f);
	}

	/** Now, for tests and pictures. */
	public void callThralls() {
		thrallsIn = 1;
	}

	// ---------------------------------------------------------------- what hurts him

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			doomed = true;
			return super.hurtServer(level, source, damage);
		}
		if (!isUntouchable()) {
			return super.hurtServer(level, source, damage);
		}
		if (!isGone() && !isAppearing() && source.getEntity() instanceof ServerPlayer player) {
			level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 2.2, this.getZ(), 8, 0.8, 0.8, 0.8, 0.02);
			if (this.tickCount - toldAt > 100) {
				toldAt = this.tickCount;
				soundsAt("fade", this.position(), 1.5f);
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.palace.unhurt").withStyle(ChatFormatting.LIGHT_PURPLE), true);
			}
		}
		return false;
	}

	/** No blow is so hard that he skips one of his phases. */
	@Override
	public void setHealth(float health) {
		boolean kept = !this.level().isClientSide() && fires != null && !doomed && this.isAlive();
		super.setHealth(kept ? Math.max(health, this.getMaxHealth() * ENDS[phase() - 1]) : health);
	}

	/** Companions wait until he can be hurt. */
	@Override
	public boolean canBeSeenAsEnemy() {
		return !isUntouchable() && super.canBeSeenAsEnemy();
	}

	@Override
	public boolean isPickable() {
		return !(stage != null && isGone()) && super.isPickable();
	}

	@Override
	public boolean isPushable() {
		return !(stage != null && stage != Stage.FREE) && super.isPushable();
	}

	@Override
	protected void pushEntities() {
		if (stage == Stage.FREE) {
			super.pushEntities();
		}
	}

	/** His claws reach further than he is wide. */
	@Override
	protected AABB getAttackBoundingBox(double inflate) {
		return super.getAttackBoundingBox(inflate + 0.6);
	}
}
