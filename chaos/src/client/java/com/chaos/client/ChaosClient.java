package com.chaos.client;

import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.resources.Identifier;

public final class ChaosClient implements ClientModInitializer {
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("chaos", path);
	}

	@Override
	public void onInitializeClient() {
		LevelRenderEvents.COLLECT_SUBMITS.register(Director::submit);
		// what a player sees while playing stays, all the messages go
		for (Identifier hidden : List.of(VanillaHudElements.MOB_EFFECTS, VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.CHAT, VanillaHudElements.TITLE_AND_SUBTITLE, VanillaHudElements.OVERLAY_MESSAGE,
				VanillaHudElements.SUBTITLES, VanillaHudElements.MISC_OVERLAYS)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!Director.films) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
	}
}
