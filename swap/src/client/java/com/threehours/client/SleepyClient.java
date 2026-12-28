package com.threehours.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.threehours.ThreeHours;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class SleepyClient implements ClientModInitializer {
	/** Plays it once more, for as long as the player is in the world in which it was played. */
	private static final KeyMapping AGAIN = new KeyMapping("key.threehours.again", InputConstants.KEY_R,
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ThreeHours.ID, "scene")));

	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ThreeHours.BEING, Beings.Renderer::new);
		EntityRendererRegistry.register(ThreeHours.THING, ThingRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(ThreeHours.Start.TYPE, (payload, context) -> Scene.begin(payload.in()));
		ClientPlayNetworking.registerGlobalReceiver(ThreeHours.Stop.TYPE, (payload, context) -> Scene.stop());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Scene::forget));
		ClientTickEvents.START_CLIENT_TICK.register(Scene::tick);
		KeyMappingHelper.registerKeyMapping(AGAIN);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (AGAIN.consumeClick()) {
				Scene.again(client);
			}
		});
		// not a word on the screen, nor anything else of the game's
		for (Identifier hidden : List.of(VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
				VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR,
				VanillaHudElements.MOB_EFFECTS, VanillaHudElements.BOSS_BAR, VanillaHudElements.DEMO_TIMER, VanillaHudElements.SCOREBOARD, VanillaHudElements.OVERLAY_MESSAGE,
				VanillaHudElements.TITLE_AND_SUBTITLE, VanillaHudElements.CHAT, VanillaHudElements.PLAYER_LIST, VanillaHudElements.SUBTITLES)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!Scene.plays()) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ThreeHours.ID, "scene"), Scene::draw);
	}
}
