package com.doubletake.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** What a player has on the screen: what they carry, how they are; where the game has it, but it is theirs of the film. */
final class Hud {
	private Hud() {}

	private static void draw(GuiGraphicsExtractor graphics, String what, int x, int y, int wide, int high) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/" + what), x, y, wide, high);
	}

	/** Armour, health and food in halves of a picture; experience from 0 to 1. */
	static void draw(GuiGraphicsExtractor graphics, List<ItemStack> hotbar, int slot, int armour, int health, int food, double experience, int level, boolean aims) {
		int middle = graphics.guiWidth() / 2;
		int bottom = graphics.guiHeight();
		graphics.nextStratum();
		if (aims) {
			graphics.blitSprite(RenderPipelines.CROSSHAIR, Identifier.withDefaultNamespace("hud/crosshair"), (graphics.guiWidth() - 15) / 2, (graphics.guiHeight() - 15) / 2, 15, 15);
		}
		draw(graphics, "hotbar", middle - 91, bottom - 22, 182, 22);
		draw(graphics, "hotbar_selection", middle - 92 + slot * 20, bottom - 23, 24, 23);
		for (int i = 0; i < 9; i++) {
			ItemStack stack = hotbar.get(i);
			if (!stack.isEmpty()) {
				graphics.item(stack, middle - 88 + i * 20, bottom - 19, i + 1);
				graphics.itemDecorations(Minecraft.getInstance().font, stack, middle - 88 + i * 20, bottom - 19);
			}
		}
		draw(graphics, "experience_bar_background", middle - 91, bottom - 29, 182, 5);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/experience_bar_progress"), 182, 5, 0, 0, middle - 91, bottom - 29, (int) (experience * 183), 5);
		if (level > 0) {
			String text = "" + level;
			var font = Minecraft.getInstance().font;
			int x = (graphics.guiWidth() - font.width(text)) / 2;
			int y = bottom - 31 - 4;
			for (int[] off : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				graphics.text(font, text, x + off[0], y + off[1], 0xff000000, false);
			}
			graphics.text(font, text, x, y, 0xff80ff20, false);
		}
		for (int i = 0; i < 10; i++) {
			int x = middle - 91 + i * 8;
			if (armour > 0) {
				draw(graphics, 2 * i + 1 < armour ? "armor_full" : 2 * i + 1 == armour ? "armor_half" : "armor_empty", x, bottom - 49, 9, 9);
			}
			draw(graphics, "heart/container", x, bottom - 39, 9, 9);
			if (2 * i + 1 <= health) {
				draw(graphics, 2 * i + 1 < health ? "heart/full" : "heart/half", x, bottom - 39, 9, 9);
			}
			x = middle + 82 - i * 8;
			draw(graphics, "food_empty", x, bottom - 39, 9, 9);
			if (2 * i + 1 <= food) {
				draw(graphics, 2 * i + 1 < food ? "food_full" : "food_half", x, bottom - 39, 9, 9);
			}
		}
	}
}
