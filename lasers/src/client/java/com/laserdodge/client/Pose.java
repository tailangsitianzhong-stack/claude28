package com.laserdodge.client;

import net.minecraft.util.Mth;

/** Where Steve and each of his parts are: numbers only, so that one pose can go over into another. */
final class Pose {
	static final int HEAD = 0, BODY = 1, RIGHT_ARM = 2, LEFT_ARM = 3, RIGHT_LEG = 4, LEFT_LEG = 5;
	/** Of a part: from its usual place, in pixels, x to his left, y down, z backwards; and how it is turned. */
	static final int X = 0, Y = 1, Z = 2, TURN_X = 3, TURN_Y = 4, TURN_Z = 5;
	/** A part's joint, and from there its middle. */
	private static final float[][] JOINT = {{0, 0}, {0, 0}, {-5, 2}, {5, 2}, {-1.9f, 12}, {1.9f, 12}};
	private static final float[][] MIDDLE = {{0, -4}, {0, 6}, {-1, 4}, {1, 4}, {0, 6}, {0, 6}};
	/** A pixel in blocks. */
	static final float PIXEL = 0.9375f / 16.0f;

	/** Of the whole: up and to the right in blocks, turned to the right in degrees, and how wide and tall. */
	float up, right, turned, wide = 1.0f, tall = 1.0f, deep = 1.0f;
	private final float[] parts = new float[36];

	float get(int part, int what) {
		return parts[part * 6 + what];
	}

	Pose set(int part, int what, float value) {
		parts[part * 6 + what] = value;
		return this;
	}

	Pose add(int part, int what, float value) {
		parts[part * 6 + what] += value;
		return this;
	}

	/** Puts the middle of a part there, in blocks from the middle between his feet, as seen from behind. */
	Pose put(int part, float right, float up, float share) {
		add(part, X, share * (-right / PIXEL - JOINT[part][0] - MIDDLE[part][0]));
		return add(part, Y, share * (24.0f - up / PIXEL - JOINT[part][1] - MIDDLE[part][1]));
	}

	Pose size(float size) {
		wide = tall = deep = size;
		return this;
	}

	Pose towards(Pose other, float part) {
		if (part <= 0.0f) {
			return this;
		}
		Pose pose = new Pose();
		pose.up = Mth.lerp(part, up, other.up);
		pose.right = Mth.lerp(part, right, other.right);
		pose.turned = Mth.lerp(part, turned, other.turned);
		pose.wide = Mth.lerp(part, wide, other.wide);
		pose.tall = Mth.lerp(part, tall, other.tall);
		pose.deep = Mth.lerp(part, deep, other.deep);
		for (int i = 0; i < parts.length; i++) {
			pose.parts[i] = Mth.lerp(part, parts[i], other.parts[i]);
		}
		return pose;
	}
}
