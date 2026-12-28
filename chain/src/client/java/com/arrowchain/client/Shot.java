package com.arrowchain.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What the camera sees, in the world. */
public record Shot(Vec3 eye, float yaw, float pitch, float fov) {
	static Shot of(Vec3 eye, Vec3 at, float fov) {
		Vec3 to = at.subtract(eye);
		return new Shot(eye, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))), fov);
	}

	Shot towards(Shot other, float part) {
		return new Shot(eye.lerp(other.eye, part), yaw + Mth.wrapDegrees(other.yaw - yaw) * part, Mth.lerp(part, pitch, other.pitch), Mth.lerp(part, fov, other.fov));
	}
}
