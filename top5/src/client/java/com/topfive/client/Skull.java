package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

/** The head of a skeleton, large as the picture, in nine pieces that part from each other. */
record Skull(Clip clip) implements Role {
	private static final int LIGHT = 0xf000f0;
	/** Each from where to where in the head: across, up, and toward its back; then where it goes to: across, up, toward the camera. */
	private static final float[][] PIECES = {{0, 5, 0, 8, 8, 8, 0, 5.2f, 1.6f}, // the top
			{0, 2, 3, 2, 5, 8, -9.5f, 0.6f, 1}, {6, 2, 3, 8, 5, 8, 9.5f, 0.6f, 1}, // both temples
			{2, 2, 5, 6, 5, 8, 0, 1, -4}, // the back
			{0, 3, 0, 3, 5, 3, -0.9f, 0.5f, 1.2f}, {5, 3, 0, 8, 5, 3, 0.9f, 0.5f, 1.2f}, {3, 3, 0, 5, 5, 3, 0, 1.6f, 1.4f}, // around the eyes, and the nose
			{0, 2, 0, 8, 3, 3, 0, -0.4f, 1.4f}, // the upper teeth
			{0, 0, 0, 8, 2, 8, 0, -5.6f, 1.2f}}; // the jaw

	private static final float[][] WHOLE = {{0, 0, 0, 8, 8, 8, 0, 0, 0}};

	@Override
	public Vec3 at(float t) {
		float f = t * Cards.FPS;
		return f < 1482 ? null : clip.shot(t).eye();
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		Shot shot = clip.shot(t);
		float open = Stroll.opens(t * Cards.FPS);
		float part = open * open * 0.35f + open * 0.65f;
		Vec3 at = Stroll.before(shot, 0, 0.045, 1.7);
		float unit = 1.7f * 0.933f * 0.47f / 8; // of which the head is eight high
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.mulPose(Axis.YP.rotationDegrees(-shot.yaw()));
		poses.mulPose(Axis.XP.rotationDegrees(shot.pitch()));
		poses.mulPose(Axis.ZP.rotationDegrees(shot.roll()));
		poses.mulPose(Axis.YP.rotationDegrees(-7)); // now the camera looks along z, and x is to its left
		poses.scale(-unit, unit, unit);
		for (float[] piece : open == 0 ? WHOLE : PIECES) {
			poses.pushPose();
			poses.translate(piece[6] * part, piece[7] * part, -piece[8] * part);
			piece(poses, nodes, piece);
			poses.popPose();
		}
		poses.popPose();
	}

	private static void piece(PoseStack poses, SubmitNodeCollector nodes, float[] p) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Bones.WHITE.skin), (last, buffer) -> {
			float x0 = p[0];
			float y0 = p[1];
			float z0 = p[2];
			float x1 = p[3];
			float y1 = p[4];
			float z1 = p[5];
			// what was outside has its picture, what was inside is only bone
			side(last, buffer, new float[] {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0}, z0 == 0, new float[] {8 + x0, 16 - y0, 8 + x1, 16 - y1}, 0.98f);
			side(last, buffer, new float[] {x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1}, z1 == 8, new float[] {32 - x1, 16 - y0, 32 - x0, 16 - y1}, 0.6f);
			side(last, buffer, new float[] {x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1}, x0 == 0, new float[] {8 - z1, 16 - y0, 8 - z0, 16 - y1}, 0.72f);
			side(last, buffer, new float[] {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0}, x1 == 8, new float[] {16 + z0, 16 - y0, 16 + z1, 16 - y1}, 0.72f);
			side(last, buffer, new float[] {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}, y1 == 8, new float[] {8 + x0, 8 - z0, 8 + x1, 8 - z1}, 1);
			side(last, buffer, new float[] {x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0}, false, null, 0.5f);
		});
	}

	private static void side(PoseStack.Pose last, com.mojang.blaze3d.vertex.VertexConsumer buffer, float[] at, boolean outside, float[] uv, float bright) {
		int shade = Math.round(255 * (outside ? bright : bright * 0.8f));
		for (int k = 0; k < 4; k++) {
			float u = outside ? k == 0 || k == 3 ? uv[0] : uv[2] : 10 + (k == 0 || k == 3 ? 0 : 3);
			float v = outside ? k < 2 ? uv[1] : uv[3] : 2 + (k < 2 ? 0 : 3);
			// in the middle of the head is where it is held
			buffer.addVertex(last, at[3 * k] - 4, at[3 * k + 1] - 4, at[3 * k + 2] - 4).setColor(shade, shade, shade, 255).setUv(u / 64, v / 64).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(last, 0, 1, 0);
		}
	}
}
