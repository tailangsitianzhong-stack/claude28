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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A soldier who does not have to walk up to anybody: from a few blocks away it rushes along a marked line and cuts whoever is on it. */
public class StormSoldier extends Brawler {
	private static final int DASH_EVERY = 90;
	private static final int DASH_LENGTH = 22;
	private static final int DASH_BLOW = 10;
	/** Ticks the rush lasts after that. */
	private static final int RUSH = 4;
	private static final double DISTANCE = 7.0;
	private static final double NEAR = 3.2;

	private int dashIn = 30;
	private final Set<UUID> cut = new HashSet<>();

	public StormSoldier(EntityType<? extends StormSoldier> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	public void dash() {
		dashIn = DASH_EVERY + this.random.nextInt(40);
		cut.clear();
		startAction(Action.DASH, DASH_LENGTH, DASH_BLOW);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || --dashIn > 0 || target == null || !target.isAlive()) {
			return;
		}
		double distance = this.distanceTo(target);
		if (distance > NEAR && distance < DISTANCE && Math.abs(target.getY() - this.getY()) < 1.0 && this.onGround() && this.hasLineOfSight(target)) {
			dash();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.DASH) {
			return;
		}
		if (ticks < DASH_BLOW && ticks % 3 == 1) {
			Sparks.line(level, before(0.5, 0.0).add(0.0, 0.15, 0.0), before(DISTANCE, 0.0).add(0.0, 0.15, 0.0));
		}
		if (ticks > DASH_BLOW && ticks <= DASH_BLOW + RUSH) {
			Vec3 step = Vec3.directionFromRotation(0.0f, this.yBodyRot).scale(DISTANCE / RUSH);
			AABB swept = this.getBoundingBox();
			this.move(MoverType.SELF, step);
			swept = swept.minmax(this.getBoundingBox()).inflate(0.35, 0.0, 0.35);
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, swept, this::isFoe)) {
				if (cut.add(e.getUUID())) {
					strike(level, e, 1.2f, 0.3);
				}
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 0.7, this.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.DASH) {
			this.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f, 1.6f);
		} else {
			super.blow(level, what);
		}
	}
}
