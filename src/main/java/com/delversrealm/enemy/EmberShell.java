package com.delversrealm.enemy;

import com.delversrealm.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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

/** The burning shell of the siege beast. It bursts where it lands and hurts around it; no block is harmed. */
public class EmberShell extends ThrowableItemProjectile {
	public static final double RADIUS = 2.5;

	public EmberShell(EntityType<? extends EmberShell> type, Level level) {
		super(type, level);
	}

	/** A shell that leaves {@code from} on the arc which brings it down at {@code at}. */
	static EmberShell lob(ServerLevel level, DungeonMonster owner, Vec3 from, Vec3 at) {
		EmberShell shell = new EmberShell(ModEnemies.EMBER_SHELL, level);
		shell.setOwner(owner);
		shell.setItem(new ItemStack(Items.FIRE_CHARGE));
		shell.snapTo(from.x, from.y, from.z);
		Vec3 way = at.subtract(from);
		int ticks = (int) Math.clamp(Math.round(way.horizontalDistance() * 1.4), 10, 26);
		// each tick a thrown thing first falls by g, then keeps 0.99 of its speed
		double reach = 99.0 * (1.0 - Math.pow(0.99, ticks));
		double up = (way.y + shell.getGravity() * 99.0 * (ticks - reach)) / reach;
		shell.setDeltaMovement(way.x / reach, up, way.z / reach);
		return shell;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIRE_CHARGE;
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && entity instanceof LivingEntity living && this.getOwner() instanceof DungeonMonster owner
				&& owner.isFoe(living);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.2, this.getZ(), 0.0, 0.0, 0.0);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 here = hit.getLocation();
		if (this.getOwner() instanceof DungeonMonster owner && owner.isAlive()) {
			owner.foesAround(level, here, RADIUS).forEach(e -> {
				if (owner.strike(level, e, 1.0f, 0.5)) {
					e.igniteForSeconds(2);
				}
			});
		}
		level.sendParticles(ParticleTypes.EXPLOSION, here.x, here.y + 0.3, here.z, 4, 0.8, 0.2, 0.8, 0.0);
		level.sendParticles(ParticleTypes.LAVA, here.x, here.y + 0.3, here.z, 16, 0.8, 0.1, 0.8, 0.0);
		level.playSound(null, this.blockPosition(), ModSounds.get("monster.ember_shell.hit"), this.getSoundSource(), 1.0f, 1.0f);
		this.discard();
	}
}
