package com.delversrealm.mining;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared re-entrancy guard for features that break many blocks at once (vein miner, drill).
 * Blocks broken by one feature must not trigger another bulk break.
 */
public final class BulkBreak {
	private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

	private BulkBreak() {}

	public static boolean isActive(Player player) {
		return ACTIVE.contains(player.getUUID());
	}

	/** Creative players break everything instantly already, so bulk-break features skip them. */
	public static boolean isCreativeMode(ServerPlayer player) {
		return player.gameMode.getGameModeForPlayer().isCreative();
	}

	/**
	 * True when the tool is too worn to keep breaking blocks safely. The origin block's own
	 * durability cost is applied only after the break event finishes, so one extra point is reserved.
	 */
	public static boolean isToolNearlyBroken(ItemStack tool) {
		return tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 2;
	}

	public static void begin(Player player) {
		ACTIVE.add(player.getUUID());
	}

	public static void end(Player player) {
		ACTIVE.remove(player.getUUID());
	}

	public static void clear(UUID id) {
		ACTIVE.remove(id);
	}
}
