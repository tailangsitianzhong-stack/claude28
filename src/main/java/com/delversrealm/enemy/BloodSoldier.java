package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * A soldier whose blade comes apart and swings all the way around it. It is dangerous once more when it falls: a second
 * later the crystal in it bursts, inside a marked circle.
 */
public class BloodSoldier extends Brawler {
	private static final double RADIUS = 2.2;
	/** A body is gone after 20 ticks. */
	private static final int BURSTS_AT = 19;

	public BloodSoldier(EntityType<? extends BloodSoldier> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
	}

	@Override
	protected void tickDeath() {
		super.tickDeath();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if (this.deathTime % 3 == 1 && this.deathTime < BURSTS_AT) {
			ring(level, Blood.RED, this.position(), RADIUS);
		}
		if (this.deathTime == 1) {
			this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f);
		}
		if (this.deathTime == BURSTS_AT) {
			Blood.erupt(level, this.position(), RADIUS);
			foesAround(level, this.position(), RADIUS).forEach(e -> strike(level, e, 1.3f, 0.4));
		}
	}
}
