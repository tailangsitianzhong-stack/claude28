package com.delversrealm.enemy;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The golden beetle of the tomb. It waits on a stone over a chasm, bites whoever lands there, and once it has bitten twice or
 * has lost half its health it swells up and bursts, which throws everybody near it away. It never walks off its stone.
 */
public class TombScarab extends DungeonMonster {
	private static final int BITE_LENGTH = 12;
	private static final int BITE = 6;
	private static final int BURST_LENGTH = 24;
	private static final int BURSTS = 20;
	private static final double SPEED = 0.11;
	private static final double SEES = 6.0;
	private static final double REACH = 1.2;
	private static final double BLASTS = 2.6;

	/** The top of its stone, or null where it walks as others do. */
	private AABB home;
	private int bites;
	private int bitten;
	private boolean bursting;
	private boolean burst;

	public TombScarab(EntityType<? extends TombScarab> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 3;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false) {
				@Override
				public boolean canUse() {
					return home == null && !busy() && super.canUse();
				}

				@Override
				protected void checkAndPerformAttack(LivingEntity target) {
					// it bites by its own rules, see aiStep
				}
			});
		}
	}

	public void setHome(AABB stone) {
		home = stone;
	}

	public void bite() {
		bitten = BITE_LENGTH + 14;
		bites++;
		startAction(Action.ATTACK, BITE_LENGTH, BITE);
	}

	public void swell() {
		bursting = true;
		startAction(Action.BURST, BURST_LENGTH, BURSTS);
		this.playSound(SoundEvents.CREEPER_PRIMED, 0.8f, 1.4f);
	}

	@Override
	protected int committed(Action what) {
		return what == Action.BURST ? BURSTS : super.committed(what);
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (what == Action.BURST && ticks < BURSTS && ticks % 4 == 1) {
			ring(level, ParticleTypes.HAPPY_VILLAGER, this.position(), BLASTS);
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.ATTACK) {
			for (LivingEntity e : foesInFront(level, REACH, 70)) {
				strike(level, e, 1.0f, 0.25);
			}
			this.playSound(SoundEvents.TURTLE_EGG_CRACK, 0.8f, 1.6f);
		} else if (what == Action.BURST) {
			burst = true;
			for (LivingEntity e : foesAround(level, this.position(), BLASTS)) {
				if (strike(level, e, 1.2f, 1.2)) {
					e.push(0.0, 0.25, 0.0);
				}
			}
			level.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(), 3, 0.6, 0.2, 0.6, 0.0);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 0.5, this.getZ(), 30, 0.8, 0.5, 0.8, 0.0);
			this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7f, 1.6f);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		bitten--;
		if (busy()) {
			return;
		}
		if (burst) {
			this.discard(); // nothing of it is left
			return;
		}
		LivingEntity target = this.getTarget();
		if (target != null && (!target.isAlive() || home != null && (this.distanceTo(target) > SEES * 2.0 || Math.abs(target.getY() - this.getY()) > 6.0))) {
			this.setTarget(null);
			target = null;
		}
		if (this.getHealth() <= this.getMaxHealth() / 2.0f || bites >= 2 && bitten <= 0) {
			swell();
			return;
		}
		if (target == null) {
			return;
		}
		Vec3 way = target.position().subtract(this.position());
		double distance = way.horizontalDistance();
		if (distance <= REACH + this.getBbWidth() / 2.0 && Math.abs(way.y) < 1.5) {
			if (bitten <= 0) {
				face(way);
				bite();
			}
		} else if (home != null && distance < SEES) {
			face(way);
			Vec3 to = way.multiply(1.0, 0.0, 1.0).normalize().scale(SPEED);
			double x = Math.clamp(this.getX() + to.x, home.minX + this.getBbWidth() / 3.0, home.maxX - this.getBbWidth() / 3.0);
			double z = Math.clamp(this.getZ() + to.z, home.minZ + this.getBbWidth() / 3.0, home.maxZ - this.getBbWidth() / 3.0);
			this.setDeltaMovement(x - this.getX(), this.getDeltaMovement().y, z - this.getZ());
		}
	}

	private void face(Vec3 way) {
		this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
		this.yBodyRot = this.getYRot();
		this.yHeadRot = this.getYRot();
	}

	/** Once it has burst nothing hurts it: it is gone already. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return !burst && super.hurtServer(level, source, damage);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (home != null) {
			output.store("home", com.mojang.serialization.Codec.DOUBLE.listOf(), java.util.List.of(home.minX, home.minY, home.minZ, home.maxX, home.maxY, home.maxZ));
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		input.read("home", com.mojang.serialization.Codec.DOUBLE.listOf(6, 6)).ifPresent(h -> home = new AABB(h.get(0), h.get(1), h.get(2), h.get(3), h.get(4), h.get(5)));
	}
}
