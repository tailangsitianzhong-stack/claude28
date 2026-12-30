package com.housecat.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** An open chest on the screen as the game shows it, and somebody who puts it in order. Slots: 0 to 26 the chest, then those one carries, then the hotbar. */
final class Sorting {
	private static final Identifier PAPER = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
	private static final int WIDE = 176;
	private static final int HIGH = 168;

	/** At that time a click on that slot. */
	private record Click(double when, int slot) {}

	private final Map<Integer, ItemStack> first = new HashMap<>();
	private final List<Click> clicks = new java.util.ArrayList<>();
	private Keys mouse;

	void put(int slot, ItemStack what) {
		first.put(slot, what);
	}

	void click(double when, int slot) {
		clicks.add(new Click(when, slot));
	}

	private static int x(int slot) {
		return 8 + slot % 9 * 18;
	}

	private static int y(int slot) {
		return slot < 27 ? 18 + slot / 9 * 18 : slot < 54 ? 85 + (slot - 27) / 9 * 18 : 143;
	}

	/** The mouse is on each slot a little before the click, and rests there. */
	private void moves(double from) {
		List<double[]> rows = new java.util.ArrayList<>();
		rows.add(new double[] {from, WIDE / 2.0, HIGH / 2.0});
		for (Click click : clicks) {
			double x = x(click.slot) + 8 + (click.slot * 7 % 5 - 2);
			double y = y(click.slot) + 8 + (click.slot * 5 % 5 - 2);
			rows.add(new double[] {click.when - 0.025, x, y});
			rows.add(new double[] {click.when + 0.025, x + 0.4, y + 0.3});
		}
		mouse = new Keys(rows.toArray(double[][]::new));
	}

	void draw(GuiGraphicsExtractor graphics, float t, double from) {
		if (mouse == null) {
			moves(from);
		}
		Map<Integer, ItemStack> now = new HashMap<>(first);
		ItemStack held = ItemStack.EMPTY;
		for (Click click : clicks) {
			if (click.when > t) {
				break;
			}
			ItemStack there = now.getOrDefault(click.slot, ItemStack.EMPTY);
			if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, there)) {
				now.put(click.slot, there.copyWithCount(there.getCount() + held.getCount()));
				held = ItemStack.EMPTY;
			} else {
				now.put(click.slot, held);
				held = there;
			}
		}
		Minecraft client = Minecraft.getInstance();
		int left = (graphics.guiWidth() - WIDE) / 2;
		int top = (graphics.guiHeight() - HIGH) / 2;
		int x = left + (int) Math.round(mouse.get(t, 1));
		int y = top + (int) Math.round(mouse.get(t, 2));
		graphics.nextStratum();
		graphics.fillGradient(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xc0101010, 0xd0101010);
		graphics.blit(RenderPipelines.GUI_TEXTURED, PAPER, left, top, 0, 0, WIDE, 71, 256, 256);
		graphics.blit(RenderPipelines.GUI_TEXTURED, PAPER, left, top + 71, 0, 126, WIDE, 96, 256, 256);
		graphics.text(client.font, Component.translatable("container.chest"), left + 8, top + 6, 0xff404040, false);
		graphics.text(client.font, Component.translatable("container.inventory"), left + 8, top + 74, 0xff404040, false);
		int over = -1;
		for (int slot = 0; slot < 63; slot++) {
			if (x >= left + x(slot) - 1 && x < left + x(slot) + 17 && y >= top + y(slot) - 1 && y < top + y(slot) + 17) {
				over = slot;
			}
		}
		if (over >= 0) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("container/slot_highlight_back"), left + x(over) - 4, top + y(over) - 4, 24, 24);
		}
		for (Map.Entry<Integer, ItemStack> one : now.entrySet()) {
			if (!one.getValue().isEmpty()) {
				graphics.item(one.getValue(), left + x(one.getKey()), top + y(one.getKey()));
				graphics.itemDecorations(client.font, one.getValue(), left + x(one.getKey()), top + y(one.getKey()));
			}
		}
		if (over >= 0) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("container/slot_highlight_front"), left + x(over) - 4, top + y(over) - 4, 24, 24);
		}
		if (!held.isEmpty()) {
			graphics.nextStratum();
			graphics.item(held, x - 8, y - 8);
			graphics.itemDecorations(client.font, held, x - 8, y - 8);
		}
		// the arrow of the mouse, which no picture of the game has
		graphics.nextStratum();
		String[] arrow = {"#", "##", "#.#", "#..#", "#...#", "#....#", "#..###", "#.#.#", "## #.#", "    ##"};
		for (int row = 0; row < arrow.length; row++) {
			for (int i = 0; i < arrow[row].length(); i++) {
				char what = arrow[row].charAt(i);
				if (what != ' ') {
					graphics.fill(x + i, y + row, x + i + 1, y + row + 1, what == '#' ? 0xff000000 : 0xffffffff);
				}
			}
		}
	}
}
