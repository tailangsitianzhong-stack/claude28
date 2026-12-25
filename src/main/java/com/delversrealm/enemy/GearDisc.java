package com.delversrealm.enemy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** One of the wheels on the back of the {@link ClockworkRegent}: it drops to the floor and rolls on until something stops it; whoever stands in its way is run over. */
public class GearDisc extends MonsterMissile {
	private static final double SPEED = 0.75;
	/** It reaches the floor so many ticks after it was thrown. */
	private static final int DROPS = 6;
	private static final int LASTS = 50;
	private static final double RADIUS = 0.5;

	private final Set<UUID> hit = new HashSet<>();
	private boolean broken;

	public GearDisc(EntityType<? extends GearDisc> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	/** @param up how high above the floor that is */
	static GearDisc roll(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 way, double up) {
		GearDisc disc = new GearDisc(ModEnemies.GEAR_DISC, level);
		disc.setOwner(owner);
		disc.snapTo(from);
		disc.setDeltaMovement(way.x * SPEED, -(up - RADIUS) / DROPS, way.z * SPEED);
		return disc;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.HEAVY_CORE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && !hit.contains(entity.getUUID());
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.isAlive()) {
			return;
		}
		if (this.tickCount == DROPS) {
			this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0)); // from now on it rolls
			this.playSound(SoundEvents.ANVIL_LAND, 0.5f, 1.2f);
		}
		if (this.level().isClientSide()) {
			if (this.tickCount > DROPS) {
				this.level().addParticle(ParticleTypes.CRIT, this.getX(), this.getY() - RADIUS + 0.1, this.getZ(), 0.0, 0.1, 0.0);
			}
		} else if (broken || this.tickCount >= LASTS) {
			shatter();
		}
	}

	private void shatter() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 20, 0.3, 0.3, 0.3, 0.3);
			level.playSound(null, this.blockPosition(), SoundEvents.COPPER_BREAK, this.getSoundSource(), 1.5f, 0.7f);
			this.discard();
		}
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		if (this.level() instanceof ServerLevel level && this.getOwner() instanceof DungeonMonster owner && result.getEntity() instanceof LivingEntity e && hit.add(e.getUUID())) {
			owner.strike(level, e, 0.9f, 0.9);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (result.getDirection() != Direction.UP) {
			broken = true;
		}
	}
}
