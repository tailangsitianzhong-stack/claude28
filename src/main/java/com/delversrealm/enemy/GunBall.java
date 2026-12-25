package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A ball out of the arm of a clock gunner: it flies straight to where its target stood, and throws back whom it hits. */
public class GunBall extends MonsterMissile {
	private static final float SPEED = 1.5f;
	private static final int LASTS = 40;

	public GunBall(EntityType<? extends GunBall> type, Level level) {
		super(type, level);
	}

	static GunBall shoot(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 at) {
		GunBall ball = new GunBall(ModEnemies.GUN_BALL, level);
		ball.setOwner(owner);
		ball.setItem(new ItemStack(Items.HEAVY_CORE));
		ball.snapTo(from);
		Vec3 way = at.subtract(from);
		ball.shoot(way.x, way.y, way.z, SPEED, 0.0f);
		return ball;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.HEAVY_CORE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.005;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.15, this.getZ(), 0.0, 0.0, 0.0);
		} else if (this.tickCount >= LASTS) {
			this.discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && hit.getEntity() instanceof LivingEntity e) {
			owner.strike(level, e, 1.0f, 0.8);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(), this.getZ(), 8, 0.15, 0.15, 0.15, 0.03);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.gun_ball.hit"), this.getSoundSource(), 1.0f, 1.0f);
			this.discard();
		}
	}
}
