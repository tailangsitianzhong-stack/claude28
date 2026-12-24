package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mends the others like every acolyte, but has a weapon as well: pillars of soul fire under the feet of its foes. */
public class AbyssPriest extends Acolyte {
	private static final int EVERY = 90;
	private static final int LENGTH = 30;
	private static final int BLOW = 18;
	/** Ticks before the pillar from which on its circle no longer follows the target. */
	private static final int SETTLED = 11;
	private static final double RANGE = 14.0;
	private static final double RADIUS = 1.5;

	private int castIn = 40;
	private Vec3 spot;

	public AbyssPriest(EntityType<? extends AbyssPriest> type, Level level, Look look) {
		super(type, level, look, Gift.NONE);
	}

	public void cast(LivingEntity target) {
		castIn = EVERY + this.random.nextInt(40);
		spot = target.position();
		this.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8f, 0.7f);
		startAction(Action.CAST, LENGTH, BLOW);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		LivingEntity target = this.getTarget();
		if (!this.level().isClientSide() && this.isAlive() && !busy() && --castIn <= 0 && target != null && target.isAlive()
				&& this.distanceTo(target) < RANGE && this.hasLineOfSight(target)) {
			cast(target);
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what != Action.CAST || ticks >= BLOW) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (ticks <= BLOW - SETTLED && target != null) {
			spot = new Vec3(target.getX(), target.onGround() ? target.getY() : Math.min(target.getY(), spot.y), target.getZ());
		}
		if (ticks % 3 == 1) {
			ring(level, SoulFire.BLUE, spot, RADIUS);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.CAST) {
			SoulFire.pillar(level, this, spot, RADIUS, 1.0f);
		} else {
			super.blow(level, what);
		}
	}
}
