package com.delversrealm.enemy;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/** What the monsters throw: it hits their foes only, and none of them slips through it. */
abstract class MonsterMissile extends ThrowableItemProjectile {
	protected MonsterMissile(EntityType<? extends MonsterMissile> type, Level level) {
		super(type, level);
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && entity instanceof LivingEntity living && this.getOwner() instanceof DungeonMonster owner && owner.isFoe(living);
	}

	/**
	 * The game widens its targets a little with every tick it flies, and finds only those whose side it crosses. If it
	 * stopped just before one and is inside of it as soon as that has grown, it would fly on through it.
	 */
	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() || !this.isAlive()) {
			return;
		}
		double next = Math.clamp((this.tickCount - 1) / 20.0, 0.0, 0.3);
		for (LivingEntity e : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(next), this::canHitEntity)) {
			if (e.getBoundingBox().inflate(Math.max(next, ProjectileUtil.computeMargin(this))).contains(this.position())) {
				this.hitTargetOrDeflectSelf(new EntityHitResult(e, this.position()));
				return;
			}
		}
	}
}
