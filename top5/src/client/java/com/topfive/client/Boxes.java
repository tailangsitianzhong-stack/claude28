package com.topfive.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.TopFive;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Things made of colored boxes, in sixteenths of a block, with the coarse grain that everything in the game has. */
final class Boxes {
	private static final Identifier GRAIN = TopFive.id("made/grain");
	private static final int WIDE = 128;
	/** For each side its four corners: which end of x, y and z. */
	private static final int[][][] SIDES = {{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}}, {{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}}, {{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}},
			{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}}, {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}}, {{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}}};
	private static final float[][] OUT = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

	private record Side(Vector3f[] corners, float[] uv, Vector3f out, int color, boolean shines) {}

	private final List<Side> sides = new ArrayList<>();
	private Matrix4f turned = new Matrix4f();
	private boolean shines;
	private boolean leafy;

	static void make() {
		NativeImage made = new NativeImage(WIDE, WIDE, false);
		Random random = new Random(11);
		for (int x = 0; x < WIDE; x++) {
			for (int y = 0; y < WIDE; y++) {
				int n = 228 + random.nextInt(28);
				made.setPixel(x, y, 0xff000000 | n << 16 | n << 8 | n);
			}
		}
		Minecraft.getInstance().getTextureManager().register(GRAIN, new DynamicTexture(GRAIN::toString, made));
	}

	/** What comes next is turned and moved like this. */
	Boxes turned(Matrix4f how) {
		turned = how;
		return this;
	}

	/** What comes next is as bright in the dark. */
	Boxes shining(boolean shines) {
		this.shines = shines;
		return this;
	}

	/** What comes next is light all around, as plants are in the game. */
	Boxes leafy() {
		leafy = true;
		return this;
	}

	Boxes box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
		float[][] ends = {{(float) x0, (float) y0, (float) z0}, {(float) x1, (float) y1, (float) z1}};
		int off = sides.size() * 5;
		for (int i = 0; i < 6; i++) {
			Vector3f[] corners = new Vector3f[4];
			float[] uv = new float[8];
			int across = i < 4 ? 0 : 2;
			int up = i < 2 ? 2 : 1;
			for (int k = 0; k < 4; k++) {
				int[] which = SIDES[i][k];
				float[] at = {ends[which[0]][0], ends[which[1]][1], ends[which[2]][2]};
				corners[k] = turned.transformPosition(new Vector3f(at[0], at[1], at[2])).div(16);
				uv[2 * k] = (at[across] - ends[0][across] + off % 60) / WIDE;
				uv[2 * k + 1] = (at[up] - ends[0][up] + off * 7 % 60) / WIDE;
			}
			sides.add(new Side(corners, uv, shines || leafy ? new Vector3f(0, 1, 0) : turned.transformDirection(new Vector3f(OUT[i])).normalize(), 0xff000000 | color, shines));
		}
		return this;
	}

	/** A piece of a bell around y, with eight sides, open above and below: how high and how wide on both ends. */
	Boxes bell(double y0, double w0, double y1, double w1, int color) {
		for (int i = 0; i < 8; i++) {
			Vector3f[] corners = new Vector3f[4];
			for (int k = 0; k < 4; k++) {
				double around = (i + (k == 1 || k == 2 ? 0 : 1)) * Math.PI / 4;
				double w = k < 2 ? w0 : w1;
				corners[k] = turned.transformPosition(new Vector3f((float) (Math.sin(around) * w), (float) (k < 2 ? y0 : y1), (float) (Math.cos(around) * w))).div(16);
			}
			float part = 0.86f + 0.14f * (float) Math.cos(i * Math.PI / 4);
			int tint = (int) ((color >> 16 & 255) * part) << 16 | (int) ((color >> 8 & 255) * part) << 8 | (int) ((color & 255) * part);
			sides.add(new Side(corners, new float[] {0, 0, 5f / WIDE, 0, 5f / WIDE, 3f / WIDE, 0, 3f / WIDE}, new Vector3f(0, 1, 0), 0xff000000 | tint, shines));
		}
		return this;
	}

	void draw(PoseStack poses, SubmitNodeCollector nodes, int light) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(GRAIN), (last, buffer) -> {
			for (Side side : sides) {
				for (int k = 0; k < 4; k++) {
					Vector3f at = side.corners[k];
					buffer.addVertex(last, at.x, at.y, at.z).setColor(side.color).setUv(side.uv[2 * k], side.uv[2 * k + 1]).setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(side.shines ? 0xf000f0 : light).setNormal(last, side.out.x, side.out.y, side.out.z);
				}
			}
		});
	}
}
