package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Something across all of the picture, so far from the camera: darkness, before the camera has got used to it. Colors have alpha. */
record Veil(Clip clip, Function<Float, Float> far, Function<Float, Integer> color) implements Role {
	@Override
	public Vec3 at(float t) {
		if (color.apply(t) >>> 24 == 0) {
			return null;
		}
		Shot shot = clip.shot(t);
		return shot.eye().add(Vec3.directionFromRotation(shot.pitch(), shot.yaw()).scale(far.apply(t)));
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Shot shot = clip.shot(t);
		float yaw = shot.yaw() * Mth.DEG_TO_RAD;
		float size = far.apply(t) * 2;
		Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(size);
		Vec3 up = Vec3.directionFromRotation(shot.pitch() - 90, shot.yaw()).scale(size);
		int paint = color.apply(t);
		nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int i = 0; i < 4; i++) {
				Vec3 corner = right.scale(i == 0 || i == 3 ? -1 : 1).add(up.scale(i < 2 ? -1 : 1));
				buffer.addVertex(last, (float) corner.x, (float) corner.y, (float) corner.z).setColor(paint);
			}
		});
	}
}
