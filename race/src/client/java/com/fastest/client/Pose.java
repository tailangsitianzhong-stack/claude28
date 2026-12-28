package com.fastest.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How Gale holds themselves at one moment. All angles in degrees; forward is positive. */
final class Pose {
	/** How high the hips are, around which all of them turns. */
	static final float HIPS = 0.72f;
	/** So far one gets with two steps, at full speed. */
	private static final double STRIDE = 7.5;

	/** Where the feet would be if they stood. */
	Vec3 at = Vec3.ZERO;
	float yaw;
	float lean;
	float roll;
	float twist;
	float headX;
	float headY;
	float headZ;
	/** Right, left. */
	final float[] shoulder = new float[2];
	final float[] out = new float[2];
	final float[] elbow = new float[2];
	final float[] hip = new float[2];
	final float[] apart = new float[2];
	final float[] knee = new float[2];
	/** 0 is over the eyes, 1 on the forehead. */
	float goggles;
	boolean rests;
	/** 0 hangs down, 1 is straight behind them; and how much and how fast it waves. */
	float stream;
	/** How far to one side of them the scarf is blown. */
	float aside;
	float waves = 1;
	float wavesFast = 1;
	/** How much wind they leave behind. */
	float wind;
	/** For so many ticks one can still see it. */
	float windStays = 9;

	/** Flat out, after so many blocks. */
	static Pose runs(Vec3 at, float yaw, double far) {
		Pose pose = new Pose();
		float step = (float) (far / STRIDE * Mth.TWO_PI);
		pose.yaw = yaw;
		pose.lean = 27 + 2 * Mth.cos(2 * step);
		pose.twist = 9 * Mth.sin(step);
		pose.headX = -21;
		pose.headY = -pose.twist;
		for (int side = 0; side < 2; side++) {
			float s = step + side * Mth.PI;
			float swing = Mth.sin(s);
			float forward = Mth.cos(s); // of the leg that is in the air
			pose.hip[side] = 34 + (swing > 0 ? 52 : 60) * swing;
			pose.knee[side] = 14 + 98 * Math.max(0, forward) * (0.65f + 0.35f * -swing) + 30 * Math.max(0, swing);
			pose.shoulder[side] = 12 - 62 * swing;
			pose.elbow[side] = 84 - 22 * swing;
			pose.out[side] = 9;
			pose.apart[side] = 1;
		}
		pose.at = at.add(0, 0.05 + 0.11 * Math.abs(Mth.cos(step)), 0); // off the ground between two steps
		pose.stream = 1;
		pose.wind = 1;
		return pose;
	}

	/** Done: nothing to do any more but to drift. */
	static Pose drifts(Vec3 at, float yaw, float t) {
		Pose pose = new Pose();
		float slow = Mth.sin(t * 0.055f);
		float slower = Mth.sin(t * 0.037f + 1);
		pose.at = at.add(0, 0.16 * slow, 0);
		pose.yaw = yaw + 3 * slower;
		pose.lean = -20 + 2.5f * slower;
		pose.roll = 7 + 2 * slow;
		pose.headX = -14 + 2 * slow;
		pose.headZ = 8;
		pose.shoulder[0] = 26 + 4 * slow;
		pose.shoulder[1] = -14 + 4 * slower;
		pose.out[0] = 52 + 3 * slower;
		pose.out[1] = 38 + 3 * slow;
		pose.elbow[0] = 24;
		pose.elbow[1] = 16;
		pose.hip[0] = 52 + 3 * slow; // one knee is drawn up
		pose.knee[0] = 72 + 3 * slower;
		pose.hip[1] = 6 + 3 * slower;
		pose.knee[1] = 22 + 3 * slow;
		pose.apart[0] = pose.apart[1] = 5;
		pose.goggles = 1;
		pose.rests = true;
		pose.stream = 1.5f;
		pose.aside = 62;
		pose.waves = 0.9f;
		pose.wavesFast = 0.13f;
		return pose;
	}

	/** On the way from one to the other. */
	static Pose between(Pose from, Pose to, float part) {
		if (part <= 0 || part >= 1) {
			return part <= 0 ? from : to;
		}
		Pose pose = new Pose();
		pose.at = from.at.lerp(to.at, part);
		pose.yaw = Mth.rotLerp(part, from.yaw, to.yaw);
		pose.lean = Mth.lerp(part, from.lean, to.lean);
		pose.roll = Mth.lerp(part, from.roll, to.roll);
		pose.twist = Mth.lerp(part, from.twist, to.twist);
		pose.headX = Mth.lerp(part, from.headX, to.headX);
		pose.headY = Mth.lerp(part, from.headY, to.headY);
		pose.headZ = Mth.lerp(part, from.headZ, to.headZ);
		float[][][] all = {{pose.shoulder, from.shoulder, to.shoulder}, {pose.out, from.out, to.out}, {pose.elbow, from.elbow, to.elbow},
				{pose.hip, from.hip, to.hip}, {pose.apart, from.apart, to.apart}, {pose.knee, from.knee, to.knee}};
		for (float[][] one : all) {
			for (int side = 0; side < 2; side++) {
				one[0][side] = Mth.lerp(part, one[1][side], one[2][side]);
			}
		}
		pose.goggles = Mth.lerp(part, from.goggles, to.goggles);
		pose.rests = part > 0.6f ? to.rests : from.rests;
		pose.stream = Mth.lerp(part, from.stream, to.stream);
		pose.aside = Mth.lerp(part, from.aside, to.aside);
		pose.windStays = from.windStays;
		pose.waves = Mth.lerp(part, from.waves, to.waves);
		pose.wavesFast = to.wavesFast;
		pose.wind = Mth.lerp(part, from.wind, to.wind);
		return pose;
	}
}
