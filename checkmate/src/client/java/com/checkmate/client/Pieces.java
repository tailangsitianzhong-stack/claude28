package com.checkmate.client;

import com.checkmate.Checkmate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** What the chessmen and their table look like: all of it boxes. */
final class Pieces {
	private static final Identifier SKIN = Checkmate.id("textures/entity/chess.png");
	private static final float SHEET = 128;
	/** Where on the sheet each stuff is. */
	private static final int[] IVORY = {0, 64};
	private static final int[] EBONY = {24, 64};
	private static final int[] GOLD = {48, 64};
	private static final int OWN = 0;
	private static final int OTHER = 1;
	private static final int GILT = 2;

	/** Middle, foot, middle; how wide, high and deep; of its own colour, the other one or gold. A square is 8 wide, forward is z. */
	private static final Map<Character, float[][]> SHAPES = Map.of(
			'p', new float[][] {{0, 0, 0, 5.4f, 1.5f, 5.4f, OWN}, {0, 1.5f, 0, 3.6f, 1, 3.6f, OWN}, {0, 2.5f, 0, 2.2f, 2.5f, 2.2f, OWN}, {0, 5, 0, 3.8f, 3.6f, 3.8f, OWN}},
			'r', new float[][] {{0, 0, 0, 6, 1.5f, 6, OWN}, {0, 1.5f, 0, 4.2f, 5.5f, 4.2f, OWN}, {0, 7, 0, 5.6f, 2, 5.6f, OWN},
					{-1.9f, 9, -1.9f, 1.8f, 1.6f, 1.8f, OWN}, {1.9f, 9, -1.9f, 1.8f, 1.6f, 1.8f, OWN}, {-1.9f, 9, 1.9f, 1.8f, 1.6f, 1.8f, OWN}, {1.9f, 9, 1.9f, 1.8f, 1.6f, 1.8f, OWN}},
			'n', new float[][] {{0, 0, 0, 6, 1.5f, 6, OWN}, {0, 1.5f, -0.4f, 3.4f, 2, 4.4f, OWN}, {0, 3.5f, -0.8f, 2.8f, 5, 3.2f, OWN}, {0, 7, 0.6f, 3, 3.4f, 4.4f, OWN}, {0, 6.8f, 3.4f, 2.6f, 2.4f, 2.4f, OWN},
					{-0.9f, 10.4f, -0.8f, 0.9f, 1.6f, 0.9f, OWN}, {0.9f, 10.4f, -0.8f, 0.9f, 1.6f, 0.9f, OWN}, {0, 3.5f, -2.8f, 1.2f, 7, 1, GILT}, {0, 8.8f, 1.4f, 3.3f, 0.8f, 0.8f, OTHER}},
			'b', new float[][] {{0, 0, 0, 6, 1.5f, 6, OWN}, {0, 1.5f, 0, 4, 1.2f, 4, OWN}, {0, 2.7f, 0, 2.4f, 4.3f, 2.4f, OWN}, {0, 7, 0, 4, 3.4f, 4, OWN}, {0, 10.4f, 0, 2.4f, 1.4f, 2.4f, OWN}, {0, 11.8f, 0, 1.2f, 1.2f, 1.2f, GILT},
					{1.2f, 8.2f, 0, 0.7f, 2.3f, 4.2f, OTHER}},
			'q', new float[][] {{0, 0, 0, 6.6f, 1.6f, 6.6f, OWN}, {0, 1.6f, 0, 4.8f, 1.2f, 4.8f, OWN}, {0, 2.8f, 0, 2.8f, 6.2f, 2.8f, OWN}, {0, 9, 0, 4.6f, 1.2f, 4.6f, GILT}, {0, 10.2f, 0, 5.6f, 1.6f, 5.6f, OWN},
					{-2.2f, 11.8f, -2.2f, 1.2f, 1.8f, 1.2f, OWN}, {2.2f, 11.8f, -2.2f, 1.2f, 1.8f, 1.2f, OWN}, {-2.2f, 11.8f, 2.2f, 1.2f, 1.8f, 1.2f, OWN}, {2.2f, 11.8f, 2.2f, 1.2f, 1.8f, 1.2f, OWN},
					{0, 11.8f, 0, 2.2f, 2.4f, 2.2f, GILT}},
			'k', new float[][] {{0, 0, 0, 6.8f, 1.6f, 6.8f, OWN}, {0, 1.6f, 0, 5, 1.2f, 5, OWN}, {0, 2.8f, 0, 3.4f, 7, 3.4f, OWN}, {0, 9.8f, 0, 5, 1.2f, 5, GILT}, {0, 11, 0, 5.8f, 2, 5.8f, OWN}, {0, 13, 0, 3.4f, 1, 3.4f, OWN},
					{0, 14, 0, 1.2f, 4, 1.2f, GILT}, {0, 15.4f, 0, 3.6f, 1.2f, 1.2f, GILT}});

	private Pieces() {}

	/** One face, against the clock as seen from outside. */
	private static void face(PoseStack.Pose pose, VertexConsumer to, int light, int color, float[] a, float[] b, float[] c, float[] d, float u, float v, float wide, float high, float nx, float ny, float nz) {
		float[][] corners = {a, b, c, d};
		float[] us = {u, u, u + wide, u + wide};
		float[] vs = {v, v + high, v + high, v};
		for (int i = 0; i < 4; i++) {
			to.addVertex(pose, corners[i][0], corners[i][1], corners[i][2]).setColor(color).setUv(us[i] / SHEET, vs[i] / SHEET).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		}
	}

	/** A box from the middle of its foot; its texels begin at that place of the sheet, and there are that many to a block. */
	private static void box(PoseStack.Pose pose, VertexConsumer to, int light, float x, float y, float z, float wide, float high, float deep, float u, float v, float fine) {
		float x0 = x - wide / 2;
		float x1 = x + wide / 2;
		float y1 = y + high;
		float z0 = z - deep / 2;
		float z1 = z + deep / 2;
		float w = wide * fine;
		float h = high * fine;
		float d = deep * fine;
		face(pose, to, light, -1, new float[] {x0, y1, z0}, new float[] {x0, y1, z1}, new float[] {x1, y1, z1}, new float[] {x1, y1, z0}, u, v, w, d, 0, 1, 0);
		face(pose, to, light, -1, new float[] {x0, y, z1}, new float[] {x0, y, z0}, new float[] {x1, y, z0}, new float[] {x1, y, z1}, u, v, w, d, 0, -1, 0);
		face(pose, to, light, -1, new float[] {x0, y1, z1}, new float[] {x0, y, z1}, new float[] {x1, y, z1}, new float[] {x1, y1, z1}, u, v, w, h, 0, 0, 1);
		face(pose, to, light, -1, new float[] {x1, y1, z0}, new float[] {x1, y, z0}, new float[] {x0, y, z0}, new float[] {x0, y1, z0}, u, v, w, h, 0, 0, -1);
		face(pose, to, light, -1, new float[] {x1, y1, z1}, new float[] {x1, y, z1}, new float[] {x1, y, z0}, new float[] {x1, y1, z0}, u, v, d, h, 1, 0, 0);
		face(pose, to, light, -1, new float[] {x0, y1, z0}, new float[] {x0, y, z0}, new float[] {x0, y, z1}, new float[] {x0, y1, z1}, u, v, d, h, -1, 0, 0);
	}

	/** From its foot; it looks to z. */
	static void draw(char kind, boolean black, PoseStack poses, SubmitNodeCollector nodes, int light) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(SKIN), (pose, to) -> {
			int i = kind;
			for (float[] one : SHAPES.get(kind)) {
				int[] of = one[6] == GILT ? GOLD : one[6] == OWN == black ? EBONY : IVORY;
				box(pose, to, light, one[0] / 32, one[1] / 32, one[2] / 32, one[3] / 32, one[4] / 32, one[5] / 32, of[0] + (i * 5) % 13, of[1] + (i++ * 7) % 13, 32);
			}
		});
	}

	/** The dark it makes where it stands; less and wider the higher it is. */
	static void shade(float high, PoseStack poses, SubmitNodeCollector nodes, int light) {
		float wide = 0.13f + high * 0.12f;
		int color = (int) (Math.max(0, 0.42 - high * 0.5) * 255) << 24;
		nodes.submitCustomGeometry(poses, RenderTypes.entityTranslucent(SKIN), (pose, to) -> face(pose, to, light, color, new float[] {-wide, 0, -wide}, new float[] {-wide, 0, wide}, new float[] {wide, 0, wide}, new float[] {wide, 0, -wide}, 50, 70, 1, 1, 0, 1, 0));
	}

	/** The top of the board is at 0. */
	static void table(double high, PoseStack poses, SubmitNodeCollector nodes, int light) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(SKIN), (pose, to) -> {
			float ground = (float) -high;
			box(pose, to, light, 0, -0.0625f, 0, 2.25f, 0.0625f, 2.25f, 56, 0, 16);
			box(pose, to, light, 0, -0.1875f, 0, 2.375f, 0.125f, 3.25f, 0, 0, 16);
			box(pose, to, light, 0, ground + 0.125f, 0, 0.375f, (float) high - 0.3125f, 0.375f, 8, 8, 16);
			box(pose, to, light, 0, ground, 0, 0.875f, 0.125f, 0.875f, 20, 4, 16);
		});
	}
}
