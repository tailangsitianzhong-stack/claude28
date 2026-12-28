package com.fastest.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Bands of air along the way Steve has come. They stay where they were made, spread and curl, and are gone after a moment. */
final class Wind {
	private static final int BANDS = 14;
	private static final int PARTS = 30;
	private final Vec3[][] lines = new Vec3[BANDS][PARTS + 1];
	private final float[][] strong = new float[BANDS][PARTS + 1];

	Wind(float now, float stays, Vec3 origin) {
		Vec3[] way = new Vec3[PARTS + 1];
		float[] wind = new float[PARTS + 1];
		for (int i = 0; i <= PARTS; i++) {
			Pose then = Scene.script().steve(Math.max(0, now - stays * i / PARTS));
			way[i] = then == null ? null : then.at.subtract(origin);
			wind[i] = then == null ? 0 : then.wind;
		}
		double far = 0;
		for (int i = 0; i <= PARTS; i++) {
			if (i > 0 && way[i] != null && way[i - 1] != null) {
				far += way[i].distanceTo(way[i - 1]);
			}
			Vec3 next = way[Math.max(0, i - 1)];
			Vec3 last = way[Math.min(PARTS, i + 1)];
			for (int band = 0; band < BANDS; band++) {
				if (way[i] == null || next == null || last == null) {
					continue;
				}
				Vec3 along = next.subtract(last);
				Vec3 side = along.horizontalDistanceSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : new Vec3(-along.z, 0, along.x).normalize();
				float part = (float) i / PARTS;
				float around = band * 2.399f;
				// where on them it comes from, and how it curls the further it is behind
				double high = 0.12 + 1.75 * ((band * 5) % BANDS) / BANDS;
				double wide = 0.34 * Mth.cos(around);
				double curl = 0.05 + 0.42 * part;
				double turn = far * 0.33 + around;
				lines[band][i] = way[i].add(side.scale(wide * (1 + part) + curl * Math.cos(turn))).add(0, high * (1 - 0.15 * part) + curl * 0.6 * Math.sin(turn), 0);
				float reach = 0.45f + 0.55f * ((band * 3) % BANDS) / BANDS;
				float left = Math.max(0, 1 - part / reach);
				strong[band][i] = wind[i] * left * Math.min(1, part * 9);
			}
		}
	}

	void draw(PoseStack.Pose pose, VertexConsumer buffer, Vec3 eye) {
		for (int band = 0; band < BANDS; band++) {
			boolean blue = band % 5 == 3; // a few in the color of his shirt
			for (int i = 0; i < PARTS; i++) {
				Vec3 a = lines[band][i];
				Vec3 b = lines[band][i + 1];
				if (a == null || b == null || strong[band][i] + strong[band][i + 1] <= 0) {
					continue;
				}
				Vec3 across = across(band, i, eye);
				Vec3 acrossNext = across(band, i + 1, eye);
				float width = band % 3 == 0 ? 0.07f : band % 3 == 1 ? 0.045f : 0.026f;
				quad(pose, buffer, a, b, across.scale(width * 2.3), acrossNext.scale(width * 2.3), blue ? 0x18b4c4 : 0xdcecf4, 0.20f * strong[band][i], 0.20f * strong[band][i + 1]);
				quad(pose, buffer, a, b, across.scale(width), acrossNext.scale(width), blue ? 0x9df0f4 : 0xffffff, 0.88f * strong[band][i], 0.88f * strong[band][i + 1]);
			}
		}
	}

	/** To the side of it, as the camera sees it. */
	private Vec3 across(int band, int i, Vec3 eye) {
		Vec3[] line = lines[band];
		Vec3 from = i > 0 && line[i - 1] != null ? line[i - 1] : line[i];
		Vec3 to = i < PARTS && line[i + 1] != null ? line[i + 1] : line[i];
		Vec3 across = to.subtract(from).cross(line[i].subtract(eye));
		return across.lengthSqr() < 1.0e-9 ? Vec3.ZERO : across.normalize();
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 across, Vec3 acrossNext, int color, float strong, float strongNext) {
		int first = (int) (255 * Mth.clamp(strong, 0, 1)) << 24 | color;
		int second = (int) (255 * Mth.clamp(strongNext, 0, 1)) << 24 | color;
		dot(pose, buffer, a.subtract(across), first);
		dot(pose, buffer, a.add(across), first);
		dot(pose, buffer, b.add(acrossNext), second);
		dot(pose, buffer, b.subtract(acrossNext), second);
	}

	private static void dot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int color) {
		buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
	}
}
