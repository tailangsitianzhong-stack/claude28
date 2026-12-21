package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.network.ToggleVeinMinePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public class DelversRealmClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(DelversRealm.id("main"));
	private static final KeyMapping TOGGLE_VEIN_MINE =
			new KeyMapping("key.delversrealm.toggle_vein_mine", GLFW.GLFW_KEY_V, CATEGORY);

	private static boolean veinMineEnabled = false;

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(TOGGLE_VEIN_MINE);
		EntityRendererRegistry.register(ModEntities.COMPANION, CompanionRenderer::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (TOGGLE_VEIN_MINE.consumeClick()) {
				if (client.player == null || !ClientPlayNetworking.canSend(ToggleVeinMinePayload.TYPE)) {
					continue;
				}
				veinMineEnabled = !veinMineEnabled;
				ClientPlayNetworking.send(new ToggleVeinMinePayload(veinMineEnabled));
			}
		});

		// The server forgets the toggle on disconnect, so start from "off" on every join.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> veinMineEnabled = false);
	}
}
