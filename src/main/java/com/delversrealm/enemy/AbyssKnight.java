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

/** Slow and heavy, but whoever keeps away from it is charged: it runs straight ahead over everybody in its way. */
public class AbyssKnight extends Brawler {
	private static final int EVERY = 110;
	private static final int LENGTH = 32;
	private static final int STARTS = 12;
	private static final int STOPS = 22;
	private static final double DISTANCE = 6.0;
	private static final double FROM = 3.2;
	/** How far to its sides and ahead it hits while it runs. */
	private static final double WIDTH = 0.6;

	private int chargeIn = 40;
	private final Set<UUID> hit = new HashSet<>();

	public AbyssKnight(EntityType<? extends AbyssKnight> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	public void charge() {
		chargeIn = EVERY + this.random.nextInt(50);
		hit.clear();
		this.playSound(SoundEvents.RAVAGER_ROAR, 0.6f, 1.4f);
		startAction(Action.CHARGE, LENGTH, STARTS);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --chargeIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > FROM && distance < DISTANCE + 1.0 && Math.abs(target.getY() - this.getY()) < 1.3 && this.onGround() && this.hasLineOfSight(target)) {
			charge();
		}
	}

	@Override
	public float maxUpStep() {
		return isDoing(Action.CHARGE) ? 1.1f : super.maxUpStep();
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.CHARGE || ticks <= STARTS && ticks % 3 != 1 || ticks > STOPS) {
			return;
		}
		double half = this.getBbWidth() / 2.0 + WIDTH;
		if (ticks <= STARTS) {
			for (double away = 1.0; away <= DISTANCE + 0.5; away += 0.6) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 at = before(away, side * half);
					level.sendParticles(SoulFire.BLUE, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
			return;
		}
		this.move(MoverType.SELF, Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(DISTANCE / (STOPS - STARTS)));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(WIDTH, 0.0, WIDTH), this::isFoe)) {
			if (hit.add(e.getUUID()) && strike(level, e, 1.3f, 1.2)) {
				e.push(0.0, 0.3, 0.0);
			}
		}
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.2, this.getZ(), 4, 0.4, 0.1, 0.4, 0.02);
		if (ticks % 3 == 0) {
			this.playSound(SoundEvents.IRON_GOLEM_STEP, 1.0f, 0.7f);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what != Action.CHARGE) { // a charge hits all along its way
			super.blow(level, what);
		}
	}
}
