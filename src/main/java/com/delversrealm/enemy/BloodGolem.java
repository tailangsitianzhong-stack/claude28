package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A golem that grabs who stands before it, pulls them close and knocks them into the air; and from its blow a row of
 * crystal spikes runs straight ahead over the floor, as far as the line it drew before. Whoever keeps away from it gets
 * the same.
 */
public class BloodGolem extends Brawler {
	private static final int GRABS = 8;
	private static final int EVERY = 90;
	private static final double FIRST = 1.6;
	private static final double LAST = 8.5;
	private static final double STEP = 0.9;
	private static final double HALF_WIDTH = 0.9;

	private int rowIn = 50;
	private Vec3 from;
	private Vec3 way;
	private double reached;
	private final Set<UUID> hit = new HashSet<>();

	public BloodGolem(EntityType<? extends BloodGolem> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	@Override
	public void attack() {
		rowIn = EVERY;
		super.attack();
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.ATTACK && ticks == GRABS) {
			grab(level);
		}
		if (what == Action.ATTACK && from == null && ticks % 3 == 1 && ticks < swing().blow()) {
			for (int side = -1; side <= 1; side += 2) {
				for (double away = FIRST; away <= LAST; away += 0.6) {
					Vec3 at = before(away, side * HALF_WIDTH);
					level.sendParticles(Blood.RED, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
	}

	/** Whoever is in reach of its claw is pulled right before it, where its fist will be. */
	private void grab(ServerLevel level) {
		for (LivingEntity e : foesInFront(level, 1.8, 45)) {
			if (strike(level, e, 0.35f, 0.0)) {
				Vec3 way = before(1.1, 0.0).subtract(e.position()).multiply(0.35, 0.0, 0.35);
				e.setDeltaMovement(way.x, 0.1, way.z);
				e.hurtMarked = true;
			}
		}
		this.playSound(SoundEvents.CHAIN_PLACE, 1.0f, 0.5f);
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		hit.clear();
		foesInFront(level, swing().reach(), swing().arc()).forEach(e -> hit.add(e.getUUID())); // they feel the blow itself
		super.blow(level, what);
		from = this.position();
		way = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		reached = FIRST;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
			return;
		}
		if (from != null) {
			run(level);
		}
		LivingEntity target = this.getTarget();
		if (busy() || --rowIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > 2.5 && distance < LAST - 1.0 && Math.abs(target.getY() - this.getY()) < 1.0 && this.hasLineOfSight(target)) {
			attack();
		}
	}

	/** One more spike, a step further on. */
	private void run(ServerLevel level) {
		Vec3 at = from.add(way.scale(reached));
		if (reached > LAST || !level.noBlockCollision(this, AABB.ofSize(at.add(0.0, 0.6, 0.0), 0.6, 0.8, 0.6))) {
			from = null;
			return;
		}
		CrystalSpike.grow(level, at, 1.1f + this.random.nextFloat() * 0.4f);
		CrystalSpike.grow(level, at.add(new Vec3(-way.z, 0.0, way.x).scale((this.random.nextDouble() - 0.5) * 1.3)), 0.7f);
		level.sendParticles(Blood.splinters(), at.x, at.y + 0.2, at.z, 6, 0.3, 0.1, 0.3, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, this.getSoundSource(), 0.7f, 0.8f + (float) reached * 0.04f);
		for (LivingEntity e : foesAround(level, at, HALF_WIDTH + 0.2)) {
			if (e.getY() - at.y < 1.2 && hit.add(e.getUUID()) && strike(level, e, 0.8f, 0.2)) {
				e.push(0.0, 0.35, 0.0);
				e.hurtMarked = true;
			}
		}
		reached += STEP;
	}
}
