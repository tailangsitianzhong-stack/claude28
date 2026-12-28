package com.arrowchain.client;

import com.arrowchain.ArrowChain;
import com.arrowchain.Payloads;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;

public final class ChainClient implements ClientModInitializer {
	/** Plays it once more, wherever it is. */
	public static final KeyMapping AGAIN = new KeyMapping("key.arrowchain.again", InputConstants.KEY_R,
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ArrowChain.ID, "main")));

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Start.TYPE, (payload, context) -> Scene.begin(payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Stop.TYPE, (payload, context) -> Scene.stop());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Scene::stop));
		ClientTickEvents.START_CLIENT_TICK.register(Scene::tick);
		KeyMappingHelper.registerKeyMapping(AGAIN);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (AGAIN.consumeClick()) {
				Scene.again(client);
			}
		});
		Looks.init();
		// they can be hit, but the server knows nothing of them
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof Props.Prop prop) {
				player.swing(hand);
				if (entity == prop.actor().body && prop.actor().body.hurtTime == 0) {
					Scene.struck(prop.actor());
				}
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> level.isClientSide() && entity instanceof Props.Prop ? InteractionResult.FAIL : InteractionResult.PASS);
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
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ArrowChain.ID, "scene"), Scene::draw);
	}
}
