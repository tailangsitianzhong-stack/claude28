package com.delversrealm.item;

import com.delversrealm.companion.CompanionEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Whom the weapons of the realms strike, the same for all of their blows and techniques. */
public final class Targets {
	private Targets() {}

	/** Everybody but the player, its mount and companions (anybody's). Other players only where the rules allow it. */
	public static boolean mayHit(Player player, LivingEntity entity) {
		return entity.isAlive() && entity.isAttackable() && !entity.isSpectator() && !(entity instanceof CompanionEntity) && !(entity instanceof ArmorStand)
				&& entity.getRootVehicle() != player.getRootVehicle() && !(entity instanceof Player other && !player.canHarmPlayer(other));
	}

	/** The nearest of those within range under the crosshair or, the farther away the more, next to it; null if there is none in sight. */
	public static LivingEntity aimedAt(Player player, double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0f).scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
				.getLocation();
		LivingEntity best = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 2.0), e -> mayHit(player, e))) {
			var box = entity.getBoundingBox().inflate(0.25 + 0.03 * entity.distanceTo(player));
			double distance = box.contains(eye) ? 0.0 : box.clip(eye, end).map(hit -> hit.distanceToSqr(eye)).orElse(Double.MAX_VALUE);
			if (distance < nearest && player.hasLineOfSight(entity)) {
				nearest = distance;
				best = entity;
			}
		}
		return best;
	}
}
