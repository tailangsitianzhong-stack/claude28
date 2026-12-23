package com.delversrealm.enemy;

import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
public class Archer extends DungeonMonster {
	private static final double TOO_CLOSE = 5.0;
	private static final double IN_RANGE = 14.0;

	/** What it shoots. */
	public enum Missile { ARROW, BURNING_ARROW, WATER }

	/** @param length ticks of the whole shot, after {@code loose} of which the arrow flies */
	public record Bow(int length, int loose, Missile missile) {}

	private final Bow bow;

	public Archer(EntityType<? extends Archer> type, Level level, Look look, Bow bow) {
		super(type, level, look);
		this.bow = bow;
		this.xpReward = 5;
		if (level instanceof ServerLevel) {
			this.goalSelector.addGoal(2, new ShootGoal());
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18.0).add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26);
	}

	public void draw() {
		startAction(Action.SHOOT, bow.length(), bow.loose());
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		LivingEntity target = this.getTarget();
		if (target != null && target.isAlive()) {
			shoot(level, target);
		}
	}

	private void shoot(ServerLevel level, LivingEntity target) {
		if (bow.missile() == Missile.WATER) {
			level.addFreshEntity(WaterBolt.shoot(level, this, target));
			this.playSound(SoundEvents.LLAMA_SPIT, 1.0f, 0.7f);
			return;
		}
		ItemStack ammunition = new ItemStack(Items.ARROW);
		AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammunition, 1.0f, null);
		if (bow.missile() == Missile.BURNING_ARROW) {
			arrow.igniteForSeconds(100);
		}
		double x = target.getX() - this.getX();
		double y = target.getY(0.33) - arrow.getY();
		double z = target.getZ() - this.getZ();
		Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6f,
				14 - level.getDifficulty().getId() * 4);
		this.playSound(SoundEvents.SKELETON_SHOOT, 1.0f, 1.1f);
	}

	private class ShootGoal extends Goal {
		private int reload = 15;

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
				reload = bow.length() + 12;
				draw();
			} else if (!sees || distance > IN_RANGE) {
				getNavigation().moveTo(target, 1.0);
			} else if (distance < TOO_CLOSE && getNavigation().isDone()) {
				Vec3 away = DefaultRandomPos.getPosAway(Archer.this, 10, 4, target.position());
				if (away != null) {
					getNavigation().moveTo(away.x, away.y, away.z, 1.1);
				}
			} else if (distance >= TOO_CLOSE) {
				getNavigation().stop();
			}
		}
	}
}
