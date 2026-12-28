package com.fastest.client;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/** How something that is not a person is turned over, around its middle. */
public record Tumble(float yaw, float over, float roll, float middle) {
	public static final RenderStateDataKey<Tumble> KEY = RenderStateDataKey.create(() -> "fastest:tumble");
}
