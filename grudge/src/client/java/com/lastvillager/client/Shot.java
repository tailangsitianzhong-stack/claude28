package com.lastvillager.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What the camera sees; roll to the right is positive. */
public record Shot(Vec3 eye, float yaw, float pitch, float roll, float fov) {
	static Shot of(Vec3 eye, Vec3 at, float roll, float fov) {
		return new Shot(eye, yaw(eye, at), pitch(eye, at), roll, fov);
	}

	static float yaw(Vec3 from, Vec3 at) {
		return (float) Math.toDegrees(Math.atan2(from.x - at.x, at.z - from.z));
	}

	static float pitch(Vec3 from, Vec3 at) {
		return (float) -Math.toDegrees(Math.atan2(at.y - from.y, Math.hypot(at.x - from.x, at.z - from.z)));
	}

	static float smooth(float from, float to, float t) {
		float part = Mth.clamp((t - from) / (to - from), 0, 1);
		return part * part * (3 - 2 * part);
	}
}
