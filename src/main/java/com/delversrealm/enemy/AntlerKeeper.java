package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The guardian of the mist corridor: it brings its lantern hammer down on whoever is near, and runs its antlers into whoever is not. */
public class AntlerKeeper extends DungeonMonster {
	private static final int SMASH = 22;
	private static final int SMASH_BLOW = 11;
	private static final double SMASH_REACH = 2.8;
	private static final int CHARGE = 36;
	private static final int RUNS = 18;
	private static final int STOPS = 26;
	private static final double STRIDE = 0.75;
	private static final double WIDTH = 0.6;
	private static final int EVERY = 130;

	private int chargeIn = 60;
	private final Set<UUID> hit = new HashSet<>();

	public AntlerKeeper(EntityType<? extends AntlerKeeper> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 20;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 30, this::smash));
		}
	}

	public void smash() {
		startAction(Action.ATTACK, SMASH, SMASH_BLOW);
	}

	public void charge() {
		chargeIn = EVERY + this.random.nextInt(50);
		hit.clear();
		startAction(Action.CHARGE, CHARGE, RUNS);
		this.playSound(SoundEvents.RAVAGER_ROAR, 0.8f, 1.2f);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.CHARGE ? 8 : super.committed(what);
	}

	@Override
	public float maxUpStep() {
		return isDoing(Action.CHARGE) ? 1.1f : super.maxUpStep();
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi() || busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (--chargeIn <= 0 && target != null && target.isAlive() && this.distanceTo(target) > 4.0 && this.distanceTo(target) < 10.0 && this.onGround()
				&& Math.abs(target.getY() - this.getY()) < 1.3 && this.hasLineOfSight(target)) {
			charge();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.ATTACK) {
			if (ticks < SMASH_BLOW && ticks % 3 == 1) {
				ring(level, ParticleTypes.CRIT, before(1.8, 0.0), 1.6);
			}
			return;
		}
		if (what != Action.CHARGE || ticks > STOPS) {
			return;
		}
		double half = this.getBbWidth() / 2.0 + WIDTH;
		if (ticks < RUNS) {
			if (ticks % 4 == 1) {
				for (double away = 1.0; away <= STRIDE * (STOPS - RUNS + 1); away += 0.7) {
					for (int side = -1; side <= 1; side += 2) {
						Vec3 at = before(away, side * half);
						level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
					}
				}
			}
			return;
		}
		this.move(MoverType.SELF, Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(STRIDE));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(WIDTH, 0.0, WIDTH), this::isFoe)) {
			if (hit.add(e.getUUID()) && strike(level, e, 1.2f, 1.4)) {
				e.push(0.0, 0.3, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.2, this.getZ(), 4, 0.4, 0.1, 0.4, 0.02);
		if (ticks % 3 == 0) {
			this.playSound(SoundEvents.RAVAGER_STEP, 1.0f, 0.9f);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.ATTACK) { // a charge hits all along its way
			foesInFront(level, SMASH_REACH, 55).forEach(e -> strike(level, e, 1.2f, 1.0));
			Vec3 at = before(1.8, 0.0);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 24, 0.7, 0.05, 0.7, 0.03);
			this.playSound(SoundEvents.ANVIL_LAND, 1.0f, 0.5f);
		}
	}
}
