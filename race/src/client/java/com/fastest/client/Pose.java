package com.fastest.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How Steve holds themselves at one moment. All angles in degrees; forward is positive. */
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
	boolean rests;
	/** How much wind they leave behind. */
	float wind;
	/** For so many ticks one can still see it. */
	float windStays = 9;

	/** With wings on. */
	boolean wings;
	/** How wide the bands of the wind are, to be seen from afar. */
	float windWide = 1;
	/** What the feet throw up to both sides, how much and of which color. */
	float spray;
	int sprayColor = 0xffffff;

	/** As the game has them walk, with stiff arms and legs. */
	static Pose walks(Vec3 at, float legs, float brisk) {
		Pose pose = new Pose();
		pose.at = at;
		for (int side = 0; side < 2; side++) {
			float swing = Mth.cos(legs * 0.6662f + side * Mth.PI) * brisk;
			pose.hip[side] = -80 * swing;
			pose.shoulder[side] = 57 * swing;
			pose.out[side] = 3;
		}
		return pose;
	}

	/** As the game has them glide. */
	static Pose flies(Vec3 at, float t) {
		Pose pose = new Pose();
		pose.at = at.subtract(0, HIPS, 0);
		pose.lean = 80 + 2 * Mth.sin(t * 0.12f + 1);
		pose.headX = -48;
		for (int side = 0; side < 2; side++) {
			float swing = Mth.cos(t * 0.35f + side * Mth.PI);
			pose.hip[side] = 6 * swing;
			pose.shoulder[side] = -6 * swing;
			pose.out[side] = 8;
			pose.apart[side] = 3;
		}
		pose.wings = true;
		return pose;
	}

	/** Raises the right hand and waves it. */
	void waves(float much, float t) {
		shoulder[0] = Mth.lerp(much, shoulder[0], 150);
		elbow[0] = Mth.lerp(much, elbow[0], 20);
		out[0] = Mth.lerp(much, out[0], -16 + 17 * Mth.sin(t * 0.75f));
	}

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
		pose.rests = true;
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
		pose.rests = part > 0.6f ? to.rests : from.rests;
		pose.windStays = from.windStays;
		pose.windWide = from.windWide;
		pose.wind = Mth.lerp(part, from.wind, to.wind);
		return pose;
	}
}
