package com.fastest.client;

import com.fastest.Terrain;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Gale alone, to look at: past the camera, towards it, once very slowly, and at rest. */
final class Script {
	static final int END = 260;
	private static final int FRONT = 45;
	private static final int SLOW = 80;
	private static final int REST = 160;
	private static final double SPEED = 2.4;
	private static final double SLOWLY = 0.16;
	private static final Vec3 HIGH = new Vec3(190.5, 118, 0.5);

	private static double far(float t) {
		return Math.min(t, SLOW) * SPEED + Math.max(0, t - SLOW) * SLOWLY;
	}

	Pose gale(float t) {
		if (t >= REST) {
			return Pose.drifts(HIGH, -58, t);
		}
		double x = 20 + far(t);
		Pose pose = Pose.runs(new Vec3(x, Terrain.floor(x, 0.5, 70), 0.5), -90, far(t));
		if (t > SLOW) {
			pose.wavesFast = 0.35f;
			pose.windStays = 9 + 1.0f * (t - SLOW);
		}
		return pose;
	}

	Shot shot(float t) {
		if (t >= REST) {
			float part = (t - REST) / (END - REST);
			Vec3 eye = HIGH.add(Mth.lerp(part, 2.6, 3.6), Mth.lerp(part, 0.6, 1.3), Mth.lerp(part, 1.2, 2.6));
			return Shot.of(eye, HIGH.add(0, 1.0, 0), 50);
		}
		double x = 20 + far(t);
		if (t < FRONT) {
			return Shot.of(new Vec3(x + 2.5 - t * 0.05, 69, 6.6), new Vec3(x - 0.9, 67.9, 0.5), 55);
		}
		if (t < SLOW) {
			return Shot.of(new Vec3(x + 4.6, 67.7, 2.3), new Vec3(x - 0.4, 67.9, 0.4), 60);
		}
		float part = (t - SLOW) / (REST - SLOW);
		double around = Mth.lerp(part, 0.5, 2.0);
		return Shot.of(new Vec3(x + 3.7 * Math.cos(around), 68.1, 0.5 + 3.7 * Math.sin(around)), new Vec3(x, 67.9, 0.5), 55);
	}
}
