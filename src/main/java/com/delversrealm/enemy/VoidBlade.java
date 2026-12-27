package com.delversrealm.enemy;

import com.delversrealm.dungeon.Hollow;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What the {@link VoidLord} and the {@link VoidShade shapes that look like him} have in common: how they run, circle around somebody and
 * dash through them. Nothing of the game moves them: the ground they fight on is flat and empty.
 */
public abstract class VoidBlade extends DungeonMonster {
	/** So far from the middle they go. */
	protected static final double ROOM = Hollow.NARROW - 1.3;
	protected static final int DASH = 18;
	protected static final int DASHES = 7;
	/** So many ticks before they go their way is settled, and so many they take for it. */
	private static final int SETTLED = 5;
	private static final int DASHING = 4;
	private static final double DASH_BEYOND = 4.0;
	private static final double DASH_LEAST = 7.0;
	private static final double DASH_MOST = 14.0;
	private static final double DASH_WIDE = 1.35;

	protected Hollow hollow;
	protected LivingEntity prey;
	/** Which way around somebody they go: 1 or -1. */
	protected int around = 1;
	private Vec3 pace = Vec3.ZERO;
	private Vec3 from = Vec3.ZERO;
	private Vec3 to = Vec3.ZERO;
	private final Set<UUID> cut = new HashSet<>();

	protected VoidBlade(EntityType<? extends VoidBlade> type, Level level) {
		super(type, level, new Look(SoundEvents.WARDEN_HURT, SoundEvents.WARDEN_DEATH, 0.0, 0.0f, "void_king"));
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 900.0).add(Attributes.ATTACK_DAMAGE, 16.0).add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.ARMOR, 4.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 64.0);
	}

	@Override
	protected void registerGoals() {}

	/** Heard everywhere between the walls of dark. His shapes sound just as he does. */
	@Override
	protected float loudness() {
		return 4.0f; // so that he is heard across the whole ring
	}

	@Override
	protected float getSoundVolume() {
		return loudness();
	}

	/** What they do next; every tick while they do nothing. */
	protected abstract void next(ServerLevel level);

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		if (hollow == null) { // they are nowhere but there
			this.discard();
			return;
		}
		pace = pace.scale(busy() ? 0.5 : 0.75);
		this.setTarget(prey);
		if (!busy()) {
			next(level);
		}
		Vec3 in = hollow.within(this.position(), ROOM);
		if (in.subtract(this.position()).horizontalDistance() > 0.01 || this.getY() < in.y - 0.5) {
			this.setPos(in.x, Math.max(this.getY(), in.y), in.z);
		}
		this.setDeltaMovement(pace.x, this.getDeltaMovement().y, pace.z);
	}

	// ---------------------------------------------------------------- how they move

	protected void face(Vec3 at) {
		Vec3 way = at.subtract(this.position());
		if (way.horizontalDistanceSqr() > 0.01) {
			face((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
		}
	}

	protected void face(float yaw) {
		this.setYRot(yaw);
		this.setYBodyRot(yaw);
		this.setYHeadRot(yaw);
	}

	/** That fast, at once. */
	protected void rush(Vec3 way, double speed) {
		Vec3 flat = way.multiply(1.0, 0.0, 1.0);
		pace = flat.lengthSqr() < 1.0E-4 ? Vec3.ZERO : flat.normalize().scale(speed);
	}

	/** Gets that fast in a few ticks. */
	protected void run(Vec3 way, double speed) {
		Vec3 now = pace;
		rush(way, speed);
		pace = now.lerp(pace, 0.45);
	}

	/** Goes around that place, that far from it, and keeps an eye on it. */
	protected void circle(Vec3 centre, double radius, double speed) {
		Vec3 out = this.position().subtract(centre).multiply(1.0, 0.0, 1.0);
		double away = out.length();
		out = away < 0.01 ? new Vec3(1.0, 0.0, 0.0) : out.scale(1.0 / away);
		Vec3 along = new Vec3(-out.z, 0.0, out.x).scale(around);
		run(along.add(out.scale(Math.clamp((radius - away) * 0.6, -1.5, 1.5))), speed);
		face(centre);
	}

	/** A step forwards during a blow, but not into whom it is meant for. */
	protected void lunge(double speed) {
		Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot());
		boolean there = prey != null && prey.position().subtract(this.position()).horizontalDistance() < 1.6;
		rush(ahead, there ? 0.0 : speed);
	}

	// ---------------------------------------------------------------- right through somebody

	protected void dash() {
		cut.clear();
		startAction(Action.DASH, DASH, DASHES);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.DASH ? SETTLED : super.committed(what);
	}

	/** Where they have been when they set out, and where they come to a stand. */
	protected void setsOut(ServerLevel level, Vec3 from, Vec3 to) {}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.DASH || ticks < DASHES || ticks > DASHES + DASHING) {
			return;
		}
		if (ticks == DASHES) {
			from = this.position();
			Vec3 ahead = Vec3.directionFromRotation(0.0f, this.getYRot());
			double far = Math.clamp((prey == null ? 0.0 : prey.position().subtract(from).horizontalDistance()) + DASH_BEYOND, DASH_LEAST, DASH_MOST);
			Vec3 middle = hollow.point(0.0, 0.0, 0.0);
			while (far > 0.5 && from.add(ahead.scale(far)).subtract(middle).horizontalDistance() > ROOM) {
				far -= 0.25;
			}
			to = from.add(ahead.scale(far));
			setsOut(level, from, to);
			return;
		}
		Vec3 before = this.position();
		Vec3 now = from.lerp(to, (double) (ticks - DASHES) / DASHING);
		this.setPos(now.x, this.getY(), now.z);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().expandTowards(before.subtract(now)).inflate(DASH_WIDE), this::isFoe)) {
			if (VoidKing.off(e.position(), before, now) < DASH_WIDE + e.getBbWidth() / 2.0 && cut.add(e.getUUID())) {
				hit(level, e, 0.8f, before, 0.3, 0.25);
			}
		}
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, now.x, now.y + 1.2, now.z, 10, 0.3, 0.7, 0.3, 0.05);
	}

	protected void puff(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1.4, at.z, 50, 0.4, 0.9, 0.4, 0.15);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.2, at.z, 12, 0.4, 0.8, 0.4, 0.02);
	}

	// ---------------------------------------------------------------- what does nothing to them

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
	public void knockback(double strength, double x, double z) {}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected void tickHeadTurn(float yaw) {
		this.yBodyRot = this.getYRot();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
