package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Plain colours without light or fog, for {@code RenderTypes.debugQuads()}. */
final class Paint {
	private Paint() {}

	static int color(double r, double g, double b, double a) {
		return part(a) << 24 | part(r) << 16 | part(g) << 8 | part(b);
	}

	private static int part(double v) {
		return (int) (255 * Mth.clamp(v, 0, 1));
	}

	static int mix(int a, int b, double part) {
		int out = 0;
		for (int k = 24; k >= 0; k -= 8) {
			out = out << 8 | (int) Mth.lerp(Mth.clamp(part, 0, 1), a >>> k & 255, b >>> k & 255);
		}
		return out;
	}

	/** Of hot things: 1 is white, 0 is black, by way of yellow, orange and red. */
	static int heat(double hot, double alpha) {
		return color(hot * 2.6, hot * 2.1 - 0.45, hot * 2.2 - 1.15, alpha);
	}

	static void dot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int color) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
	}

	static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
		dot(pose, buffer, a, color);
		dot(pose, buffer, b, color);
		dot(pose, buffer, c, color);
		dot(pose, buffer, d, color);
	}

	/** A cube with sides that can be told from each other. */
	static void cube(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, double size, int color) {
		box(pose, buffer, at.subtract(size / 2, size / 2, size / 2), at.add(size / 2, size / 2, size / 2), color, 0.12);
	}

	static void box(PoseStack.Pose pose, VertexConsumer buffer, Vec3 p, Vec3 q, int color, double shade) {
		int black = color & 0xff000000;
		int side = mix(color, black, shade);
		int front = mix(color, black, shade * 2);
		int under = mix(color, black, shade * 3);
		Vec3 a = p;
		Vec3 b = new Vec3(q.x, p.y, p.z);
		Vec3 c = new Vec3(q.x, p.y, q.z);
		Vec3 d = new Vec3(p.x, p.y, q.z);
		Vec3 e = new Vec3(p.x, q.y, p.z);
		Vec3 f = new Vec3(q.x, q.y, p.z);
		Vec3 g = q;
		Vec3 h = new Vec3(p.x, q.y, q.z);
		quad(pose, buffer, e, h, g, f, color);
		quad(pose, buffer, a, b, c, d, under);
		quad(pose, buffer, a, e, f, b, side);
		quad(pose, buffer, d, c, g, h, side);
		quad(pose, buffer, a, d, h, e, front);
		quad(pose, buffer, b, f, g, c, front);
	}

	/** A line with a width, always seen flat; it fades to its end. */
	static void line(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, double wide, int color, int fades) {
		Vec3 side = to.subtract(from).cross(from.add(to));
		if (side.lengthSqr() < 1e-9) {
			return;
		}
		side = side.normalize().scale(wide / 2);
		dot(pose, buffer, from.add(side), color);
		dot(pose, buffer, from.subtract(side), color);
		dot(pose, buffer, to.subtract(side), fades);
		dot(pose, buffer, to.add(side), fades);
	}
}
