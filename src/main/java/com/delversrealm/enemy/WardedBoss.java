package com.delversrealm.enemy;

import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A boss of the dungeons under the Forgotten Ruins. When it has lost a quarter of its health, and again when it is down to
 * 40%, it goes to the middle of its room, strikes a pose and stands there behind a barrier, and nothing hurts it until the
 * players have done what they have to (see dungeon/Ordeal). Then the barrier breaks and it kneels for a moment. If they fail,
 * everybody in the room is struck, the boss gets back some of its health, and it all starts over.
 */
public abstract class WardedBoss extends Boss {
	public static final int POSE = 30;
	public static final int UNLEASH = 44;
	/** When the great blow falls. */
	public static final int UNLEASHED = 28;
	public static final int STAGGER = 80;
	/** What it gets back when the players fail, as a share of its whole health. */
	public static final float MENDS = 0.15f;
	/** How far the barrier reaches, and how high its middle is. */
	public static final double WARD = 4.5;
	public static final double WARD_UP = 2.7;
	/** Its health, as a share, at the end of its first and second phase. */
	private static final float[] ENDS = {0.75f, 0.4f, 0.0f};
	private static final double STRIDE = 0.45;
	/** By phase: ticks until a sunlit one does again what only a sunlit one does. */
	private static final int[] SUN_EVERY = {0, 280, 230, 180};
	/** If something is in its way for so long, it is simply there. */
	private static final int LONGEST_WAY = 60;
	private static final int FOR_EVER = Integer.MAX_VALUE;

	private enum Stage { FREE, WITHDRAWING, POSING, GUARDING, UNLEASHING, KNEELING }

	private Stage stage = Stage.FREE;
	private Vec3 centre;
	private AABB room;
	private int walked;
	private int sunIn = 140;
	/** Its health cannot fall below this share before the barrier that belongs there was broken. */
	private float least;

	protected WardedBoss(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
		this.xpReward = 200;
	}

	/** The colour of its barrier. */
	public abstract int wardColour();

	/** The attack that only a sunlit one has. */
	public abstract void sunAttack();

	private ParticleOptions glimmer() {
		return new DustParticleOptions(wardColour(), 1.4f);
	}

	// ---------------------------------------------------------------- what the fight tells it

	@Override
	public void onDungeonPhase(int newPhase) {
		super.onDungeonPhase(newPhase);
		least = ENDS[newPhase - 1];
	}

	/** The share of its health at which its present phase ends. */
	public float phaseEnds() {
		return least;
	}

	/** Goes to the middle of its room to stand behind a barrier; from now on nothing hurts it. */
	public void withdraw(Vec3 middle, AABB inside) {
		stage = Stage.WITHDRAWING;
		centre = middle;
		room = inside;
		walked = 0;
		stopAction();
		this.setTarget(null);
		this.getNavigation().stop();
		this.playSound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.6f);
	}

	/** Whether it is on its way behind the barrier or stands there. */
	public boolean isWarded() {
		return stage != null && stage != Stage.FREE && stage != Stage.KNEELING;
	}

	/** Whether it stands still behind its barrier: now the players have to do something. */
	public boolean isGuarding() {
		return stage == Stage.GUARDING;
	}

	public boolean isKneeling() {
		return stage == Stage.KNEELING;
	}

	/** The players have done it: the barrier breaks and it falls on its knees. */
	public void shatter() {
		stage = Stage.KNEELING;
		startAction(Action.STAGGER, STAGGER, 0);
		if (this.level() instanceof ServerLevel level) {
			shards(level);
		}
		this.playSound(SoundEvents.GLASS_BREAK, 3.0f, 0.5f);
		this.playSound(SoundEvents.BEACON_DEACTIVATE, 2.0f, 0.7f);
		this.playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2.0f, 0.5f);
	}

	/** The players have failed. */
	public void unleash() {
		stage = Stage.UNLEASHING;
		startAction(Action.UNLEASH, UNLEASH, UNLEASHED);
		this.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0f, 0.6f);
	}

	// ---------------------------------------------------------------- how it goes about it

	@Override
	public boolean busy() {
		return super.busy() || isWarded();
	}

	@Override
	protected void updateControlFlags() {
		super.updateControlFlags();
		if (isWarded()) {
			for (Goal.Flag flag : List.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK)) {
				this.goalSelector.setControlFlag(flag, false);
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		if (isWarded()) {
			this.getNavigation().stop();
		} else if (isSunlit() && this.getTarget() != null && !isAppearing() && !isKneeling() && --sunIn <= 0 && !busy()) {
			sunIn = SUN_EVERY[phase()]; // counted while it swings as well, or it would never come beside somebody who stays there
			sunAttack();
		}
		if (stage == Stage.WITHDRAWING) {
			walk(level);
		} else if (isWarded()) {
			fend(level);
		}
		if (stage != Stage.FREE && stage != Stage.WITHDRAWING && !super.busy()) {
			switch (stage) {
				case POSING -> {
					stage = Stage.GUARDING;
					startAction(Action.GUARD, FOR_EVER, 0);
				}
				case UNLEASHING -> pose();
				case KNEELING -> stage = Stage.FREE;
				default -> {}
			}
		}
	}

	private void walk(ServerLevel level) {
		Vec3 way = centre.subtract(this.position()).multiply(1.0, 0.0, 1.0);
		double distance = way.length();
		if (distance > STRIDE && ++walked < LONGEST_WAY) {
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
			this.setYBodyRot(this.getYRot());
			this.setYHeadRot(this.getYRot());
			this.move(MoverType.SELF, way.scale(STRIDE / distance));
			level.sendParticles(glimmer(), this.getX(), this.getY() + this.getBbHeight() / 2.0, this.getZ(), 6, 0.8, 1.6, 0.8, 0.0);
			return;
		}
		if (distance > STRIDE) {
			level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 2.0, this.getZ(), 30, 0.8, 1.5, 0.8, 0.02);
			this.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0f, 0.5f);
		}
		this.snapTo(centre.x, centre.y, centre.z, this.getYRot(), 0.0f);
		this.setDeltaMovement(Vec3.ZERO);
		pose();
	}

	private void pose() {
		stage = Stage.POSING;
		Player nearest = this.level().getNearestPlayer(this, 40.0);
		if (nearest != null) {
			Vec3 way = nearest.position().subtract(this.position());
			this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
		}
		startAction(Action.POSE, POSE, 0);
		this.playSound(SoundEvents.BEACON_POWER_SELECT, 2.0f, 0.6f);
	}

	/** Whether the barrier keeps people out just now. */
	protected boolean fends() {
		return true;
	}

	/** Nobody stays inside of the barrier. */
	private void fend(ServerLevel level) {
		this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
		if (!fends()) {
			return;
		}
		for (LivingEntity e : foesAround(level, this.position(), WARD - 0.4)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			Vec3 push = (way.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0.0f, this.getYRot()) : way.normalize()).scale(0.25);
			e.push(push.x, e.onGround() ? 0.08 : 0.0, push.z);
			e.hurtMarked = true;
		}
		if (stage == Stage.GUARDING && this.tickCount % 60 == 0) {
			this.playSound(SoundEvents.BEACON_AMBIENT, 2.0f, 0.7f);
		}
	}

	private void shards(ServerLevel level) {
		Vec3 middle = this.position().add(0.0, WARD_UP, 0.0);
		for (int i = 0; i < 90; i++) {
			Vec3 way = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).normalize();
			Vec3 at = middle.add(way.scale(WARD));
			level.sendParticles(i % 3 == 0 ? ParticleTypes.END_ROD : glimmer(), at.x, at.y, at.z, 0, way.x, way.y, way.z, 0.35);
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		super.windUp(level, what, ticks);
		if (what == Action.UNLEASH && ticks < UNLEASHED && ticks % 3 == 1) { // drawn in from the whole room
			for (int i = 0; i < 24; i++) {
				double angle = Math.PI * 2.0 * i / 24;
				double away = 10.0 * (1.0 - ticks / (UNLEASHED + 4.0)) + 1.0;
				level.sendParticles(glimmer(), this.getX() + Math.cos(angle) * away, this.getY() + 0.2, this.getZ() + Math.sin(angle) * away, 2, 0.1, 0.1, 0.1, 0.0);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		super.blow(level, what);
		if (what != Action.UNLEASH) {
			return;
		}
		AABB everywhere = room == null ? this.getBoundingBox().inflate(12.0, 8.0, 12.0) : room;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, everywhere, this::isFoe)) { // there is no hiding from this
			strike(level, e, 1.3f, 1.2);
		}
		this.heal(this.getMaxHealth() * MENDS);
		shards(level);
		level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 1.0, this.getZ(), 24, 5.0, 0.8, 5.0, 0.0);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 2.5, this.getZ(), 40, 1.0, 1.6, 1.0, 0.0);
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0f, 0.5f);
		this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 2.0f, 0.7f);
	}

	@Override
	public boolean isPushable() {
		return !isWarded() && super.isPushable();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			least = 0.0f;
		} else if (isWarded()) {
			if (source.getSourcePosition() != null && this.tickCount % 4 == 0) {
				this.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.5f, 0.6f);
			}
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	public void setHealth(float health) {
		super.setHealth(this.level().isClientSide() || !this.isAlive() ? health : Math.max(health, this.getMaxHealth() * least));
	}

	@Override
	public boolean usesRoomHelpers() {
		return false;
	}
}
