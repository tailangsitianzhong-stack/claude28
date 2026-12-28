package com.arrowchain.client;

import com.arrowchain.ArrowChain;
import com.arrowchain.Payloads;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;

public final class ChainClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Start.TYPE, (payload, context) -> Scene.begin(payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Stop.TYPE, (payload, context) -> Scene.stop());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Scene::stop));
		ClientTickEvents.START_CLIENT_TICK.register(Scene::tick);
		// they can be hit, but the server knows nothing of them
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof Props.Prop prop) {
				if (entity == prop.actor().body && prop.actor().body.hurtTime == 0) {
					player.swing(hand);
					Scene.hurt(prop.actor());
				}
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> level.isClientSide() && entity instanceof Props.Prop ? InteractionResult.FAIL : InteractionResult.PASS);
		for (Identifier hidden : List.of(VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
				VanillaHudElements.HELD_ITEM_TOOLTIP, VanillaHudElements.HEALTH_BAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR,
				VanillaHudElements.MOB_EFFECTS)) {
			HudElementRegistry.replaceElement(hidden, element -> (graphics, delta) -> {
				if (!Scene.plays()) {
					element.extractRenderState(graphics, delta);
				}
			});
		}
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ArrowChain.ID, "scene"), Scene::draw);
	}
}
