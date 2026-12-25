package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
	/** The sound of its rolling takes a little longer than that, so that one goes over into the next. */
	private static final int ROLL = 8;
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
			this.playSound(ModSounds.get("monster.gear_disc.land"), 1.0f, 1.0f);
		}
		if (this.level().isClientSide()) {
			if (this.tickCount > DROPS) {
				this.level().addParticle(ParticleTypes.CRIT, this.getX(), this.getY() - RADIUS + 0.1, this.getZ(), 0.0, 0.1, 0.0);
			}
		} else if (broken || this.tickCount >= LASTS) {
			shatter();
		} else if (this.tickCount >= DROPS && (this.tickCount - DROPS) % ROLL == 0) {
			this.playSound(ModSounds.get("monster.gear_disc.roll"), 1.0f, 1.0f);
		}
	}

	private void shatter() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 20, 0.3, 0.3, 0.3, 0.3);
			level.playSound(null, this.blockPosition(), ModSounds.get("monster.gear_disc.break"), this.getSoundSource(), 1.2f, 1.0f);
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
