package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Guards the king of the abyss: a wide cut, and now and then a thrust along a marked lane, from which soul fire goes on
 * further than the blade. Once half of its health is gone it thrusts twice, each time at where its target is by then.
 */
public class RoyalGuard extends DungeonMonster {
	private static final int THRUST_EVERY = 100;
	private static final int THRUST_LENGTH = 30;
	private static final int THRUST_BLOW = 18;
	/** The first of two thrusts ends early. */
	private static final int THRUST_CHAINED = 24;
	private static final double LANE = 7.5;
	private static final double HALF_WIDTH = 1.0;

	private int thrustIn = 60;
	private boolean again;

	public RoyalGuard(EntityType<? extends RoyalGuard> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 25;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 32, this::slash));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Seraph.attributes().add(Attributes.ARMOR, 8.0).add(Attributes.STEP_HEIGHT, 1.0);
	}

	public void slash() {
		startAction(Action.SLASH, 22, 11);
	}

	public void thrust() {
		thrust(this.getHealth() < this.getMaxHealth() / 2.0f);
	}

	private void thrust(boolean twice) {
		again = twice;
		thrustIn = THRUST_EVERY;
		this.playSound(SoundEvents.BEACON_POWER_SELECT, 1.0f, 0.6f);
		startAction(Action.THRUST, twice ? THRUST_CHAINED : THRUST_LENGTH, THRUST_BLOW);
	}

	/** The lane has to stay where it is for long enough to step out of it. */
	@Override
	protected int committed(Action what) {
		return what == Action.THRUST ? 8 : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (this.level().isClientSide() || busy() || !this.isAlive() || target == null || !target.isAlive()) {
			return;
		}
		if (again) {
			thrust(false);
		} else if (--thrustIn <= 0 && this.distanceTo(target) < LANE && this.hasLineOfSight(target)) {
			thrust();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.THRUST && ticks < THRUST_BLOW && ticks % 3 == 1) {
			for (double away = 1.0; away <= LANE; away += 0.5) {
				for (int side = -1; side <= 1; side += 2) {
					Vec3 at = before(away, side * HALF_WIDTH);
					level.sendParticles(SoulFire.BLUE, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.SLASH) {
			foesInFront(level, 2.1, 85).forEach(e -> strike(level, e, 1.0f, 0.7));
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
			return;
		}
		Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), before(LANE, 0.0)).inflate(1.5, 2.5, 1.5), this::isFoe)) {
			Vec3 way = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			double along = way.dot(facing);
			double aside = way.subtract(facing.scale(along)).length();
			if (along > 0.0 && along <= LANE && aside <= HALF_WIDTH + e.getBbWidth() / 2.0 && this.hasLineOfSight(e) && strike(level, e, 1.4f, 0.9)) {
				SoulFire.wither(e, this);
			}
		}
		for (double away = 2.5; away <= LANE; away += 0.5) {
			Vec3 at = before(away, 0.0);
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 1.3, at.z, 5, 0.25, 0.4, 0.25, 0.03);
		}
		this.playSound(SoundEvents.TRIDENT_THROW.value(), 1.5f, 0.5f);
		this.playSound(SoundEvents.FIRECHARGE_USE, 1.0f, 0.5f);
	}
}
