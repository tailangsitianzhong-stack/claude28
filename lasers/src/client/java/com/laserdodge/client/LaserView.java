package com.laserdodge.client;

import com.laserdodge.Beam;
import com.laserdodge.Square;
import com.laserdodge.Wave;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the beams, a white core in coloured light with a trail on the floor below, and the edge of the square. */
final class LaserView {
	/** Adds to what is behind it. */
	private static final RenderType LIGHT = RenderTypes.lightning();
	/** How far behind the middle it fades away, and how long it takes to grow at its start. */
	private static final double FADES = 4.5;
	private static final float GROWS = 6.0f;

	private LaserView() {}

	static void init() {
		LevelRenderEvents.COLLECT_SUBMITS.register(LaserView::draw);
	}

	private static void draw(LevelRenderContext context) {
		Square square = LaserDodgeClient.square;
		if (square == null || LaserDodgeClient.square() == null && LaserDodgeClient.WAVES.isEmpty()) {
			return;
		}
		float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 camera = context.levelState().cameraRenderState.pos;
		PoseStack poses = context.poseStack();
		poses.pushPose();
		poses.translate(-camera.x, -camera.y, -camera.z);
		context.submitNodeCollector().submitCustomGeometry(poses, LIGHT, (pose, buffer) -> {
			edge(pose, buffer, square);
			for (LaserDodgeClient.Coming coming : LaserDodgeClient.WAVES) {
				wave(pose, buffer, square, coming.wave, Math.max(0.0f, coming.age - 1 + partialTick)); // as the player, on the way to where the last tick put it
			}
		});
		poses.popPose();
	}

	private static void wave(PoseStack.Pose pose, VertexConsumer buffer, Square square, Wave wave, float age) {
		double ahead = wave.ahead(age);
		float shines = Mth.clamp(age / GROWS, 0.0f, 1.0f) * (float) Mth.clamp(1.0 - (-ahead - FADES) / 4.0, 0.0, 1.0);
		float flicker = 1.0f + 0.12f * Mth.sin(age * 2.1f);
		int colour = wave.kind().colour;
		for (Beam beam : wave.beams()) {
			Vec3 from = square.at(beam.x0(), beam.y0(), ahead);
			Vec3 to = square.at(beam.x1(), beam.y1(), ahead);
			bar(pose, buffer, from, to, Beam.RADIUS, colour(0xFFFFFF, shines));
			bar(pose, buffer, from, to, Beam.RADIUS * 1.7f * flicker, colour(colour, 0.85f * shines));
			bar(pose, buffer, from, to, Beam.RADIUS * 3.2f * flicker, colour(colour, 0.28f * shines));
			bar(pose, buffer, from, to, Beam.RADIUS * 5.5f * flicker, colour(colour, 0.10f * shines));
			// its light on the floor tells how far away it is
			double x0 = Math.min(beam.x0(), beam.x1()) - 0.12;
			double x1 = Math.max(beam.x0(), beam.x1()) + 0.12;
			floor(pose, buffer, square, x0, x1, ahead - 0.15, ahead + 0.15, colour(colour, 0.55f * shines), colour(colour, 0.55f * shines));
			floor(pose, buffer, square, x0, x1, ahead + 0.15, ahead + 1.6, colour(colour, 0.35f * shines), colour(colour, 0.0f));
		}
	}

	private static void edge(PoseStack.Pose pose, VertexConsumer buffer, Square square) {
		if (LaserDodgeClient.square() == null) {
			return;
		}
		double h = Square.HALF;
		int light = colour(0xD8E8FF, 0.7f);
		double w = 0.05;
		floor(pose, buffer, square, -h - w, h + w, h - w, h + w, light, light);
		floor(pose, buffer, square, -h - w, h + w, -h - w, -h + w, light, light);
		floor(pose, buffer, square, -h - w, -h + w, -h, h, light, light);
		floor(pose, buffer, square, h - w, h + w, -h, h, light, light);
	}

	private static int colour(int rgb, float alpha) {
		return Mth.clamp((int) (alpha * 255.0f), 0, 255) << 24 | rgb;
	}

	/** A strip on the floor, seen from above and below. */
	private static void floor(PoseStack.Pose pose, VertexConsumer buffer, Square square, double x0, double x1, double near, double far, int nearColour, int farColour) {
		double y = 0.03;
		quad(pose, buffer, square.at(x0, y, near), square.at(x1, y, near), square.at(x1, y, far), square.at(x0, y, far), nearColour, farColour);
	}

	/** A line with four sides and both ends. */
	private static void bar(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, float radius, int colour) {
		Vec3 along = to.subtract(from).normalize();
		Vec3 a = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize().scale(radius);
		Vec3 b = along.cross(a);
		Vec3[] corners = {a.add(b), b.subtract(a), a.add(b).scale(-1.0), a.subtract(b)};
		for (int i = 0; i < 4; i++) {
			Vec3 one = corners[i];
			Vec3 two = corners[(i + 1) % 4];
			quad(pose, buffer, from.add(one), from.add(two), to.add(two), to.add(one), colour, colour);
		}
		quad(pose, buffer, from.add(corners[0]), from.add(corners[1]), from.add(corners[2]), from.add(corners[3]), colour, colour);
		quad(pose, buffer, to.add(corners[0]), to.add(corners[1]), to.add(corners[2]), to.add(corners[3]), colour, colour);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int first, int second) {
		corner(pose, buffer, a, first);
		corner(pose, buffer, b, first);
		corner(pose, buffer, c, second);
		corner(pose, buffer, d, second);
	}

	private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int colour) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour);
	}
}
