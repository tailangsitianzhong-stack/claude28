package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** Something that only stands there, turned to a side. */
record Thing(Boxes boxes, Function<Float, Vec3> where, float yaw, float size) implements Role {
	@Override
	public Vec3 at(float t) {
		return where.apply(t);
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		poses.pushPose();
		poses.mulPose(Axis.YP.rotationDegrees(-yaw));
		poses.scale(size, size, size);
		boxes.draw(poses, nodes, light);
		poses.popPose();
	}
}
