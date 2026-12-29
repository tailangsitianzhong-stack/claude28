package com.chaos.client;

import net.minecraft.util.Mth;

/** Slowly on, slowly off. */
public final class Shot {
	private Shot() {}

	public static float smooth(double from, double to, double t) {
		float part = (float) Mth.clamp((t - from) / (to - from), 0, 1);
		return part * part * (3 - 2 * part);
	}
}
