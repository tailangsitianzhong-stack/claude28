package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Joints, kerbs and shadows on the ground, thinner than a block could be: x, z, x, z, color with alpha. */
record Lines(Vec3 from, double[][] lines) implements Role {
	@Override
	public Vec3 at(float t) {
		return from;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> {
			float y = 0.004f;
			for (double[] line : lines) {
				int color = (int) (long) line[4];
				y += 0.0006f;
				buffer.addVertex(last, (float) line[0], y, (float) line[1]).setColor(color);
				buffer.addVertex(last, (float) line[0], y, (float) line[3]).setColor(color);
				buffer.addVertex(last, (float) line[2], y, (float) line[3]).setColor(color);
				buffer.addVertex(last, (float) line[2], y, (float) line[1]).setColor(color);
			}
		});
	}
}
