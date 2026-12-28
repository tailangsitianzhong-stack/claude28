package com.laserdodge.client;

import com.laserdodge.LaserDodge;
import com.laserdodge.LaserGame;
import com.laserdodge.Payloads;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Large words in the middle of the screen: all of them stay in the part that is left when the picture is cut to 9:16, and away from its
 * lower end, where the words of the video site are. The game's own bars are gone while one plays.
 */
final class LaserHud {
	private record Words(Component text, int colour, int ticks, float size, float y, int since) {}

	private static Words words;
	private static Words small;
	private static int clock;
	private static float flash;
	private static int flashColour;

	private LaserHud() {}

	static void init() {
		for (Identifier hidden : List.of(VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP,
				VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.MOB_EFFECTS)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!shown()) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
		HudElementRegistry.addLast(LaserDodge.id("game"), LaserHud::draw);
	}

	private static boolean shown() {
		return LaserDodgeClient.playing() || LaserDodgeClient.looksOn();
	}

	static void clear() {
		words = small = null;
		flash = 0.0f;
	}

	/** size: how many times as large as usual; less if it does not fit. */
	static void say(Component text, int colour, int ticks, float size) {
		words = new Words(text, colour, ticks, size, LaserDodgeClient.mode.sketch() ? 0.12f : 0.27f, clock); // higher where there are two faces to be seen
	}

	static void below(Component text, int colour, int ticks) {
		small = new Words(text, colour, ticks, 1.6f, 0.40f, clock);
	}

	static void flash(int colour) {
		flash = 1.0f;
		flashColour = colour;
	}

	static void tick() {
		clock++;
		flash = flash < 0.03f ? 0.0f : flash * 0.72f;
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || !shown() && words == null && !LaserDodgeClient.mayAgain()) {
			return;
		}
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		// what is left of the middle when it is cut to 9:16, with a margin
		float room = Math.min(width, height * 9.0f / 16.0f) * 0.88f;
		float partialTick = delta.getGameTimeDeltaPartialTick(false);
		if (flash > 0.0f) {
			graphics.fill(0, 0, width, height, (int) (flash * 150.0f) << 24 | flashColour & 0xFFFFFF);
		}
		if (shown() && LaserDodgeClient.mode.counts()) {
			int level = LaserGame.level(LaserDodgeClient.dodged);
			line(graphics, client.font, Component.translatable("laserdodge.level", level), width / 2.0f, height * 0.055f, 2.4f, room, 0xFFFFFFFF);
			line(graphics, client.font, Component.literal(String.format(Locale.ROOT, "%.1f", LaserDodgeClient.lasted / 20.0f)), width / 2.0f, height * 0.135f, 1.8f, room, 0xFFFFE040);
			if (LaserDodgeClient.playing()) {
				pips(graphics, width / 2, Math.round(height * 0.20f), LaserDodgeClient.dodged % LaserGame.PER_LEVEL);
			}
		}
		words = draw(graphics, client.font, words, width / 2.0f, height, room, partialTick);
		small = draw(graphics, client.font, small, width / 2.0f, height, room, partialTick);
		if (LaserDodgeClient.mayAgain() && LaserDodgeClient.how != Payloads.End.STOPPED && LaserDodgeClient.since(0.0f) > 22 && client.screen == null) {
			line(graphics, client.font, Component.translatable("laserdodge.again", LaserDodgeClient.AGAIN.getTranslatedKeyMessage()), width / 2.0f, height * 0.74f, 1.2f, room, 0xFFFFFFFF);
		}
	}

	/** Pops up larger than it is and settles; fades at its end. */
	private static Words draw(GuiGraphicsExtractor graphics, Font font, Words what, float x, int height, float room, float partialTick) {
		if (what == null) {
			return null;
		}
		float age = clock - what.since + partialTick;
		if (age > what.ticks + 5) {
			return null;
		}
		float pops = 1.0f + 0.7f * (float) Math.exp(-age * 0.75f) - 0.08f * (float) Math.exp(-Mth.square(age - 5.0f) * 0.2f);
		int alpha = Math.round(255.0f * Mth.clamp((what.ticks + 5 - age) / 5.0f, 0.0f, 1.0f));
		if (alpha > 8) {
			float size = Math.min(what.size, room / font.width(what.text));
			line(graphics, font, what.text, x, height * what.y - 4.5f * size * (pops - 1.0f), size * pops, Float.MAX_VALUE, alpha << 24 | what.colour & 0xFFFFFF);
		}
		return what;
	}

	/** With a dark edge, to be read on any picture. */
	private static void line(GuiGraphicsExtractor graphics, Font font, Component text, float x, float y, float size, float room, int colour) {
		size = Math.min(size, room / font.width(text));
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(size, size);
		graphics.pose().translate(-font.width(text) / 2.0f, 0.0f);
		int dark = (colour >>> 24) * 3 / 4 << 24;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (dx != 0 || dy != 0) {
					graphics.pose().pushMatrix();
					graphics.pose().translate(dx * 0.4f, dy * 0.4f);
					graphics.text(font, text, 0, 0, dark, false);
					graphics.pose().popMatrix();
				}
			}
		}
		graphics.text(font, text, 0, 0, colour, false);
		graphics.pose().popMatrix();
	}

	/** One for each that is dodged on this level. */
	private static void pips(GuiGraphicsExtractor graphics, int x, int y, int lit) {
		for (int i = 0; i < LaserGame.PER_LEVEL; i++) {
			int left = x - LaserGame.PER_LEVEL * 6 + i * 12 + 1;
			graphics.fill(left - 1, y - 1, left + 11, y + 5, 0xA0000000);
			graphics.fill(left, y, left + 10, y + 4, i < lit ? 0xFF60E8FF : 0xFF404850);
		}
	}
}
