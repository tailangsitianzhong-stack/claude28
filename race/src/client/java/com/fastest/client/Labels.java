package com.fastest.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

/** Small in a corner: which place, who, and how fast. */
final class Labels {
	private Labels() {}

	static void draw(GuiGraphicsExtractor graphics, float t) {
		for (Field.Who who : Field.ALL) {
			int i = who.ordinal();
			float from = i == 0 ? 0 : Field.passes(i);
			float to = i == 7 ? Field.HUSH + 1 : Field.passes(i + 1);
			if (t >= from && t < to) {
				// the needle goes up from what the one before did
				double before = i == 0 ? 0 : Field.ALL[i - 1].speed;
				double shown = Mth.lerp(Shot.smooth(from, from + 9, t), before, who.speed);
				put(graphics, "#" + who.rank(), who.name, String.format(Locale.ROOT, "%.1f m/s", shown), t - from, 0xffffffff);
				return;
			}
		}
		float known = Beat.at(23.6f);
		if (t >= known && t < Field.LAP - 4) {
			double speed = Script.steveSpeed(t);
			put(graphics, "#1", "Steve", speed < 100 ? String.format(Locale.ROOT, "%.1f m/s", speed) : String.format(Locale.ROOT, "%,d m/s", Math.round(speed)), t - known, 0xff8df3f7);
		} else if (t >= Script.SKY + 16) {
			put(graphics, "#1", "Steve", "\u221e m/s", t - Script.SKY - 16, 0xff8df3f7);
		}
	}

	private static void put(GuiGraphicsExtractor graphics, String rank, String name, String speed, float age, int color) {
		Font font = Minecraft.getInstance().font;
		float unit = graphics.guiHeight() / 270.0f; // the same size on every screen
		float in = Shot.smooth(-1, 4, age);
		graphics.pose().pushMatrix();
		graphics.pose().translate(18 * unit - (1 - in) * 30 * unit, graphics.guiHeight() - 46 * unit);
		graphics.pose().scale(unit, unit);
		graphics.pose().pushMatrix();
		graphics.pose().scale(3, 3);
		graphics.text(font, rank, 0, 0, color, true);
		graphics.pose().popMatrix();
		int beside = font.width(rank) * 3 + 6;
		graphics.pose().translate(beside, 1);
		graphics.pose().scale(1.25f, 1.25f);
		graphics.text(font, name, 0, 0, 0xffffffff, true);
		graphics.text(font, speed, 0, 10, color == 0xffffffff ? 0xffffe06a : color, true);
		graphics.pose().popMatrix();
	}
}
