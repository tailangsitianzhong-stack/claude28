package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The place of the skeleton: the dark that swallows whoever is near, and the red sky there is inside. */
public final class Domain {
	private static final int AROUND = 48;
	private static final int UP = 24;

	private Domain() {}

	/** Grows out of the skeleton until all is inside it. */
	public static Prop dark(Vec3 middle, float from, float lasts, double wide) {
		return (poses, nodes, eye, seconds) -> {
			float part = Math.clamp((seconds - from) / lasts, 0, 1);
			if (part <= 0) {
				return;
			}
			// never past the eye: so close before it, it is all there is to be seen
			double r = Math.min(eye.distanceTo(middle) - 0.12, wide * (0.05 * Math.sin(Math.min(1, part * 5) * Math.PI / 2) + 0.95 * part * part * part));
			Vec3 at = middle.subtract(eye);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> ball(buffer, pose, (turned, up) -> {
				Vec3 out = way(turned, up);
				Vec3 place = at.add(out.scale(r));
				double rim = 1 - Math.abs(out.dot(place.normalize()));
				double wave = 0.75 + 0.25 * Math.sin(turned * 9 + up * 14 + seconds * 20);
				float red = (float) Math.pow(rim, 2.2) * (float) wave;
				return new Dot(place, color(0.02f + 0.95f * red, 0.01f + 0.10f * red, 0.03f + 0.07f * red));
			}));
		};
	}

	/** All round, so that nothing of the world is seen: black above, burning where it meets the floor. */
	public static Prop sky(Vec3 middle, double wide) {
		return (poses, nodes, eye, seconds) -> {
			Vec3 at = middle.subtract(eye);
			nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> ball(buffer, pose, (turned, up) -> {
				double high = Math.sin(up);
				float glow = (float) Math.exp(-Math.max(0, high + 0.05 + 0.05 * Math.sin(turned * 5 + seconds * 0.8) + 0.03 * Math.sin(turned * 13 - seconds)) * 4.2);
				float cloud = (float) Math.max(0, Math.sin(turned * 3 + high * 9 + seconds * 0.25) * Math.sin(turned * 7 - high * 6)) * 0.13f;
				float red = glow * 0.85f + cloud + 0.035f;
				return new Dot(at.add(way(turned, up).scale(wide)), color(red, glow * glow * 0.22f + cloud * 0.08f, glow * 0.05f + cloud * 0.2f + 0.02f));
			}));
		};
	}

	private record Dot(Vec3 at, int color) {}

	private interface Paint {
		Dot at(double turned, double up);
	}

	private static Vec3 way(double turned, double up) {
		return new Vec3(Math.cos(turned) * Math.cos(up), Math.sin(up), Math.sin(turned) * Math.cos(up));
	}

	private static int color(float r, float g, float b) {
		return 0xff000000 | (int) (255 * Mth.clamp(r, 0, 1)) << 16 | (int) (255 * Mth.clamp(g, 0, 1)) << 8 | (int) (255 * Mth.clamp(b, 0, 1));
	}

	private static void ball(VertexConsumer buffer, PoseStack.Pose pose, Paint paint) {
		for (int i = 0; i < AROUND; i++) {
			for (int j = 0; j < UP; j++) {
				for (int[] corner : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
					Dot dot = paint.at((i + corner[0]) * Math.PI * 2 / AROUND, ((j + corner[1]) / (double) UP - 0.5) * Math.PI);
					buffer.addVertex(pose, (float) dot.at.x, (float) dot.at.y, (float) dot.at.z).setColor(dot.color);
				}
			}
		}
	}
}
