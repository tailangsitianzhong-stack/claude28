package com.delversrealm.enemy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The boss of the Crimson Soul, a giant with an axe on a chain. He uses the three animations of a {@link Boss} for blows
 * of his own:
 * <ul>
 * <li>the sweep cleaves the ground: crystal breaks out of it in a row, from the second phase on a long one, in the last
 * phase in three;
 * <li>the slam throws the axe at those who keep away. Whom it hits is hooked and dragged to him, and from the second
 * phase on he cleaves the ground right after;
 * <li>for the call he shatters the crystals on his back. They come down at his sides, and until they have grown again
 * he is hurt more. With them come his soldiers and crystals that drain life (see BossHazards).
 * </ul>
 */
public class Reaper extends Boss {
	/** The three spikes of the model: the tick at which each breaks out, and how far ahead. */
	private static final int[] RIFT_TICKS = {20, 22, 24};
	private static final double[] RIFTS = {1.9, 3.3, 4.8};
	private static final double RIFT_WIDTH = 1.4;
	private static final double SHORT_ROW = 5.9;
	private static final double LONG_ROW = 11.0;
	private static final double STEP = 1.1;
	private static final double ROW_WIDTH = 1.0;
	private static final double FAN = 28.0;

	/** The throw: when the axe is pulled back, when it is in his hand again, and when he goes on if he has more in mind. */
	private static final int PULLED = 29;
	private static final int CAUGHT = 36;
	private static final int GOES_ON = 40;
	private static final double CHAIN_WIDTH = 1.1;
	private static final double DRAGGED_TO = 3.0;
	private static final int THROW_EVERY = 110;
	private static final double THROWS_FROM = 4.5;
	private static final double THROWS_TO = 9.5;

	/** The time without his crystals, and how much more hurts him then. */
	public static final int BARE_FROM = 22;
	public static final int BARE_TO = 42;
	private static final float BARE = 1.5f;
	private static final double PILLARS = 2.9;
	private static final double PILLAR_RADIUS = 1.7;

	private final Set<UUID> hit = new HashSet<>();
	private final List<UUID> hooked = new ArrayList<>();
	private int swings;
	private int throwIn = 60;
	/** Whether he throws a second time if the first hits nobody. */
	private boolean throwsAgain;
	/** Whether the present shattering brings helpers. */
	private boolean calling;
	private boolean crystalsDue;

	public Reaper(EntityType<? extends Boss> type, Level level, Look look, Style style) {
		super(type, level, look, style);
	}

	@Override
	protected void attack() {
		if (++swings % 3 == 0) {
			calling = false;
			startAction(Action.SUMMON, style().call().length(), style().call().blow());
		} else {
			sweep();
		}
	}

	@Override
	public void sweep() {
		hit.clear();
		super.sweep();
	}

	@Override
	public void slam() {
		hurl(phase() >= 3);
	}

	private void hurl(boolean again) {
		throwsAgain = again;
		throwIn = THROW_EVERY;
		hit.clear();
		hooked.clear();
		startAction(Action.SLAM, style().slam().length(), style().slam().blow());
	}

	@Override
	public void call() {
		calling = true;
		super.call();
	}

	@Override
	public boolean growsCrystals() {
		boolean due = crystalsDue;
		crystalsDue = false;
		return due;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || target == null || !target.isAlive() || !this.isAlive()) {
			return;
		}
		if (--throwIn <= 0 && inThrow(target)) {
			slam();
		}
	}

	private boolean inThrow(LivingEntity target) {
		double distance = this.distanceTo(target);
		return distance > THROWS_FROM && distance < THROWS_TO && this.hasLineOfSight(target);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return super.hurtServer(level, source, isBare() ? damage * BARE : damage);
	}

	private boolean isBare() {
		return isDoing(Action.SUMMON) && actionTicks() >= BARE_FROM && actionTicks() <= BARE_TO;
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		switch (what) {
			case SLASH -> cleave(level, ticks);
			case SLAM -> hurl(level, ticks);
			case SUMMON -> shatter(level, ticks);
			default -> super.windUp(level, what, ticks);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		// everything happens in windUp, tick by tick
	}

	// ---------------------------------------------------------------- cleaving the ground

	private double row() {
		return phase() >= 2 ? LONG_ROW : SHORT_ROW;
	}

	private void cleave(ServerLevel level, int ticks) {
		int fan = phase() >= 3 ? 1 : 0;
		if (ticks < RIFT_TICKS[0]) {
			if (ticks % 3 == 1) {
				for (int i = -fan; i <= fan; i++) {
					for (double away = i == 0 ? 1.5 : 3.5; away <= row(); away += 0.6) {
						double half = away < SHORT_ROW && i == 0 ? RIFT_WIDTH : ROW_WIDTH;
						mark(level, inDirection(i * FAN, away, 0.0).add(aside(i * FAN, half)));
						mark(level, inDirection(i * FAN, away, 0.0).add(aside(i * FAN, -half)));
					}
				}
			}
			return;
		}
		if (ticks == RIFT_TICKS[0]) { // the axe itself, from his left up into the air
			foesInFront(level, 4.2, 55).forEach(e -> {
				if (hit.add(e.getUUID()) && strike(level, e, 1.0f, 0.4)) {
					lift(e, 0.45);
				}
			});
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.8f, 0.4f);
		}
		for (int i = 0; i < RIFTS.length; i++) {
			if (ticks == RIFT_TICKS[i]) {
				breakOut(level, inDirection(0.0, RIFTS[i], 0.0), RIFT_WIDTH, false);
			}
		}
		// and on it runs, faster than one can walk
		double first = fan == 0 ? SHORT_ROW + STEP / 2.0 : 3.5;
		double away = first + (ticks - RIFT_TICKS[2] - (fan == 0 ? 1 : 0)) * STEP;
		if (away >= first && away <= row() && ticks >= RIFT_TICKS[2]) {
			for (int i = -fan; i <= fan; i++) {
				if ((i != 0 || away > SHORT_ROW) && clear(level, inDirection(i * FAN, away, 0.0))) {
					breakOut(level, inDirection(i * FAN, away, 0.0), ROW_WIDTH, true);
				}
			}
		}
	}

	private boolean clear(ServerLevel level, Vec3 at) {
		return level.noBlockCollision(this, AABB.ofSize(at.add(0.0, 0.6, 0.0), 0.6, 0.8, 0.6)) && !level.noBlockCollision(this, AABB.ofSize(at.add(0.0, -0.5, 0.0), 0.4, 0.8, 0.4));
	}

	/** @param shown whether the spike has to be made; the model has the first ones itself */
	private void breakOut(ServerLevel level, Vec3 at, double radius, boolean shown) {
		if (shown) {
			CrystalSpike.grow(level, at, 1.8f + this.random.nextFloat() * 0.6f);
			CrystalSpike.grow(level, at.add((this.random.nextDouble() - 0.5) * 1.4, 0.0, (this.random.nextDouble() - 0.5) * 1.4), 1.0f);
		}
		level.sendParticles(Blood.splinters(), at.x, at.y + 0.3, at.z, 14, radius / 2.0, 0.2, radius / 2.0, 0.15);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, this.getSoundSource(), 1.3f, 0.5f);
		for (LivingEntity e : foesAround(level, at, radius)) {
			if (hit.add(e.getUUID()) && strike(level, e, 0.8f, 0.2)) {
				lift(e, 0.5);
			}
		}
	}

	private static void lift(LivingEntity e, double speed) {
		e.push(0.0, speed, 0.0);
		e.hurtMarked = true;
	}

	/** So many blocks to the right of a line in that direction. */
	private Vec3 aside(double yaw, double blocks) {
		return Vec3.directionFromRotation(0.0f, this.yBodyRot + (float) yaw + 90.0f).scale(blocks);
	}

	private static void mark(ServerLevel level, Vec3 at) {
		level.sendParticles(Blood.RED, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	// ---------------------------------------------------------------- throwing the axe

	private void hurl(ServerLevel level, int ticks) {
		Slam slam = style().slam();
		Vec3 lands = before(slam.ahead(), 0.0);
		if (ticks < slam.blow()) {
			if (ticks % 3 == 1) {
				ring(level, slam.mark(), lands, slam.radius());
				for (double away = 2.0; away < slam.ahead() - slam.radius(); away += 0.6) {
					mark(level, before(away, CHAIN_WIDTH));
					mark(level, before(away, -CHAIN_WIDTH));
				}
			}
			return;
		}
		if (ticks == slam.blow()) {
			for (LivingEntity e : foesAround(level, lands, slam.radius())) {
				if (this.hasLineOfSight(e) && strike(level, e, 1.1f, 0.0)) {
					hooked.add(e.getUUID());
				}
				hit.add(e.getUUID());
			}
			level.sendParticles(ParticleTypes.EXPLOSION, lands.x, lands.y + 0.3, lands.z, 5, slam.radius() / 2.0, 0.1, slam.radius() / 2.0, 0.0);
			level.sendParticles(Blood.splinters(), lands.x, lands.y + 0.3, lands.z, 50, slam.radius() / 2.0, 0.3, slam.radius() / 2.0, 0.2);
			level.playSound(null, lands.x, lands.y, lands.z, SoundEvents.ANVIL_LAND, this.getSoundSource(), 1.0f, 0.5f);
			return;
		}
		if (ticks == PULLED) {
			level.playSound(null, lands.x, lands.y, lands.z, SoundEvents.CHAIN_BREAK, this.getSoundSource(), 1.5f, 0.5f);
		}
		LivingEntity target = this.getTarget();
		if (ticks == GOES_ON && phase() >= 2) {
			if (!hooked.isEmpty()) {
				sweep();
			} else if (throwsAgain && target != null && target.isAlive() && inThrow(target)) {
				hurl(false);
			}
			return;
		}
		if (ticks < PULLED || ticks > CAUGHT) {
			return;
		}
		// back it comes, over whoever stands between it and him, and whom it has hooked comes along
		Vec3 axe = before(slam.ahead() * (CAUGHT - ticks) / (CAUGHT - PULLED), 0.0);
		for (LivingEntity e : foesAround(level, axe, CHAIN_WIDTH + 0.3)) {
			if (hit.add(e.getUUID())) {
				strike(level, e, 0.7f, 0.0);
			}
		}
		for (UUID id : hooked) {
			Entity e = level.getEntity(id);
			if (e == null || !e.isAlive()) {
				continue;
			}
			Vec3 way = before(DRAGGED_TO, 0.0).subtract(e.position()).multiply(1.0, 0.0, 1.0);
			double pull = way.length() < 0.5 || ticks == CAUGHT ? 0.0 : Math.min(1.1, way.length() / 2.0);
			Vec3 drag = way.normalize().scale(pull);
			e.setDeltaMovement(drag.x, ticks == PULLED ? 0.25 : e.getDeltaMovement().y, drag.z);
			e.hurtMarked = true;
			Blood.drain(level, e.getBoundingBox().getCenter(), this.getBoundingBox().getCenter());
		}
	}

	// ---------------------------------------------------------------- shattering his crystals

	private void shatter(ServerLevel level, int ticks) {
		int blow = style().call().blow();
		if (ticks == BARE_FROM) {
			this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0f, 0.4f);
			this.playSound(SoundEvents.RAVAGER_ROAR, 1.2f, 0.6f);
			Vec3 back = before(-0.6, 0.0);
			level.sendParticles(Blood.splinters(), back.x, back.y + 4.2, back.z, 60, 0.8, 0.8, 0.8, 0.3);
		}
		if (isBare() && ticks % 3 == 0) { // here is where it hurts
			Vec3 back = before(-0.6, 0.0);
			level.sendParticles(ParticleTypes.CRIT, back.x, back.y + 3.8, back.z, 6, 0.5, 0.5, 0.5, 0.2);
		}
		for (int side = -1; side <= 1; side += 2) {
			Vec3 at = before(0.45, side * PILLARS);
			if (ticks < blow && ticks > 6 && ticks % 3 == 1) {
				ring(level, Blood.RED, at, PILLAR_RADIUS);
			}
			if (ticks == blow) {
				level.sendParticles(Blood.splinters(), at.x, at.y + 0.4, at.z, 40, 0.8, 0.4, 0.8, 0.2);
				for (LivingEntity e : foesAround(level, at, PILLAR_RADIUS)) {
					if (strike(level, e, 1.1f, 0.6)) {
						lift(e, 0.4);
					}
				}
			}
		}
		if (ticks == blow) {
			this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0f, 0.6f);
			if (calling) {
				callBlow(level);
				crystalsDue = true;
			}
		}
	}
}
