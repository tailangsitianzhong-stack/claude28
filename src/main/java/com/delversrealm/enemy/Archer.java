package com.delversrealm.enemy;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
	public enum Missile { ARROW, BURNING_ARROW, WATER, LIGHTNING, SPLINTERS, BOLT, MIST, SOUL, BALL, SPEAR, SHARD }

	/**
	 * @param length ticks of the whole shot, after {@code loose} of which the arrow flies
	 * @param from   where it flies from, blocks (ahead, up, to the right) of the archer's feet; null: where its kind of missile usually does
	 */
	public record Bow(int length, int loose, Missile missile, Vec3 from) {
		public Bow(int length, int loose, Missile missile) {
			this(length, loose, missile, null);
		}
	}

	/** Lightning: how far it runs, how wide it is, and how long before it the archer stops following its target. */
	private static final double BOLT_RANGE = 18.0;
	private static final double BOLT_WIDTH = 0.25;
	private static final int BOLT_AIMED = 7;

	/** Splinters: it turns a cartwheel and shoots one at each of these ticks, wherever the bow is then (blocks ahead, to the right, up). */
	private static final int[] SPLINTERS = {8, 11, 13};
	private static final double[][] BOW = {{0.6, -0.25, 0.85}, {0.5, 0.4, 1.25}, {0.5, 0.05, 1.8}};

	/** A heavy bolt flies fast and nearly straight, to where its target stood this many ticks before. */
	private static final int BOLT_HELD = 4;
	private static final float BOLT_SPEED = 2.6f;
	/** A gunner stands still for longer once it has taken aim, which one can see. */
	private static final int BALL_HELD = 8;

	/** A spear is aimed where its target stood this many ticks before. */
	private static final int SPEAR_HELD = 6;

	private final Bow bow;
	/** Where the lightning or the bolt will go. */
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

	@Override
	protected String kin() {
		return bow.missile() == Missile.ARROW || bow.missile() == Missile.BURNING_ARROW ? "bow" : null;
	}

	public void draw() {
		aim = null;
		startAction(Action.SHOOT, bow.length(), bow.loose());
	}

	@Override
	protected void windUp(ServerLevel level, Action what, int ticks) {
		LivingEntity target = this.getTarget();
		if (bow.missile() == Missile.BOLT) {
			if (target != null && target.isAlive() && (aim == null || ticks <= bow.loose() - BOLT_HELD)) {
				aim = target.getBoundingBox().getCenter();
			}
			return;
		}
		if (bow.missile() == Missile.SPEAR) {
			if (target != null && target.isAlive() && (aim == null || ticks <= bow.loose() - SPEAR_HELD)) {
				aim = target.getBoundingBox().getCenter();
			}
			if (ticks == bow.loose() - SPEAR_HELD) {
				sounds("shoot.hold", 1.0f); // drawn back as far as it goes
			}
			return;
		}
		if (bow.missile() == Missile.BALL) {
			if (target != null && target.isAlive() && (aim == null || ticks <= bow.loose() - BALL_HELD)) {
				aim = target.getBoundingBox().getCenter();
			}
			if (ticks == bow.loose() - BALL_HELD) {
				sounds("shoot.hold", 1.0f);
			} else if (ticks > bow.loose() - BALL_HELD && ticks < bow.loose()) {
				Vec3 tip = before(0.85, 0.3).add(0.0, 1.0, 0.0);
				level.sendParticles(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 1, 0.05, 0.05, 0.05, 0.01);
			}
			return;
		}
		if (bow.missile() == Missile.SPLINTERS) {
			for (int i = 0; i < SPLINTERS.length; i++) {
				if (ticks == SPLINTERS[i] && target != null && target.isAlive()) {
					Vec3 from = before(BOW[i][0], BOW[i][1]).add(0.0, BOW[i][2], 0.0);
					level.addFreshEntity(BloodArrow.shoot(level, this, from, target));
					sounds("shoot.splinter", 1.0f + i * 0.08f);
				}
			}
			return;
		}
		if (bow.missile() != Missile.LIGHTNING || ticks >= bow.loose()) {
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
		if (bow.missile() == Missile.SPLINTERS) {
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
			return;
		}
		if (bow.missile() == Missile.BALL) {
			Vec3 from = muzzle(level, target, 0.95, 0.3, 1.0);
			level.addFreshEntity(GunBall.shoot(level, this, from, aim == null ? target.getBoundingBox().getCenter() : aim));
			level.sendParticles(ParticleTypes.POOF, from.x, from.y, from.z, 6, 0.1, 0.1, 0.1, 0.04);
			return;
		}
		if (bow.missile() == Missile.SPEAR) {
			Vec3 from = muzzle(level, target, 0.9, 0.35, 1.5);
			level.addFreshEntity(SpearShot.shoot(level, this, from, aim == null ? target.getBoundingBox().getCenter() : aim));
			return;
		}
		if (bow.missile() == Missile.MIST) {
			level.addFreshEntity(MistOrb.shoot(level, this, muzzle(level, target, 1.8, 0.0, 1.55), target));
			return;
		}
		if (bow.missile() == Missile.SHARD) {
			Vec3 from = muzzle(level, target, bow.from().x, bow.from().z, bow.from().y);
			level.addFreshEntity(GlassShard.send(ModEnemies.PRISM_SHARD, level, this, from, target.getBoundingBox().getCenter().subtract(from)));
			return;
		}
		if (bow.missile() == Missile.SOUL) {
			level.addFreshEntity(SoulOrb.shoot(level, this, muzzle(level, target, 0.9, -0.5, 1.6), target));
			return;
		}
		ItemStack ammunition = new ItemStack(Items.ARROW);
		AbstractArrow arrow = ProjectileUtil.getMobArrow(this, ammunition, 1.0f, null);
		if (bow.missile() == Missile.BURNING_ARROW) {
			arrow.igniteForSeconds(100);
		}
		if (bow.missile() == Missile.BOLT) {
			arrow.setPos(bow.from() == null ? muzzle(level, target, 1.1, 0.0, 1.15) : muzzle(level, target, bow.from().x, bow.from().z, bow.from().y));
			Vec3 way = aim.subtract(arrow.position());
			Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, way.x, way.y + way.horizontalDistance() * 0.04, way.z, BOLT_SPEED, 1.0f);
			return;
		}
		if (bow.from() != null) {
			arrow.setPos(muzzle(level, target, bow.from().x, bow.from().z, bow.from().y));
		}
		double x = target.getX() - arrow.getX();
		double y = target.getY(0.33) - arrow.getY();
		double z = target.getZ() - arrow.getZ();
		Projectile.spawnProjectileUsingShoot(arrow, level, ammunition, x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6f,
				14 - level.getDifficulty().getId() * 4);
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
