package com.lastvillager.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Somebody or something in one of the clips. Times are seconds of the whole film, places are in the world. */
interface Role {
	/** Where it is, or null while it is not there. */
	Vec3 at(float t);

	/** Draws it, from where it is. */
	void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera);

	/** How wide the shadow is. */
	default float shadow() {
		return 0;
	}
}
