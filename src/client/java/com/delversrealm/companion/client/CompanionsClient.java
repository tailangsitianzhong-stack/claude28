package com.delversrealm.companion.client;

import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMenu;
import com.delversrealm.companion.Companions;
import com.delversrealm.companion.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class CompanionsClient implements ClientModInitializer {
	static final KeyMapping OPEN_WHEEL = new KeyMapping("key.delversrealm.companion_wheel", GLFW.GLFW_KEY_G,
			KeyMapping.Category.register(Companions.id("companions")));

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(OPEN_WHEEL);
		EntityRendererRegistry.register(ModEntities.COMPANION, CompanionRenderer::new);
		MenuScreens.register(CompanionMenu.TYPE, CompanionScreen::new);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN_WHEEL.consumeClick()) {
				openWheel(client);
			}
		});
	}

	private static void openWheel(Minecraft client) {
		if (client.player == null || client.screen != null) {
			return;
		}
		// Aim at one companion to order just that one; otherwise the order goes to all of them.
		if (client.crosshairPickEntity instanceof CompanionEntity companion) {
			client.setScreen(new CompanionWheelScreen(companion.getId(), companion.getDisplayName()));
		} else {
			client.setScreen(new CompanionWheelScreen(CompanionCommands.ALL, Component.translatable("companion.delversrealm.wheel.all")));
		}
	}
}
