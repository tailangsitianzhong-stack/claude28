package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The spear a spear warden throws: it flies in a flat arc to where its target stood, and throws back whom it hits. */
public class SpearShot extends MonsterMissile {
	private static final float SPEED = 1.5f;
	private static final double DROP = 0.02;
	private static final int LASTS = 40;

	public SpearShot(EntityType<? extends SpearShot> type, Level level) {
		super(type, level);
	}

	static SpearShot shoot(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 at) {
		SpearShot spear = new SpearShot(ModEnemies.SPEAR_SHOT, level);
		spear.setOwner(owner);
		spear.snapTo(from);
		Vec3 way = at.subtract(from);
		// a little higher, so that it comes down on the spot
		double ticks = way.horizontalDistance() / SPEED;
		spear.shoot(way.x, way.y + DROP * ticks * ticks / 2.0, way.z, SPEED, 0.0f);
		return spear;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.TRIDENT;
	}

	@Override
	protected double getDefaultGravity() {
		return DROP;
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide() && this.tickCount >= LASTS) {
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
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 8, 0.15, 0.15, 0.15, 0.1);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.spear_shot.hit"), this.getSoundSource(), 1.0f, 1.0f);
			this.discard();
		}
	}
}
