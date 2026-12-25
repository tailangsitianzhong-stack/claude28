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

/** One of the small lights that circle the sovereign of the mist, sent out at the players. */
public class LampOrb extends MonsterMissile {
	private static final double SPEED = 0.6;
	private static final int LASTS = 34;

	public LampOrb(EntityType<? extends LampOrb> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static LampOrb send(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 way) {
		LampOrb orb = new LampOrb(ModEnemies.LAMP_ORB, level);
		orb.setOwner(owner);
		orb.snapTo(from);
		orb.setDeltaMovement(way.normalize().scale(SPEED));
		return orb;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.GLOWSTONE_DUST;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SMALL_FLAME, this.getX(), this.getY() + 0.25, this.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
			if (this.tickCount >= LASTS) {
				this.discard();
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && hit.getEntity() instanceof LivingEntity e) {
			owner.strike(level, e, 0.6f, 0.4);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.25, this.getZ(), 10, 0.15, 0.15, 0.15, 0.05);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.lamp_orb.hit"), this.getSoundSource(), 1.2f, 1.0f);
			this.discard();
		}
	}
}
