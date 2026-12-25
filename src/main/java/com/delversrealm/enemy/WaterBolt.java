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

/** What the archers of the ocean shoot: a ball of water that pushes back whom it hits. */
public class WaterBolt extends MonsterMissile {
	private static final float SPEED = 1.2f;

	public WaterBolt(EntityType<? extends WaterBolt> type, Level level) {
		super(type, level);
	}

	static WaterBolt shoot(ServerLevel level, DungeonMonster owner, LivingEntity target) {
		WaterBolt bolt = new WaterBolt(ModEnemies.WATER_BOLT, level);
		bolt.setOwner(owner);
		bolt.setItem(new ItemStack(Items.HEART_OF_THE_SEA));
		bolt.snapTo(owner.before(0.9, 0.4).add(0.0, owner.getBbHeight() * 0.6, 0.0));
		double x = target.getX() - bolt.getX();
		double y = target.getY(0.5) - bolt.getY();
		double z = target.getZ() - bolt.getZ();
		double time = Math.sqrt(x * x + z * z) / SPEED;
		bolt.shoot(x, y + bolt.getGravity() * time * time / 2.0, z, SPEED, 14 - level.getDifficulty().getId() * 4);
		return bolt;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.HEART_OF_THE_SEA;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			for (int i = 0; i < 3; i++) {
				this.level().addParticle(ParticleTypes.SPLASH, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.0, 0.0);
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity target && this.getOwner() instanceof DungeonMonster owner
				&& owner.strike(level, target, 1.0f, 0.6)) {
			target.extinguishFire();
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.1, this.getZ(), 24, 0.3, 0.2, 0.3, 0.2);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.water_bolt.hit"), this.getSoundSource(), 1.0f, 1.0f);
			this.discard();
		}
	}
}
