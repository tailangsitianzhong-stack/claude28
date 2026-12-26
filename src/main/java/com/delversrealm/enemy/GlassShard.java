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

/** A splinter of coloured glass from a cantor of the cathedral, or of a black mirror: it flies straight and fast. */
public class GlassShard extends MonsterMissile {
	private static final float SPEED = 0.9f;
	private static final int LASTS = 30;

	public GlassShard(EntityType<? extends GlassShard> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	static GlassShard send(EntityType<GlassShard> kind, ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 way) {
		GlassShard shard = new GlassShard(kind, level);
		shard.setOwner(owner);
		shard.snapTo(from);
		shard.setDeltaMovement(way.normalize().scale(SPEED));
		return shard;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.AMETHYST_SHARD;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.2, this.getZ(), 1, 0.02, 0.02, 0.02, 0.0);
			if (this.tickCount >= LASTS) {
				this.discard();
			}
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && hit.getEntity() instanceof LivingEntity e) {
			// five fly at once from the mirror: each is weaker than the one of a cantor
			owner.strike(level, e, this.getType() == ModEnemies.MIRROR_SHARD ? 0.5f : 1.0f, 0.3);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.2, this.getZ(), 8, 0.15, 0.15, 0.15, 0.1);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.glass_shard.hit"), this.getSoundSource(), 1.0f, 1.0f);
			this.discard();
		}
	}
}
