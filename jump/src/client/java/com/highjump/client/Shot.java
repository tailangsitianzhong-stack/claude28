package com.highjump.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What the camera sees. */
public record Shot(Vec3 eye, float yaw, float pitch, float fov) {
	public static Shot of(Vec3 eye, Vec3 at, float fov) {
		Vec3 way = at.subtract(eye);
		return new Shot(eye, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), fov);
	}

	public static float smooth(double from, double to, double t) {
		float part = (float) Mth.clamp((t - from) / (to - from), 0, 1);
		return part * part * (3 - 2 * part);
	}
}
