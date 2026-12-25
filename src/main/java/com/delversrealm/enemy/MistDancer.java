package com.delversrealm.enemy;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The sword dancer of the mist: it cuts as it turns, and now and then dissolves into the mist and comes out of it behind its target. */
public class MistDancer extends DungeonMonster {
	private static final int CUT_LENGTH = 12;
	private static final int CUT = 6;
	private static final double REACH = 1.8;
	private static final int FADE_LENGTH = 16;
	private static final int GONE_AT = 8;
	/** How long it is not to be seen, and when in that time it moves. */
	private static final int HIDDEN_FOR = 26;
	private static final int MOVES_AT = 14;
	private static final double BEHIND = 1.7;

	private int fadeIn = 80;
	private int cuts;
	private int hidden;

	public MistDancer(EntityType<? extends MistDancer> type, Level level, Look look) {
		super(type, level, look);
		this.xpReward = 8;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new SwingGoal(this, 1.0, 22, this::cut));
		}
	}

	public void cut() {
		cuts++;
		startAction(Action.ATTACK, CUT_LENGTH, CUT);
	}

	public void fade() {
		fadeIn = 140 + this.random.nextInt(60);
		cuts = 0;
		startAction(Action.FADE, FADE_LENGTH, GONE_AT);
		this.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.6f, 1.5f);
	}

	/** Whether it is in the mist just now. */
	public boolean isHidden() {
		return hidden > 0;
	}

	@Override
	public boolean busy() {
		return super.busy() || hidden > 0;
	}

	@Override
	protected void updateControlFlags() {
		super.updateControlFlags();
		if (hidden > 0) {
			for (Goal.Flag flag : List.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK)) {
				this.goalSelector.setControlFlag(flag, false);
			}
		}
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (what == Action.ATTACK) {
			for (LivingEntity e : foesInFront(level, REACH, 100)) {
				strike(level, e, 1.0f, 0.2);
			}
			this.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.7f);
		} else if (what == Action.FADE) {
			hidden = HIDDEN_FOR;
			this.setInvisible(true);
			puff(level);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level) || !this.isAlive() || this.isNoAi()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (hidden > 0) {
			hidden--;
			this.setInvisible(hidden > 0);
			this.getNavigation().stop();
			this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
			if (hidden == HIDDEN_FOR - MOVES_AT && target != null && target.isAlive()) {
				moveBehind(level, target);
			}
			if (hidden == 0) {
				stopAction();
				puff(level);
				if (target != null && target.isAlive() && this.distanceTo(target) < REACH + 1.0) {
					Vec3 way = target.position().subtract(this.position());
					this.setYRot((float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0));
					this.yBodyRot = this.getYRot();
					cut();
				}
			}
			return;
		}
		if (!busy() && target != null && target.isAlive() && this.distanceTo(target) < 12.0f && (--fadeIn <= 0 || cuts >= 3)) {
			fade();
		}
	}

	/** To the back of its target, or else to its side; where there is no room for it, it stays. */
	private void moveBehind(ServerLevel level, LivingEntity target) {
		for (float turn : new float[] {180.0f, 135.0f, -135.0f, 90.0f, -90.0f}) {
			Vec3 at = target.position().add(Vec3.directionFromRotation(0.0f, target.getYRot() + turn).scale(BEHIND));
			if (level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(at))
					&& !level.noCollision(this, this.getDimensions(this.getPose()).makeBoundingBox(at).move(0.0, -0.5, 0.0))) {
				this.teleportTo(at.x, at.y, at.z);
				return;
			}
		}
	}

	private void puff(ServerLevel level) {
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.9, this.getZ(), 14, 0.3, 0.6, 0.3, 0.02);
	}

	/** While it is mist nothing hurts it. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return hidden <= 0 && super.hurtServer(level, source, damage);
	}

	@Override
	public boolean isPickable() {
		return !this.isInvisible() && super.isPickable();
	}
}
