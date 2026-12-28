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
		switch (wave.kind()) {
			case SPIN -> spin(pose, buffer, square, wave, age);
			case BIG -> big(pose, buffer, square, wave, age);
			default -> across(pose, buffer, square, wave, age);
		}
	}

	private static void across(PoseStack.Pose pose, VertexConsumer buffer, Square square, Wave wave, float age) {
		double ahead = wave.ahead(age);
		float shines = Mth.clamp(age / GROWS, 0.0f, 1.0f) * (float) Mth.clamp(1.0 - (-ahead - (LaserDodgeClient.mode.sketch() ? 1.5 : FADES)) / 4.0, 0.0, 1.0);
		boolean net = wave.kind() == Wave.Kind.NET || wave.kind() == Wave.Kind.LAST;
		for (int i = 0; i < wave.beams().size(); i++) {
			Beam beam = wave.beams().get(i);
			// the frame of the hole is green
			int colour = net && i < 3 ? 0x40FF60 : wave.kind().colour;
			beam(pose, buffer, square.at(beam.x0(), beam.y0(), ahead), square.at(beam.x1(), beam.y1(), ahead), colour, shines, age, !net || i < 3);
			if (net && beam.y0() > 0.0f) {
				continue;
			}
			// its light on the floor tells how far away it is
			double x0 = Math.min(beam.x0(), beam.x1()) - 0.12;
			double x1 = Math.max(beam.x0(), beam.x1()) + 0.12;
			floor(pose, buffer, square, x0, x1, ahead - 0.15, ahead + 0.15, colour(colour, 0.55f * shines), colour(colour, 0.55f * shines));
			floor(pose, buffer, square, x0, x1, ahead + 0.15, ahead + 1.6, colour(colour, 0.35f * shines), colour(colour, 0.0f));
		}
	}

	private static void spin(PoseStack.Pose pose, VertexConsumer buffer, Square square, Wave wave, float age) {
		float turns = wave.warn() + 360.0f / wave.speed();
		float shines = (float) Mth.clamp(age / GROWS, 0.0, 1.0) * Mth.clamp(1.0f - (age - turns) / 4.0f, 0.0f, 1.0f);
		if (age < wave.warn()) {
			shines *= 0.55f + 0.45f * Mth.sin(age * 1.3f); // blinks until it starts
		}
		Beam arm = wave.arm(age);
		Vec3 from = square.at(arm.x0(), Wave.KNEE, arm.y0());
		Vec3 to = square.at(arm.x1(), Wave.KNEE, arm.y1());
		beam(pose, buffer, from, to, wave.kind().colour, shines, age, true);
		bar(pose, buffer, square.at(0.0, 0.0, Wave.PIVOT), square.at(0.0, Wave.KNEE + 0.25, Wave.PIVOT), 0.18f, colour(wave.kind().colour, 0.8f * shines));
		floor(pose, buffer, square.at(arm.x0(), 0.03, arm.y0()), square.at(arm.x1(), 0.03, arm.y1()), 0.25, colour(wave.kind().colour, 0.45f * shines));
	}

	private static void big(PoseStack.Pose pose, VertexConsumer buffer, Square square, Wave wave, float age) {
		double x = wave.from();
		double lane = Wave.LANE;
		int colour = wave.kind().colour;
		if (age < wave.warn()) {
			// blinks faster the nearer it is
			float nearer = age / wave.warn();
			float shines = 0.18f + 0.22f * nearer + 0.18f * Mth.sin(age * (0.6f + nearer));
			floor(pose, buffer, square, x - lane, x + lane, -Square.HALF, Wave.STARTS, colour(colour, shines), colour(colour, shines * 0.4f));
			for (double side : new double[] {x - lane, x + lane}) {
				bar(pose, buffer, square.at(side, 0.05, -Square.HALF), square.at(side, 0.05, Wave.STARTS), 0.04f, colour(colour, 0.9f));
			}
			return;
		}
		float shines = Mth.clamp(1.0f - (age - wave.warn() - Wave.FIRES) / 6.0f, 0.0f, 1.0f);
		float grown = Mth.clamp((age - wave.warn()) / 2.0f, 0.2f, 1.0f);
		Vec3 from = square.at(x, 1.3, Wave.STARTS);
		Vec3 to = square.at(x, 1.3, -Square.HALF);
		float flicker = 1.0f + 0.08f * Mth.sin(age * 3.0f);
		bar(pose, buffer, from, to, 0.45f * grown * flicker, colour(0xFFFFFF, 0.85f * shines));
		bar(pose, buffer, from, to, 0.8f * grown * flicker, colour(colour, 0.5f * shines));
		bar(pose, buffer, from, to, (float) lane * grown * flicker, colour(colour, 0.22f * shines));
		floor(pose, buffer, square, x - lane, x + lane, -Square.HALF, Wave.STARTS, colour(colour, 0.6f * shines), colour(colour, 0.6f * shines));
	}

	/** A white core in coloured light. */
	private static void beam(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, int colour, float shines, float age, boolean wide) {
		float flicker = 1.0f + 0.12f * Mth.sin(age * 2.1f);
		// the bars of a net stand close together and would be one white wall
		bar(pose, buffer, from, to, Beam.RADIUS * (wide ? 1.0f : 0.5f), colour(0xFFFFFF, (wide ? 1.0f : 0.45f) * shines));
		bar(pose, buffer, from, to, Beam.RADIUS * 1.7f * flicker, colour(colour, (wide ? 0.85f : 0.6f) * shines));
		bar(pose, buffer, from, to, Beam.RADIUS * 3.2f * flicker, colour(colour, (wide ? 0.28f : 0.14f) * shines));
		if (wide) {
			bar(pose, buffer, from, to, Beam.RADIUS * 5.5f * flicker, colour(colour, 0.10f * shines));
		}
	}

	/** A strip on the floor along any line. */
	private static void floor(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, double width, int colour) {
		Vec3 along = to.subtract(from).normalize();
		Vec3 side = new Vec3(-along.z, 0.0, along.x).scale(width / 2.0);
		quad(pose, buffer, from.add(side), from.subtract(side), to.subtract(side), to.add(side), colour, colour);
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
