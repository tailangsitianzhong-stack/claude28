package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Puts every recipe of this mod into the recipe book of whoever joins. The game lists only recipes a player has
 * unlocked, and nothing else unlocks ours.
 */
public final class RecipeUnlock {
	private RecipeUnlock() {}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> all(handler.getPlayer()));
	}

	public static void all(ServerPlayer player) {
		player.awardRecipes(player.level().getServer().getRecipeManager().getRecipes().stream()
				.filter(r -> r.id().identifier().getNamespace().equals(DelversRealm.MOD_ID)).toList());
	}
}
