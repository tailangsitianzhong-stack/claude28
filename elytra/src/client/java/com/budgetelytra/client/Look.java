package com.budgetelytra.client;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How somebody holds themselves at one moment. All angles in degrees. */
final class Look {
	enum Wings {
		NONE, ELYTRA, STEVE
	}

	/** The point around which all of them turns, and how high that is over their feet. */
	Vec3 at = Vec3.ZERO;
	float high;
	float yaw;
	/** Forward: 90 is face down, -90 on the back. Then around their own length. */
	float lean;
	float twist;
	/** To the side, like a picture that hangs askew. */
	float roll;
	/** Forward, sideways and around itself; arms and legs outwards. */
	float headX;
	float headY;
	float headZ;
	float armsX;
	float armsX2;
	float armsOut;
	float legsX;
	float legsX2;
	float legsOut;
	/** 1 is a body, near 0 a sheet of paper; and how much larger or smaller they are across and along. */
	float thick = 1;
	float wide = 1;
	float tall = 1;
	/** Nobody, just the wings. */
	boolean body = true;
	/** The camera is in it. */
	boolean headless;
	boolean shocked;
	Wings wings = Wings.NONE;
	/** 0 is folded, 1 as wide as they go. */
	float open;
	/** How far they beat backwards. */
	float beat;
	/** The head between the wings: how far it is up, and around. */
	float neck;
	/** 0 is where it was, 1 between the shoulders. */
	float sits;
	/** 1 is over a shoulder, to see what is in front. */
	float peeks;
	float neckY;

	Look at(Vec3 at, float high) {
		this.at = at;
		this.high = high;
		return this;
	}

	Look turn(float yaw, float lean, float twist) {
		this.yaw = yaw;
		this.lean = lean;
		this.twist = twist;
		return this;
	}

	/** Arms and legs as one walks, after so many blocks and that briskly. */
	Look walks(double far, float much) {
		float swing = Mth.cos((float) far * 2.66f) * much;
		armsX = -46 * swing;
		armsX2 = 46 * swing;
		legsX = 50 * swing;
		legsX2 = -50 * swing;
		return this;
	}

	/** Arms and legs away from them. */
	Look spreads(float arms, float legs) {
		armsOut = arms;
		legsOut = legs;
		return this;
	}

	Look flat(float thick, float wide, float tall) {
		this.thick = thick;
		this.wide = wide;
		this.tall = tall;
		return this;
	}
}
