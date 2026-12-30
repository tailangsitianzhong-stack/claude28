package com.overbuilt.client;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;

/** The plan of a robot, seen from the front, drawn in white on blue. */
final class Blueprint {
	private static final Map<Rig, Int2IntOpenHashMap> DRAWN = new HashMap<>();

	private Blueprint() {}

	private static int key(int x, int y) {
		return x + 512 << 12 | y;
	}

	/** How far in front it is at each place. */
	private static Int2IntOpenHashMap front(Rig rig) {
		return DRAWN.computeIfAbsent(rig, key -> {
			Int2IntOpenHashMap front = new Int2IntOpenHashMap();
			front.defaultReturnValue(-99);
			for (Rig.Part part : rig.parts.values()) {
				for (long at : part.grid.cells.keySet()) {
					int place = key(-BlockPos.getX(at), BlockPos.getY(at));
					front.put(place, Math.max(front.get(place), BlockPos.getZ(at)));
				}
			}
			return front;
		});
	}

	private static float back(float u) {
		u = Math.clamp(u, 0, 1) - 1;
		return 1 + 2.7f * u * u * u + 1.7f * u * u;
	}

	/** Comes up at 0 and is gone after so long; high is how many blocks, mark is what is stamped onto it. */
	static void draw(GuiGraphicsExtractor graphics, Rig rig, float t, float lasts, int high, String label, String mark) {
		if (t < 0 || t > lasts) {
			return;
		}
		float comes = back(t / 0.16f);
		float goes = Math.clamp((t - lasts + 0.12f) / 0.12f, 0, 1);
		int screen = Math.min(graphics.guiWidth(), graphics.guiHeight());
		float size = screen * 0.86f / 220;
		graphics.nextStratum();
		var pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(graphics.guiWidth() / 2f, graphics.guiHeight() * 0.47f + graphics.guiHeight() * (1 - comes + goes * goes * 1.1f));
		pose.rotate((float) Math.toRadians(-3 + 14 * (1 - comes) - 10 * goes));
		pose.scale(size, size);
		graphics.fill(-97, -107, 103, 113, 0x50000000);
		graphics.fill(-100, -110, 100, 110, 0xfff2f5fa);
		graphics.fill(-97, -107, 97, 107, 0xff1f56a5);
		for (int i = -90; i <= 90; i += 10) {
			graphics.fill(i, -107, i + 1, 107, 0x24ffffff);
			graphics.fill(-97, i, 97, i + 1, 0x24ffffff);
		}
		Int2IntOpenHashMap front = front(rig);
		int cell = 10;
		float small = 176f / (cell * (high + 3));
		pose.pushMatrix();
		pose.translate(-8, 92);
		pose.scale(small, small);
		int line = Math.max(1, Math.round(1.1f / small));
		int drawn = (int) (high * 1.3f * Math.clamp((t - 0.1f) / Math.min(0.3f, lasts * 0.5f), 0, 1));
		for (var one : front.int2IntEntrySet()) {
			int x = (one.getIntKey() >> 12) - 512;
			int y = one.getIntKey() & 4095;
			if (y > drawn) {
				continue;
			}
			int left = x * cell - cell / 2;
			int top = -(y + 1) * cell;
			graphics.fill(left, top, left + cell, top + cell, 0x3cffffff);
			int deep = one.getIntValue();
			if (Math.abs(front.get(key(x - 1, y)) - deep) > 0) {
				graphics.fill(left, top, left + line, top + cell, 0xffffffff);
			}
			if (!front.containsKey(key(x + 1, y))) {
				graphics.fill(left + cell - line, top, left + cell, top + cell, 0xffffffff);
			}
			if (Math.abs(front.get(key(x, y + 1)) - deep) > 0) {
				graphics.fill(left, top, left + cell, top + line, 0xffffffff);
			}
			if (!front.containsKey(key(x, y - 1))) {
				graphics.fill(left, top + cell - line, left + cell, top + cell, 0xffffffff);
			}
		}
		pose.popMatrix();
		// how high it will be
		graphics.fill(80, -84, 81, 92, 0xffffffff);
		for (int i = 0; i < 5; i++) {
			graphics.fill(80 - i, -84 + i, 81 + i, -83 + i, 0xffffffff);
			graphics.fill(80 - i, 91 - i, 81 + i, 92 - i, 0xffffffff);
		}
		var font = Minecraft.getInstance().font;
		pose.pushMatrix();
		pose.translate(80, -101);
		pose.scale(1.6f, 1.6f);
		graphics.text(font, label, -font.width(label) / 2, 0, 0xffffffff, false);
		pose.popMatrix();
		float stamp = t - 0.36f;
		if (mark != null && stamp > 0) {
			float full = Math.min(5, 84f / font.width(mark));
			float big = full * (1 + 1.6f * (float) Math.exp(-stamp * 24));
			pose.pushMatrix();
			pose.translate(-92 + font.width(mark) * full / 2, -76);
			pose.rotate(-0.24f);
			pose.scale(big, big);
			graphics.text(font, mark, -font.width(mark) / 2, -4, 0xffff4a3d, false);
			pose.popMatrix();
		}
		pose.popMatrix();
	}
}
