package com.delversrealm.dungeon;

import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.VoidTitan;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What those who fought the Void King before have left in the cavern: its shells break his eyes, and nothing else of him. */
public class VoidCannon extends ClockCannon {
	private static final int RELOADS = 30;

	public VoidCannon(EntityType<? extends VoidCannon> type, Level level) {
		super(type, level);
	}

	public static VoidCannon rise(ServerLevel level, Vec3 at, float yaw) {
		return put(new VoidCannon(ModEnemies.VOID_CANNON, level), level, at, yaw);
	}

	/** Whoever sits there cannot run; and nobody aims while he stares at everybody. */
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
		return this.level().getEntitiesOfClass(VoidTitan.class, this.getBoundingBox().inflate(sight())).stream().anyMatch(VoidTitan::isStaring) ? InteractionResult.PASS : super.interact(player, hand, at);
	}

	@Override
	public int reloads() {
		return RELOADS;
	}

	@Override
	protected String says() {
		return "dungeon.delversrealm.sealed.cannon";
	}

	@Override
	protected double sight() {
		return 95.0;
	}

	/** As far away as the open eye next to that line. */
	@Override
	protected double nearest(ServerLevel level, Vec3 eye, Vec3 looks, double away) {
		double best = Math.cos(Math.toRadians(5.0));
		for (VoidTitan titan : level.getEntitiesOfClass(VoidTitan.class, this.getBoundingBox().inflate(sight()))) {
			away = Math.min(away, titan.position().distanceTo(eye));
			for (int i : titan.openEyes()) {
				Vec3 way = titan.eye(i).subtract(eye);
				double straight = way.normalize().dot(looks);
				if (straight > best) {
					best = straight;
					away = way.length();
				}
			}
		}
		return away;
	}

	@Override
	protected void launch(ServerLevel level, ServerPlayer gunner, Vec3 mouth, Vec3 way) {
		VoidShell.shoot(level, gunner, mouth, way);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, mouth.x, mouth.y - 0.3, mouth.z, 20, 0.2, 0.2, 0.2, 0.2);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, mouth.x, mouth.y - 0.4, mouth.z, 6, 0.3, 0.1, 0.3, 0.02);
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0f, 0.8f);
		this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.4f);
	}
}
