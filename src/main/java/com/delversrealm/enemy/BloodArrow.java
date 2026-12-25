package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** A splinter of red crystal, one of three shot in a row. Where it hits the ground, a small spike grows. */
public class BloodArrow extends AbstractArrow {
	private static final float SPEED = 1.5f;
	private static final float STRENGTH = 0.5f;
	private static final double SPIKE_RADIUS = 0.9;

	public BloodArrow(EntityType<? extends BloodArrow> type, Level level) {
		super(type, level);
		this.pickup = Pickup.DISALLOWED;
	}

	static BloodArrow shoot(ServerLevel level, DungeonMonster owner, Vec3 from, LivingEntity target) {
		BloodArrow arrow = new BloodArrow(ModEnemies.BLOOD_ARROW, level);
		arrow.setOwner(owner);
		arrow.snapTo(from);
		Vec3 way = target.position().add(0.0, target.getBbHeight() * 0.4, 0.0).subtract(from);
		double time = way.horizontalDistance() / SPEED;
		arrow.shoot(way.x, way.y + arrow.getDefaultGravity() * time * time / 2.0, way.z, SPEED, 14 - level.getDifficulty().getId() * 4);
		return arrow;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && entity instanceof LivingEntity living && this.getOwner() instanceof DungeonMonster owner && owner.isFoe(living);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(Blood.RED, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		if (this.level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity target && this.getOwner() instanceof DungeonMonster owner) {
			target.invulnerableTime = 0; // the three come too quickly for the usual pause between two hits
			owner.strike(level, target, STRENGTH, 0.1);
			this.playSound(ModSounds.get("monster.blood_arrow.hit"), 1.0f, 1.0f);
			this.discard();
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (!(this.level() instanceof ServerLevel level)) {
			super.onHitBlock(hit);
			return;
		}
		if (hit.getDirection() == net.minecraft.core.Direction.UP && this.getOwner() instanceof DungeonMonster owner && owner.isAlive()) {
			Blood.erupt(level, hit.getLocation(), SPIKE_RADIUS);
			owner.foesAround(level, hit.getLocation(), SPIKE_RADIUS).forEach(e -> owner.strike(level, e, STRENGTH, 0.1));
		} else {
			level.sendParticles(Blood.splinters(), this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.1);
		}
		this.discard();
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}
}
