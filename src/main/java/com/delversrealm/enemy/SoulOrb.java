package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import com.delversrealm.DelversRealm;
import net.minecraft.core.component.DataComponents;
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

/** Soul fire thrown by the archers of the castle: at first it bends after its target, then it flies on straight. */
public class SoulOrb extends MonsterMissile {
	private static final float SPEED = 0.8f;
	private static final int LASTS = 45;
	private static final int FOLLOWS = 12;
	/** Degrees it can turn in a tick. */
	private static final double BENDS = 3.0;

	private LivingEntity target;

	public SoulOrb(EntityType<? extends SoulOrb> type, Level level) {
		super(type, level);
	}

	static SoulOrb shoot(ServerLevel level, DungeonMonster owner, Vec3 from, LivingEntity target) {
		SoulOrb orb = new SoulOrb(ModEnemies.SOUL_ORB, level);
		orb.setOwner(owner);
		orb.target = target;
		ItemStack look = new ItemStack(Items.FIRE_CHARGE);
		look.set(DataComponents.ITEM_MODEL, DelversRealm.id("soul_orb"));
		orb.setItem(look);
		orb.snapTo(from);
		Vec3 way = target.getBoundingBox().getCenter().subtract(from);
		orb.shoot(way.x, way.y, way.z, SPEED, 0.0f);
		return orb;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIRE_CHARGE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	public void tick() {
		if (!this.level().isClientSide() && target != null && target.isAlive() && this.tickCount < FOLLOWS) {
			Vec3 now = this.getDeltaMovement().normalize();
			Vec3 wanted = target.getBoundingBox().getCenter().subtract(this.position()).normalize();
			double off = Math.toDegrees(Math.acos(Math.clamp(now.dot(wanted), -1.0, 1.0)));
			if (off > 0.5 && off < 90.0) {
				this.setDeltaMovement(now.lerp(wanted, Math.min(1.0, BENDS / off)).normalize().scale(SPEED));
				this.needsSync = true;
			}
		}
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, this.getRandomX(0.4), this.getRandomY(), this.getRandomZ(0.4), 0.0, 0.0, 0.0);
		} else if (this.tickCount >= LASTS) {
			this.discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && hit.getEntity() instanceof LivingEntity e
				&& owner.strike(level, e, 1.0f, 0.2)) {
			SoulFire.wither(e, owner);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(), this.getZ(), 14, 0.2, 0.2, 0.2, 0.05);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.soul_orb.hit"), this.getSoundSource(), 1.0f, 1.0f);
			this.discard();
		}
	}
}
