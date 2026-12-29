package com.lastvillager.client;

import com.lastvillager.LastVillager;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public final class LastVillagerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(LastVillager.ACTOR, ActorRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(LastVillager.Start.TYPE, (payload, context) -> Show.begin(payload.in()));
		ClientPlayNetworking.registerGlobalReceiver(LastVillager.Stop.TYPE, (payload, context) -> Show.stop());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Show::stop));
		ClientTickEvents.START_CLIENT_TICK.register(Show::tick);
		// nothing of the game's own on the screen
		for (Identifier hidden : List.of(VanillaHudElements.MISC_OVERLAYS, VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
				VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR,
				VanillaHudElements.MOB_EFFECTS, VanillaHudElements.BOSS_BAR, VanillaHudElements.DEMO_TIMER, VanillaHudElements.SCOREBOARD, VanillaHudElements.OVERLAY_MESSAGE,
				VanillaHudElements.TITLE_AND_SUBTITLE, VanillaHudElements.CHAT, VanillaHudElements.PLAYER_LIST, VanillaHudElements.SUBTITLES)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!Show.plays()) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
		HudElementRegistry.addLast(LastVillager.id("scene"), Show::draw);
	}
}
