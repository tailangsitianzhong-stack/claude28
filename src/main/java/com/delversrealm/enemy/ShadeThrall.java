package com.delversrealm.enemy;

import com.delversrealm.dungeon.HolyFires;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** A shade that crawls out of the floor when the {@link LightEater} is hurt badly enough. In the light of a holy fire it burns away. */
public class ShadeThrall extends Brawler {
	private static final int EMERGE = 16;
	private static final float BURNS = 5.0f;

	private HolyFires fires;

	public ShadeThrall(EntityType<? extends ShadeThrall> type, Level level, Look look, Swing swing) {
		super(type, level, look, swing);
		this.xpReward = 2;
	}

	/** The fires in the hall where it is. */
	void fears(HolyFires hall) {
		fires = hall;
	}

	public void emerge() {
		startAction(Action.EMERGE, EMERGE, 0);
	}

	@Override
	protected boolean isImmobile() {
		return isDoing(Action.EMERGE) || super.isImmobile();
	}

	@Override
	protected String kin() {
		return "mist_stalker";
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (this.level() instanceof ServerLevel level && this.isAlive() && fires != null && this.tickCount % 10 == 0 && fires.lights(this.position())) {
			level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.5, this.getZ(), 10, 0.3, 0.3, 0.3, 0.03);
			this.hurtServer(level, level.damageSources().magic(), BURNS);
		}
	}
}
