package com.delversrealm.enemy;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Keeps its distance and shoots. */
public class RuinArcher extends RuinMonster {
	private static final double TOO_CLOSE = 5.0;
	private static final double IN_RANGE = 14.0;
	private static final int RELOAD = 30;

	public RuinArcher(EntityType<? extends RuinArcher> type, Level level) {
		super(type, level);
		this.xpReward = 5;
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18.0).add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2, new ShootGoal());
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		LivingEntity target = this.getTarget();
		if (target != null && target.isAlive()) {
			shoot(level, target);
		}
	}

	private void shoot(ServerLevel level, LivingEntity target) {
		ItemStack ammunition = new ItemStack(Items.ARROW);
		AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammunition, 1.0f, null);
		double x = target.getX() - this.getX();
		double y = target.getY(0.33) - arrow.getY();
		double z = target.getZ() - this.getZ();
		Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6f,
				14 - level.getDifficulty().getId() * 4);
		this.playSound(SoundEvents.SKELETON_SHOOT, 1.0f, 1.1f);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.MOSS_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.MOSS_BREAK;
	}

	private class ShootGoal extends Goal {
		private int reload = RELOAD / 2;

		ShootGoal() {
			this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = getTarget();
			return target != null && target.isAlive();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target == null) {
				return;
			}
			getLookControl().setLookAt(target, 30.0f, 30.0f);
			reload--;
			if (busy()) {
				return;
			}
			double distance = distanceTo(target);
			boolean sees = hasLineOfSight(target);
			if (sees && reload <= 0 && distance <= IN_RANGE) {
				reload = RELOAD;
				startAction(Action.SHOOT, 18, 13);
			} else if (!sees || distance > IN_RANGE) {
				getNavigation().moveTo(target, 1.0);
			} else if (distance < TOO_CLOSE && getNavigation().isDone()) {
				Vec3 away = DefaultRandomPos.getPosAway(RuinArcher.this, 10, 4, target.position());
				if (away != null) {
					getNavigation().moveTo(away.x, away.y, away.z, 1.1);
				}
			} else if (distance >= TOO_CLOSE) {
				getNavigation().stop();
			}
		}
	}
}
