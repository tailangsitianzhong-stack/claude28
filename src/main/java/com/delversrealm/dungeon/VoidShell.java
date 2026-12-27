package com.delversrealm.dungeon;

import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.VoidKing;
import com.delversrealm.enemy.VoidPart;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a {@link VoidCannon} fires: a white fire in a black ball, straight to where it was aimed. Its place is its middle. */
public class VoidShell extends Projectile {
	private static final double SPEED = 3.2;
	private static final int LASTS = 40;
	private static final float DAMAGE = 14.0f;

	public VoidShell(EntityType<? extends VoidShell> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	static void shoot(ServerLevel level, Player gunner, Vec3 from, Vec3 way) {
		VoidShell shell = new VoidShell(ModEnemies.VOID_SHELL, level);
		shell.setOwner(gunner);
		shell.snapTo(from);
		shell.setDeltaMovement(way.normalize().scale(SPEED));
		level.addFreshEntity(shell);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {}

	@Override
	public void tick() {
		super.tick();
		Vec3 from = this.position();
		Vec3 to = from.add(this.getDeltaMovement());
		if (this.level() instanceof ServerLevel level) {
			if (this.tickCount >= LASTS || hits(level, from, to)) {
				this.discard();
				return;
			}
		} else if (this.tickCount > 1) {
			this.level().addParticle(ParticleTypes.END_ROD, from.x, from.y, from.z, 0.0, 0.0, 0.0);
		}
		this.setPos(to);
	}

	private boolean hits(ServerLevel level, Vec3 from, Vec3 to) {
		HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		AABB swept = new AABB(from, end);
		LivingEntity gunner = this.getOwner() instanceof LivingEntity living ? living : null;
		for (VoidTitan titan : level.getEntitiesOfClass(VoidTitan.class, swept.inflate(50.0))) {
			if (titan.shot(level, from, end, gunner)) {
				burst(level, end);
				return true;
			}
		}
		for (DungeonMonster monster : level.getEntitiesOfClass(DungeonMonster.class, swept.inflate(1.0), m -> !(m instanceof VoidPart) && m.isPickable())) {
			if (monster.getBoundingBox().inflate(0.4).clip(from, end).isPresent()) {
				monster.hurtServer(level, this.damageSources().thrown(this, gunner), DAMAGE);
				burst(level, end);
				return true;
			}
		}
		if (wall.getType() != HitResult.Type.MISS) {
			burst(level, end);
			return true;
		}
		return false;
	}

	private static void burst(ServerLevel level, Vec3 at) {
		VoidKing.spray(level, ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.4, 0.4, 0.4, 0.0);
		VoidKing.spray(level, ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 40, 0.4, 0.4, 0.4, 0.4);
		level.playSound(null, at.x, at.y, at.z, ModSounds.get("monster.void_shell.burst"), SoundSource.PLAYERS, 3.0f, 1.0f);
	}

	/** It flies farther than the game would show something so small. */
	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}
}
