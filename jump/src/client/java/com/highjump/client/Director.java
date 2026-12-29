package com.highjump.client;

import java.util.function.Function;

/** Where the camera is, as long as somebody films; otherwise it is the player's own. */
public final class Director {
	/** From the part of the tick to what is seen then. */
	public static volatile Function<Float, Shot> shots;

	private Director() {}

	public static Shot shot(float partialTick) {
		var now = shots;
		return now == null ? null : now.apply(partialTick);
	}
}
