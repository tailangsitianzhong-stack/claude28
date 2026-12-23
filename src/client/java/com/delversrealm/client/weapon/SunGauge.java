package com.delversrealm.client.weapon;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunCombo;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The gauge of the sun greatsword under the crosshair: how full, or how long the flames still last. */
public final class SunGauge {
	private static final int PART = 7;
	private static final int TOP = 14;

	private SunGauge() {}

	public static void init() {
		HudElementRegistry.addLast(DelversRealm.id("sun_gauge"), SunGauge::draw);
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.options.hideGui || player.isSpectator()) {
			return;
		}
		ItemStack stack = player.getMainHandItem();
		if (!stack.is(ModItems.SUN_GREATSWORD)) {
			return;
		}
		int width = SunCombo.CHARGE_FULL * PART - 1;
		int left = graphics.guiWidth() / 2 - width / 2;
		int top = graphics.guiHeight() / 2 + TOP;
		long since = SunCombo.sinceIgnited(stack, player.level().getGameTime());
		graphics.fill(left - 1, top - 1, left + width + 1, top + 4, 0x90000000);
		if (since >= 0) {
			float rest = Math.clamp((SunCombo.FLAME_AT + SunCombo.FLAME_TICKS - since) / (float) SunCombo.FLAME_TICKS, 0.0f, 1.0f);
			graphics.fill(left, top, left + Math.round(width * rest), top + 3, 0xFFFFE39A);
			return;
		}
		int charge = SunCombo.charge(stack);
		boolean full = charge >= SunCombo.CHARGE_FULL;
		// the full gauge pulses
		int lit = full && WeaponMotions.ticks() / 5 % 2 == 0 ? 0xFFFFE39A : 0xFFE0451C;
		for (int i = 0; i < SunCombo.CHARGE_FULL; i++) {
			graphics.fill(left + i * PART, top, left + i * PART + PART - 1, top + 3, i < charge ? lit : 0xFF4A1006);
		}
		if (full) {
			Component hint = Component.translatable("hud.delversrealm.sun_ready", client.options.keyUse.getTranslatedKeyMessage());
			graphics.text(client.font, hint, graphics.guiWidth() / 2 - client.font.width(hint) / 2, top + 7, 0xFFFFE39A);
		}
	}
}
