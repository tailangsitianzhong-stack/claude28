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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Keeps its distance and shoots. */
public class Archer extends DungeonMonster {
	private static final double TOO_CLOSE = 5.0;
	private static final double IN_RANGE = 14.0;

	/** What it shoots. */
	public enum Missile { ARROW, BURNING_ARROW, WATER, LIGHTNING, SPIKES }

	/** @param length ticks of the whole shot, after {@code loose} of which the arrow flies */
	public record Bow(int length, int loose, Missile missile) {}

	/** Lightning: how far it runs, how wide it is, and how long before it the archer stops following its target. */
	private static final double BOLT_RANGE = 18.0;
	private static final double BOLT_WIDTH = 0.25;
	private static final int BOLT_AIMED = 7;

	/** Spikes: how wide the circle is out of which they break, and how long before it no longer follows the target. */
	private static final double SPIKES_RADIUS = 1.5;
	private static final int SPIKES_AIMED = 9;

	private final Bow bow;
	/** Where the lightning will go, or the spikes will come from. */
	private Vec3 aim;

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
		aim = null;
		startAction(Action.SHOOT, bow.length(), bow.loose());
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		if (bow.missile() != Missile.LIGHTNING && bow.missile() != Missile.SPIKES || ticks >= bow.loose()) {
			return;
		}
		LivingEntity target = this.getTarget();
		if (bow.missile() == Missile.SPIKES) {
			if (target != null && target.isAlive() && (aim == null || ticks < bow.loose() - SPIKES_AIMED)) {
				aim = Blood.floorBelow(level, target.position(), this);
			}
			if (aim != null && ticks % 3 == 1) {
				ring(level, Blood.RED, aim, SPIKES_RADIUS);
			}
			return;
		}
		if (target != null && target.isAlive() && (aim == null || ticks < bow.loose() - BOLT_AIMED)) {
			aim = target.getBoundingBox().getCenter();
		}
		if (aim != null && ticks % 3 == 1) {
			Sparks.line(level, muzzle(), boltEnd(level));
		}
	}

	private Vec3 muzzle() {
		return this.position().add(0.0, this.getBbHeight() * 0.7, 0.0);
	}

	/** Where the lightning stops: at a wall, or where it runs out. */
	private Vec3 boltEnd(ServerLevel level) {
		Vec3 from = muzzle();
		Vec3 to = from.add(aim.subtract(from).normalize().scale(BOLT_RANGE));
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
	}

	/** It hits everybody on the line at once. */
	private void lightning(ServerLevel level) {
		Vec3 from = muzzle();
		Vec3 to = boltEnd(level);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0), this::isFoe)) {
			AABB box = e.getBoundingBox().inflate(BOLT_WIDTH);
			if (box.contains(from) || box.clip(from, to).isPresent()) {
				strike(level, e, 1.0f, 0.3);
			}
		}
		Sparks.bolt(level, from, to);
		this.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.5f, 1.8f);
		aim = null;
	}

	@Override
	protected void blow(ServerLevel level, Action what) {
		if (bow.missile() == Missile.LIGHTNING) {
			if (aim != null) {
				lightning(level);
			}
			return;
		}
		if (bow.missile() == Missile.SPIKES) {
			if (aim != null) {
				Blood.erupt(level, aim, SPIKES_RADIUS);
				for (LivingEntity e : foesAround(level, aim, SPIKES_RADIUS)) {
					if (strike(level, e, 1.0f, 0.0)) {
						e.push(0.0, 0.4, 0.0);
						e.hurtMarked = true;
					}
				}
				aim = null;
			}
			return;
		}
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
