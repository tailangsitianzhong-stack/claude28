package com.delversrealm.enemy;

import com.delversrealm.DelversRealm;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the callers of the mistwood send out: a slow ball of glowing mist that bursts and slows whoever stands near. */
public class MistOrb extends ThrowableItemProjectile {
	private static final float SPEED = 0.65f;
	private static final int LASTS = 45;
	private static final double RADIUS = 1.8;
	private static final int SLOWED = 60;

	public MistOrb(EntityType<? extends MistOrb> type, Level level) {
		super(type, level);
	}

	static MistOrb shoot(ServerLevel level, DungeonMonster owner, Vec3 from, LivingEntity target) {
		MistOrb orb = new MistOrb(ModEnemies.MIST_ORB, level);
		orb.setOwner(owner);
		ItemStack look = new ItemStack(Items.FIRE_CHARGE);
		look.set(DataComponents.ITEM_MODEL, DelversRealm.id("mist_orb"));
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
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && entity instanceof LivingEntity living && this.getOwner() instanceof DungeonMonster owner && owner.isFoe(living);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.CLOUD, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 0.0, 0.0, 0.0);
		} else if (this.isAlive() && this.tickCount >= LASTS) {
			burst((ServerLevel) this.level());
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			burst(level);
		}
	}

	private void burst(ServerLevel level) {
		if (this.getOwner() instanceof DungeonMonster owner) {
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(RADIUS), owner::isFoe)) {
				if (e.getBoundingBox().distanceToSqr(this.position()) <= RADIUS * RADIUS && e.hasLineOfSight(this) && owner.strike(level, e, 1.0f, 0.2)) {
					e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED, 1), owner);
				}
			}
		}
		level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(), 30, RADIUS * 0.4, RADIUS * 0.3, RADIUS * 0.4, 0.02);
		level.playSound(null, this.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), this.getSoundSource(), 0.5f, 0.8f);
		this.discard();
	}
}
