package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The guardian of the trial corridor: it brings its great axe down on whoever is near, and throws it at whoever stays away. */
public class Executioner extends DungeonMonster {
	private static final int CHOP = 26;
	private static final int CHOP_BLOW = 14;
	private static final double CHOP_REACH = 2.8;
	private static final int HURL = 32;
	private static final int HURL_BLOW = 20;
	private static final int HURL_EVERY = 110;

	private int hurlIn = 60;

	public Executioner(EntityType<? extends Executioner> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 20;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 30, this::chop));
		}
	}

	public void chop() {
		startAction(Action.ATTACK, CHOP, CHOP_BLOW);
	}

	public void hurl() {
		hurlIn = HURL_EVERY + this.random.nextInt(40);
		startAction(Action.SHOOT, HURL, HURL_BLOW);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.SHOOT ? 6 : super.committed(what);
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi() || busy()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (--hurlIn <= 0 && target != null && target.isAlive() && this.distanceTo(target) > 4.0 && this.distanceTo(target) < 14.0 && this.hasLineOfSight(target)) {
			hurl();
		}
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.ATTACK && ticks < CHOP_BLOW && ticks % 3 == 1) {
			ring(level, ParticleTypes.CRIT, before(1.8, 0.0), 1.6);
		} else if (what == Action.SHOOT && ticks < HURL_BLOW && ticks % 3 == 1) {
			for (double away = 1.5; away <= 14.0; away += 0.8) {
				Vec3 at = before(away, 0.0);
				level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.2, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.ATTACK) {
			foesInFront(level, CHOP_REACH, 55).forEach(e -> strike(level, e, 1.2f, 1.0));
			Vec3 at = before(1.8, 0.0);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 24, 0.7, 0.05, 0.7, 0.03);
			this.playSound(SoundEvents.ANVIL_LAND, 1.0f, 0.6f);
		} else {
			LivingEntity target = this.getTarget();
			Vec3 facing = Vec3.directionFromRotation(0.0f, this.yBodyRot);
			Vec3 from = before(1.2, 0.0).add(0.0, 1.5, 0.0);
			Vec3 aim = target == null ? from.add(facing.scale(8.0)) : from.add(facing.scale(8.0)).add(0.0, target.getY() + target.getBbHeight() / 2.0 - from.y, 0.0);
			level.addFreshEntity(HurledAxe.hurl(level, this, from, aim));
			this.playSound(SoundEvents.TRIDENT_THROW.value(), 1.5f, 0.5f);
		}
	}
}
