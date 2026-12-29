package com.topfive.client;

import com.topfive.TopFive;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** White words on cyan, and all the ways in which one card makes way for the next. Everything is counted in pictures, thirty to the second. */
final class Cards {
	static final float FPS = 29.97f;
	private static final int WIDE = 1280;
	private static final int HIGH = 720;
	private static final int CYAN = 0xff00ffff;
	/** The rows of the card that have words in them. */
	private static final int TOP = 280;
	private static final int ROWS = 200;

	private enum Words {
		HELLO_GUYS, TODAY_WE_HAVE_A_LIST_OF, TOP_5_SKELETON, NUMBER_5, SKELETON_ATTACK, NUMBER_4, SKELETON_FLY, NUMBER_3, NUMBER_2, SKELETON_DANCE, HONORABLE_MENTION, NUMBER_1, SKELETON;

		private final Identifier large = TopFive.id("textures/card/" + name().toLowerCase(Locale.ROOT) + ".png");
		private final Identifier small = TopFive.id("textures/card/" + name().toLowerCase(Locale.ROOT) + "_small.png");
	}

	private static final Keys HELLO_GROWS = Keys.line(20, 1, 21, 1.0046, 22, 1.009, 23, 1.018, 24, 1.032, 25, 1.05, 26, 1.07, 27, 1.1, 28, 1.14, 29, 1.19, 30, 1.258, 31, 1.349, 32, 1.47, 33, 1.68, 34, 2.4, 35, 3.22, 36, 4);
	private static final Keys TODAY_COMES = Keys.line(33, 0.3, 34, 0.42, 35, 0.58, 36, 0.68, 37, 0.74, 38, 0.8, 39, 0.84, 40, 0.88, 41, 0.91, 42, 0.93, 43, 0.95, 44, 0.967, 45, 0.98, 46, 0.988, 47, 0.994, 48, 1);
	private static final Keys TODAY_FOR_HELLO = Keys.line(32, 0, 33, 0.03, 34, 0.14, 35, 0.72, 36, 1);
	private static final Keys HELLO_GOES = Keys.line(32, 1, 33, 0.8, 34, 0.42, 35, 0.16, 36, 0);
	private static final Keys TODAY_GROWS = Keys.line(58, 1, 59, 1.003, 60, 1.014, 61, 1.03, 62, 1.054, 63, 1.084, 64, 1.115, 65, 1.155, 66, 1.2, 67, 1.255, 68, 1.32, 69, 1.385, 70, 1.455, 71, 1.53, 72, 1.61, 73, 1.7, 74, 1.8, 75, 1.9, 76, 2, 77, 2.1, 78, 2.2, 79, 2.3);
	private static final Keys TOP_SHRINKS = Keys.line(66, 2.4, 67, 2.3, 68, 2.2, 69, 2.1, 70, 2, 71, 1.9, 72, 1.79, 73, 1.69, 74, 1.6, 75, 1.525, 76, 1.455, 77, 1.387, 78, 1.318, 79, 1.264, 80, 1.21, 81, 1.161, 82, 1.122, 83, 1.085, 84, 1.053, 85, 1.031, 86, 1.015, 87, 1.004, 88, 1);

	private Cards() {}

	/** Whether there is a card, and not a clip. */
	static boolean any(float f) {
		return Reel.clip(f / FPS) == null && f / FPS < Reel.END;
	}

	private final static class Table {
		private final GuiGraphicsExtractor graphics;

		private Table(GuiGraphicsExtractor graphics) {
			this.graphics = graphics;
		}

		private void cyan(int x0, int y0, int x1, int y1) {
			graphics.fill(x0, y0, x1, y1, CYAN);
		}

		/** Words where they belong. */
		private void put(Words words) {
			put(words, 1, 1, WIDE / 2f, HIGH / 2f, 1, 0, WIDE, TOP, TOP + ROWS);
		}

		private void put(Words words, float size, float alpha) {
			put(words, size, size, WIDE / 2f, HIGH / 2f, alpha, 0, WIDE, TOP, TOP + ROWS);
		}

		/** Part of a card, in halves of a point: only what is between these columns and rows; the middle of the card is at x, y. */
		private void put(Words words, float wide, float high, float x, float y, float alpha, float x0, float x1, float y0, float y1) {
			if (alpha <= 0.004f || x1 <= x0 || y1 <= y0) {
				return;
			}
			boolean small = wide < 0.7f;
			int fine = small ? 1 : 2;
			int left = Math.round(x0 * fine);
			int right = Math.round(x1 * fine);
			int top = Math.round((y0 - TOP) * fine);
			int bottom = Math.round((y1 - TOP) * fine);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(wide / fine, high / fine);
			graphics.blit(RenderPipelines.GUI_TEXTURED, small ? words.small : words.large, left - WIDE * fine / 2, top + (TOP - HIGH / 2) * fine, left, top, right - left, bottom - top, right - left, bottom - top,
					WIDE * fine, ROWS * fine, Math.round(alpha * 255) << 24 | 0xffffff);
			graphics.pose().popMatrix();
		}

		/** The card, and beside, above and below it the same as in a mirror. */
		private void mirrored(Words words, float size, float alpha) {
			int beside = (int) Math.ceil((1 / size - 1) / 2);
			for (int i = -beside; i <= beside; i++) {
				for (int k = -beside; k <= beside; k++) {
					boolean overX = (i & 1) != 0;
					boolean overY = (k & 1) != 0;
					graphics.pose().pushMatrix();
					graphics.pose().translate(WIDE / 2f + i * WIDE * size, HIGH / 2f + k * HIGH * size);
					graphics.pose().scale(size, size);
					graphics.blit(RenderPipelines.GUI_TEXTURED, words.small, -WIDE / 2, TOP - HIGH / 2, overX ? WIDE : 0, overY ? ROWS : 0, WIDE, ROWS, overX ? -WIDE : WIDE, overY ? -ROWS : ROWS,
							WIDE, ROWS, Math.round(alpha * 255) << 24 | 0xffffff);
					graphics.pose().popMatrix();
				}
			}
		}

		/** One card over the other, in thin rows, each changed from here to there. */
		private void rows(Words before, Words after, float from, float to, Turned turned) {
			for (int y = TOP + 36; y < TOP + 152; y++) {
				float x = 0;
				boolean is = turned.at(0, y);
				float step = 2;
				for (float next = step; next <= WIDE; next += step) {
					boolean now = next < WIDE && turned.at(next, y);
					if (now != is || next >= WIDE) {
						put(is ? after : before, 1, 1, WIDE / 2f, HIGH / 2f, 1, Math.max(x, from), Math.min(next, to), y, y + 1);
						x = next;
						is = now;
					}
				}
			}
		}
	}

	private interface Turned {
		boolean at(float x, float y);
	}

	/** Draws the card of this picture, on a sheet of 1280 by 720. */
	static void draw(GuiGraphicsExtractor graphics, float f) {
		Table table = new Table(graphics);
		if (f < 48) {
			if (f < 32) {
				table.put(Words.HELLO_GUYS, (float) HELLO_GROWS.get(f), 1);
			} else {
				blurred(table, f, (float) HELLO_GOES.get(f));
				table.mirrored(Words.TODAY_WE_HAVE_A_LIST_OF, (float) TODAY_COMES.get(f), (float) TODAY_FOR_HELLO.get(f));
			}
		} else if (f < 88) {
			float next = Mth.clamp((f - 66) / 13, 0, 1);
			table.put(Words.TODAY_WE_HAVE_A_LIST_OF, (float) TODAY_GROWS.get(f), 1 - next);
			table.put(Words.TOP_5_SKELETON, (float) TOP_SHRINKS.get(f), next);
		} else if (f < 150) {
			quarters(table, Mth.clamp((f - 106.14f) / 22.86f, 0, 1));
		} else if (f < 300) {
			float down = Math.min(1, (f - 150) / 17.95f);
			table.put(Words.NUMBER_5);
			table.cyan(0, 0, WIDE, Math.round(HIGH * down));
			table.put(Words.SKELETON_ATTACK, 1, down, WIDE / 2f, HIGH / 2f * down, 1, 0, WIDE, TOP, TOP + ROWS);
		} else if (f < 500) {
			table.put(Words.NUMBER_4);
			if (f >= 380) {
				spiral(table, Math.min(1, (f - 380) / 24));
			}
		} else if (f < 700) {
			table.put(Words.NUMBER_3);
		} else if (f < 1000) {
			if (f < 853) {
				table.put(Words.NUMBER_2);
			} else if (f > 882.5f) {
				table.put(Words.SKELETON_DANCE);
			} else {
				table.rows(Words.NUMBER_2, Words.SKELETON_DANCE, 0, WIDE, (x, y) -> f > 853.73f + 0.01482f * x + 0.01082f * y);
			}
		} else if (f < 1200) {
			table.put(Words.HONORABLE_MENTION);
		} else if (f < 1355.4f) {
			table.put(Words.NUMBER_1);
		} else if (f > 1367.1f) {
			table.put(Words.SKELETON);
		} else {
			table.rows(Words.NUMBER_1, Words.SKELETON, 380, 900, (x, y) -> f > 1355.4f + 23.19f * Math.abs(Mth.positiveModulo((x + 0.9f * y) / 178 - 0.4f, 1) - 0.5f));
		}
	}

	/** So fast that it is not sharp any more. */
	private static void blurred(Table table, float f, float alpha) {
		int many = 16;
		float each = 1 - (float) Math.pow(1 - Math.min(0.97f, alpha), 1.0 / many);
		for (int i = 0; i < many; i++) {
			table.put(Words.HELLO_GUYS, (float) HELLO_GROWS.get(f + (i / (many - 1f) - 0.5f) * 0.36f * Mth.clamp(f - 32, 0, 1)), each);
		}
	}

	/** The next card comes in from the four corners, a quarter from each. */
	private static void quarters(Table table, float part) {
		table.put(part < 1 ? Words.TOP_5_SKELETON : Words.NUMBER_5);
		if (part <= 0 || part >= 1) {
			return;
		}
		float x = (1 - part) * WIDE / 2;
		float y = (1 - part) * HIGH / 2;
		for (int i = -1; i <= 1; i += 2) {
			for (int k = -1; k <= 1; k += 2) {
				table.graphics.pose().pushMatrix();
				table.graphics.pose().translate(i * x, k * y);
				table.cyan(i < 0 ? 0 : WIDE / 2, k < 0 ? 0 : HIGH / 2, i < 0 ? WIDE / 2 : WIDE, k < 0 ? HIGH / 2 : HIGH);
				table.put(Words.NUMBER_5, 1, 1, WIDE / 2f, HIGH / 2f, 1, i < 0 ? 0 : WIDE / 2f, i < 0 ? WIDE / 2f : WIDE, k < 0 ? TOP : HIGH / 2f, k < 0 ? HIGH / 2f : TOP + ROWS);
				table.graphics.pose().popMatrix();
			}
		}
	}

	/** The next card comes in once around the screen, growing. */
	private static void spiral(Table table, float part) {
		float left = 1 - part;
		float size = 1 - left / 2;
		float far = left * (2 - left / 2);
		float angle = Mth.TWO_PI * part - Mth.PI;
		float x = WIDE / 2f * (1 + far * Mth.cos(angle));
		float y = HIGH / 2f * (1 + far * Mth.sin(angle));
		table.graphics.pose().pushMatrix();
		table.graphics.pose().translate(x, y);
		table.graphics.pose().scale(size, size);
		table.cyan(-WIDE / 2, -HIGH / 2, WIDE / 2, HIGH / 2);
		table.graphics.pose().popMatrix();
		table.put(Words.SKELETON_FLY, size, size, x, y, 1, 0, WIDE, TOP, TOP + ROWS);
	}
}
