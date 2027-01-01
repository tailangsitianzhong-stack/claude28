package com.oilfilm;

import net.minecraft.world.phys.Vec3;

/** A camera; lens: how much it sees from top to bottom, in degrees. */
public record Eye(Vec3 at, float yaw, float pitch, float roll, float lens) {
	/** Looked through instead of the player's own eyes. */
	public static volatile Eye now;
	/** How much his own eyes see from top to bottom; NaN: as the game wants. */
	public static volatile double zoom = Double.NaN;

	static Eye look(Vec3 at, Vec3 to, double roll, double lens) {
		Vec3 way = to.subtract(at);
		return new Eye(at, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), (float) roll, (float) lens);
	}
}
