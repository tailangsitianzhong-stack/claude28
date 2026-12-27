package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Pieces of coloured light, painted with tools/gen_judgment.py: they shine by themselves and are seen before a bright wall as well as in the dark. */
public final class LightQuads {
	public static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/monster/judgment_light.png"));
	/** The squares of the picture: one for each colour, then a white one. */
	private static final float SQUARES = 5.0f;
	private static final int WHITE = 4;

	private LightQuads() {}

	/** A square of the leaded glass, lying on the floor; {@code size} from its middle to its edge. */
	static void glass(PoseStack.Pose pose, VertexConsumer buffer, int hue, float x, float y, float z, float size, int colour) {
		float u0 = hue / SQUARES;
		float u1 = (hue + 1) / SQUARES;
		vertex(pose, buffer, x - size, y, z - size, colour, u0, 0.0f);
		vertex(pose, buffer, x - size, y, z + size, colour, u0, 1.0f);
		vertex(pose, buffer, x + size, y, z + size, colour, u1, 1.0f);
		vertex(pose, buffer, x + size, y, z - size, colour, u1, 0.0f);
	}

	/** Four corners of plain light, seen from both sides. */
	public static void light(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int near, int far) {
		white(pose, buffer, a, near);
		white(pose, buffer, b, far);
		white(pose, buffer, c, far);
		white(pose, buffer, d, near);
	}

	private static void white(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int colour) {
		vertex(pose, buffer, (float) at.x, (float) at.y, (float) at.z, colour, (WHITE + 0.5f) / SQUARES, 0.5f);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int colour, float u, float v) {
		buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0f, 1.0f, 0.0f);
	}

	/** A ring lying on the floor. */
	public static void ring(PoseStack.Pose pose, VertexConsumer buffer, Vec3 centre, double inner, double outer, int colour) {
		int pieces = 28;
		for (int i = 0; i < pieces; i++) {
			double one = Math.PI * 2.0 * i / pieces;
			double two = Math.PI * 2.0 * (i + 1) / pieces;
			Vec3 a = new Vec3(Math.cos(one), 0.0, Math.sin(one));
			Vec3 b = new Vec3(Math.cos(two), 0.0, Math.sin(two));
			light(pose, buffer, centre.add(a.scale(inner)), centre.add(b.scale(inner)), centre.add(b.scale(outer)), centre.add(a.scale(outer)), colour, colour);
		}
	}

	/** A beam with six sides from one point to another. */
	public static void beam(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, double radius, int colour, int colourAtEnd) {
		cone(pose, buffer, from, to, radius, radius, 6, colour, colourAtEnd);
	}

	/** One that gets wider on its way, with so many sides. */
	public static void cone(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, double radius, double radiusAtEnd, int sides, int colour, int colourAtEnd) {
		Vec3 along = to.subtract(from);
		if (along.lengthSqr() < 1.0E-4) {
			return;
		}
		along = along.normalize();
		Vec3 side = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
		Vec3 up = along.cross(side);
		for (int i = 0; i < sides; i++) {
			Vec3 a = spoke(side, up, 6.0 * i / sides);
			Vec3 b = spoke(side, up, 6.0 * (i + 1) / sides);
			// this way around: the outside is its front, and the back of anything is dark
			light(pose, buffer, from.add(b.scale(radius)), to.add(b.scale(radiusAtEnd)), to.add(a.scale(radiusAtEnd)), from.add(a.scale(radius)), colour, colourAtEnd);
		}
	}

	private static Vec3 spoke(Vec3 side, Vec3 up, double i) {
		double angle = Math.PI / 3.0 * i;
		return side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
	}

	/** That colour, so much of it to be seen, from 0 to 1. */
	public static int shade(int colour, float alpha) {
		return Math.clamp((int) (alpha * 255.0f), 0, 255) << 24 | colour & 0xFFFFFF;
	}
}
