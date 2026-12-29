package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.TopFive;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** White smoke made of squares that rise, as thick everywhere as the video has it: see tools/smoke.py. It hangs in front of a camera that looks north. */
final class Smoke implements Role {
	private static final int WIDE = 13;
	private static final int HIGH = 20;
	private static final int FIRST = 918;
	private static final int EACH = 6;
	private static final int MANY = 1500;
	private final Vec3 middle;
	private final float height;
	private final float width;
	private final float[][] puffs = new float[MANY][];
	private List<String> thick;

	/** Around a place, and as high and wide as the picture is there. */
	Smoke(Vec3 middle, float height, float width) {
		this.middle = middle;
		this.height = height;
		this.width = width;
		Random random = new Random(9);
		for (int i = 0; i < MANY; i++) { // where, how far off, how large, how fast it rises
			puffs[i] = new float[] {random.nextFloat() * 1.1f - 0.05f, random.nextFloat() * 1.1f, 0.6f * random.nextFloat() - 0.3f, 0.07f + 0.08f * random.nextFloat(), 0.002f + 0.004f * random.nextFloat()};
		}
	}

	@Override
	public Vec3 at(float t) {
		return t * Cards.FPS < 1034 ? middle : null;
	}

	private float one(int when, int x, int y) {
		if (when >= thick.size()) {
			return 0;
		}
		return Character.digit(thick.get(Math.max(when, 0)).charAt(Mth.clamp(y, 0, HIGH - 1) * WIDE + Mth.clamp(x, 0, WIDE - 1)), 16) / 15f;
	}

	/** Between the numbers of the table. */
	private float thick(float f, float x, float y) {
		float when = (f - FIRST) / EACH;
		x = x * WIDE - 0.5f;
		y = y * HIGH - 0.5f;
		int k = Mth.floor(when);
		int i = Mth.floor(x);
		int j = Mth.floor(y);
		float now = 0;
		for (int n = 0; n < 8; n++) {
			float part = (n & 1) == 0 ? 1 - (when - k) : when - k;
			part *= (n & 2) == 0 ? 1 - (x - i) : x - i;
			part *= (n & 4) == 0 ? 1 - (y - j) : y - j;
			now += part * one(k + (n & 1), i + (n >> 1 & 1), j + (n >> 2));
		}
		return now;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		if (thick == null) {
			try (InputStream in = Minecraft.getInstance().getResourceManager().open(TopFive.id("made/smoke.txt"))) {
				thick = new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().toList();
			} catch (IOException e) {
				throw new IllegalStateException("no smoke", e);
			}
		}
		float f = t * Cards.FPS;
		nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (last, buffer) -> {
			for (int i = 0; i < MANY; i++) {
				float[] puff = puffs[i];
				float down = 1.05f - Mth.positiveModulo(puff[1] + puff[4] * (f - FIRST), 1.1f);
				float now = thick(f, puff[0], down);
				if (now < 0.03f) {
					continue;
				}
				// so many of them are over each other that few of it are enough
				int alpha = (int) (255 * (1 - (float) Math.pow(1 - Math.min(now, 0.995f), 1 / 18f)));
				int shade = 232 + i % 24;
				int color = alpha << 24 | shade << 16 | shade << 8 | shade;
				float size = puff[3] * height * (0.6f + 0.4f * now) / 2;
				float x = (puff[0] - 0.5f) * width;
				float y = (0.5f - down) * height;
				buffer.addVertex(last, x - size, y - size, puff[2]).setColor(color);
				buffer.addVertex(last, x + size, y - size, puff[2]).setColor(color);
				buffer.addVertex(last, x + size, y + size, puff[2]).setColor(color);
				buffer.addVertex(last, x - size, y + size, puff[2]).setColor(color);
			}
		});
	}
}
