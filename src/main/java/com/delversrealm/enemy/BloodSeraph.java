package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Guards the way to the reaper. It throws its scythe, which flies out in a curve and comes back, hurting on both ways:
 * one steps aside. To those around it it wraps itself in its six wings, where little hurts it, and throws them open:
 * one steps back.
 */
public class BloodSeraph extends DungeonMonster {
	public static final int REAP = 40;
	public static final int THROWN = 11;
	public static final int TURNS = 19;
	public static final int CAUGHT = 28;
	public static final int BLOOM = 44;
	public static final int OPENS = 22;
	/** It is wrapped in its wings from this tick on until they open. */
	private static final int WRAPPED = 12;
	private static final float THROUGH_WINGS = 0.3f;
	public static final double PETALS = 3.6;
	private static final int REAP_EVERY = 90;
	private static final double REAP_RANGE = 8.0;
	private static final double SCYTHE = 1.9;
	/** Where the scythe of the model is while it flies: tick, blocks ahead, blocks to the right. */
	private static final double[][] FLIGHT = {{11, 2.6, 0.2}, {13, 2.9, 0.6}, {15, 4.6, 1.5}, {17, 5.5, 1.6}, {19, 6.3, 0.8}, {20, 6.5, 0.7}, {22, 4.1, -0.7}, {24, 3.8, -0.6},
			{26, 2.5, -1.5}, {28, 0.6, -2.0}};

	private int reapIn = 40;
	private boolean bloomNext = true;
	private final Set<UUID> hit = new HashSet<>();

	public BloodSeraph(EntityType<? extends BloodSeraph> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 20;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 52, this::attack));
		}
	}

	private void attack() {
		if (bloomNext) {
			bloom();
		} else {
			reap();
		}
		bloomNext = !bloomNext;
	}

	public void reap() {
		reapIn = REAP_EVERY;
		hit.clear();
		startAction(Action.REAP, REAP, THROWN);
	}

	public void bloom() {
		startAction(Action.BLOOM, BLOOM, OPENS);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --reapIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > 3.0 && distance < REAP_RANGE && this.hasLineOfSight(target)) {
			reap();
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean wrapped = isDoing(Action.BLOOM) && actionTicks() >= WRAPPED && actionTicks() < OPENS;
		if (wrapped) {
			this.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.0f, 0.5f);
		}
		return super.hurtServer(level, source, wrapped ? damage * THROUGH_WINGS : damage);
	}

	/** Blocks ahead (1) or to the right (2) of the scythe at a tick. */
	private static double flight(int tick, int what) {
		for (int i = 1; i < FLIGHT.length; i++) {
			if (tick <= FLIGHT[i][0]) {
				return Mth.map(tick, FLIGHT[i - 1][0], FLIGHT[i][0], FLIGHT[i - 1][what], FLIGHT[i][what]);
			}
		}
		return FLIGHT[FLIGHT.length - 1][what];
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.BLOOM) {
			if (ticks < OPENS && ticks % 3 == 1) {
				ring(level, Blood.RED, this.position(), PETALS);
			}
			return;
		}
		if (what != Action.REAP || ticks > CAUGHT) {
			return;
		}
		if (ticks < TURNS && ticks % 3 == 1) { // both sides of the way it will take
			for (double away = 1.0; away <= 7.6; away += 0.55) {
				double half = away > 6.4 ? 1.7 : 2.4;
				mark(level, before(away, half));
				mark(level, before(away, -half));
			}
			for (double side = -1.6; side <= 1.6; side += 0.5) {
				mark(level, before(8.0, side));
			}
		}
		if (ticks < THROWN) {
			return;
		}
		if (ticks == TURNS + 1) {
			hit.clear(); // on its way back it hits once more
		}
		Vec3 scythe = before(flight(ticks, 1), flight(ticks, 2));
		for (LivingEntity e : foesAround(level, scythe, SCYTHE)) {
			if (this.hasLineOfSight(e) && hit.add(e.getUUID())) {
				if (ticks > TURNS) {
					e.invulnerableTime = 0; // that soon after the first time
				}
				strike(level, e, 0.75f, 0.2);
			}
		}
		level.sendParticles(Blood.BRIGHT, scythe.x, scythe.y + 1.4, scythe.z, 8, 0.9, 0.5, 0.9, 0.0);
		if (ticks % 3 == 0) {
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, scythe.x, scythe.y + 1.2, scythe.z, 1, 0.0, 0.0, 0.0, 0.0);
			level.playSound(null, scythe.x, scythe.y + 1.0, scythe.z, SoundEvents.PLAYER_ATTACK_SWEEP, this.getSoundSource(), 0.8f, 0.6f);
		}
	}

	private static void mark(ServerLevel level, Vec3 at) {
		level.sendParticles(Blood.RED, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.BLOOM) {
			return;
		}
		for (LivingEntity e : foesAround(level, this.position(), PETALS)) {
			if (this.hasLineOfSight(e)) {
				strike(level, e, 1.3f, 0.8);
			}
		}
		for (double radius = 1.2; radius < PETALS; radius += 0.8) {
			ring(level, Blood.BRIGHT, this.position().add(0.0, 0.9, 0.0), radius);
		}
		level.sendParticles(Blood.splinters(), this.getX(), this.getY() + 1.5, this.getZ(), 40, 1.6, 0.8, 1.6, 0.2);
		this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5f, 0.7f);
		this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
	}
}
