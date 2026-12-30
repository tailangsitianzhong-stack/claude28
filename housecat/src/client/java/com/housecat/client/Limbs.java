package com.housecat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntFunction;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Draws bodies and limbs that bend and grow as slices of the game's own boxes. All in pixels: x to the left, y up, z ahead. */
final class Limbs {
	private final PoseStack poses;
	private final SubmitNodeCollector nodes;
	private final RenderType type;
	private final int light;

	Limbs(PoseStack poses, SubmitNodeCollector nodes, RenderType type, int light) {
		this.poses = poses;
		this.nodes = nodes;
		this.type = type;
		this.light = light;
	}

	static Vector3f v(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z);
	}

	/** Something of the game's; its foot points down that way, and its front is where front is. */
	void part(ModelPart part, Vector3f at, Vector3f down, Vector3f front, double wide, double high, double deep) {
		Vector3f y = new Vector3f(down).normalize();
		Vector3f z = new Vector3f(front).negate();
		z.sub(new Vector3f(y).mul(z.dot(y)));
		if (z.lengthSquared() < 1e-6f) {
			z.set(0, 0, 1).sub(new Vector3f(y).mul(y.z));
		}
		z.normalize();
		Vector3f x = new Vector3f(y).cross(z);
		poses.pushPose();
		poses.translate(at.x / 16, at.y / 16, at.z / 16);
		poses.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, z)));
		poses.scale((float) wide, (float) high, (float) deep);
		nodes.submitModelPart(part, poses, type, light, OverlayTexture.NO_OVERLAY, null);
		poses.popPose();
	}

	/** So far along a way of straight pieces, 0 to 1. */
	private static Vector3f along(Vector3f[] way, float[] far, double part) {
		float s = (float) Math.clamp(part, 0, 1) * far[far.length - 1];
		int i = 1;
		while (i < far.length - 1 && far[i] < s) {
			i++;
		}
		float wide = far[i] - far[i - 1];
		return new Vector3f(way[i - 1]).lerp(way[i], wide < 1e-5f ? 0 : (s - far[i - 1]) / wide);
	}

	/** Slices, each so high in pixels, from the beginning of a way to its end; the front turns from the one to the other. */
	void tube(Vector3f[] way, Vector3f front, Vector3f front1, int many, double high, IntFunction<ModelPart> slice, DoubleUnaryOperator wide) {
		float[] far = new float[way.length];
		for (int i = 1; i < way.length; i++) {
			far[i] = far[i - 1] + way[i].distance(way[i - 1]);
		}
		for (int i = 0; i < many; i++) {
			Vector3f a = along(way, far, i / (double) many);
			Vector3f b = along(way, far, (i + 1) / (double) many);
			Vector3f down = new Vector3f(b).sub(a);
			double long_ = down.length();
			if (long_ < 1e-4) {
				continue;
			}
			double u = (i + 0.5) / many;
			double much = wide.applyAsDouble(u);
			// a little more than there is room for, or one sees through where it bends
			// and one not in the plane of the next
			much *= i % 2 == 0 ? 1.004 : 0.996;
			part(slice.apply(i), new Vector3f(a).sub(new Vector3f(down).mul(i == 0 ? 0 : 0.12f)), down, new Vector3f(front).lerp(front1, (float) u), much, long_ / high * (i == 0 || i == many - 1 ? 1.12 : 1.24), much);
		}
	}

	/** Where the knee or the elbow is between two points, if both bones are that long; it points to where the hint does. */
	static Vector3f joint(Vector3f from, Vector3f to, double bone, Vector3f hint) {
		Vector3f way = new Vector3f(to).sub(from);
		float half = way.length() / 2;
		Vector3f out = new Vector3f(hint).sub(new Vector3f(way).mul(hint.dot(way) / Math.max(way.lengthSquared(), 1e-5f)));
		float high = (float) Math.sqrt(Math.max(0, bone * bone - half * half));
		if (out.lengthSquared() > 1e-6f) {
			out.normalize(high);
		}
		return new Vector3f(from).add(to).mul(0.5f).add(out);
	}

	/** A bow from one point to another that sets out and arrives in those directions. */
	static Vector3f[] bow(Vector3f from, Vector3f out, Vector3f to, Vector3f in, int many) {
		float long_ = from.distance(to);
		Vector3f[] way = new Vector3f[many + 1];
		for (int i = 0; i <= many; i++) {
			float s = i / (float) many;
			float s2 = s * s;
			float s3 = s2 * s;
			way[i] = new Vector3f(from).mul(2 * s3 - 3 * s2 + 1).add(new Vector3f(out).mul((s3 - 2 * s2 + s) * long_)).add(new Vector3f(to).mul(3 * s2 - 2 * s3)).add(new Vector3f(in).mul((s3 - s2) * long_));
		}
		return way;
	}
}
