package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.monster.MonsterRenderer;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.RuinMonster;
import net.minecraft.world.entity.EntityType;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMenu;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.network.ToggleVeinMinePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class DelversRealmClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(DelversRealm.id("main"));
	private static final KeyMapping TOGGLE_VEIN_MINE =
			new KeyMapping("key.delversrealm.toggle_vein_mine", GLFW.GLFW_KEY_V, CATEGORY);

	private static final KeyMapping OPEN_COMPANION_WHEEL =
			new KeyMapping("key.delversrealm.companion_wheel", GLFW.GLFW_KEY_G, CATEGORY);

	private static boolean veinMineEnabled = false;

	private static <E extends RuinMonster> void monster(EntityType<E> type, String name, float shadow, double overhang) {
		EntityRendererRegistry.register(type, context -> new MonsterRenderer<E>(context, name, shadow, overhang));
	}

	@Override
	public void onInitializeClient() {
		KeyMappingHelper.registerKeyMapping(TOGGLE_VEIN_MINE);
		KeyMappingHelper.registerKeyMapping(OPEN_COMPANION_WHEEL);
		EntityRendererRegistry.register(ModEntities.COMPANION, CompanionRenderer::new);
		monster(ModEnemies.RUIN_SOLDIER, "ruin_soldier", 0.4f, 1.0);
		monster(ModEnemies.RUIN_ARCHER, "ruin_archer", 0.35f, 1.0);
		monster(ModEnemies.RUIN_GOLEM, "ruin_golem", 0.6f, 1.0);
		monster(ModEnemies.RUIN_ACOLYTE, "ruin_acolyte", 0.4f, 1.0);
		monster(ModEnemies.RUIN_SERAPH, "ruin_seraph", 0.8f, 2.5);
		monster(ModEnemies.RUIN_KNIGHT_LORD, "ruin_knight_lord", 1.6f, 7.0);
		MenuScreens.register(CompanionMenu.TYPE, CompanionScreen::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (TOGGLE_VEIN_MINE.consumeClick()) {
				if (client.player == null || !ClientPlayNetworking.canSend(ToggleVeinMinePayload.TYPE)) {
					continue;
				}
				veinMineEnabled = !veinMineEnabled;
				ClientPlayNetworking.send(new ToggleVeinMinePayload(veinMineEnabled));
			}
			while (OPEN_COMPANION_WHEEL.consumeClick()) {
				if (client.player != null && client.screen == null) {
					// Aim at one companion to order just that one; otherwise the order goes to all of them.
					if (client.crosshairPickEntity instanceof CompanionEntity companion) {
						client.setScreen(new CompanionWheelScreen(companion.getId(), companion.getDisplayName()));
					} else {
						client.setScreen(new CompanionWheelScreen(CompanionCommands.ALL,
								Component.translatable("companion.delversrealm.wheel.all")));
					}
				}
			}
		});

		// The server forgets the toggle on disconnect, so start from "off" on every join.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> veinMineEnabled = false);
	}
}
