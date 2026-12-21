package com.delversrealm.mining;

import com.delversrealm.network.ToggleVeinMinePayload;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Vein miner: when enabled, breaking an ore or a log also breaks every connected block of the
 * same type (up to {@link #MAX_BLOCKS}). Enabled per player via {@link ToggleVeinMinePayload}.
 */
public final class VeinMiner {
	/** Maximum number of extra blocks broken per activation. */
	public static final int MAX_BLOCKS = 64;

	private static final Set<UUID> ENABLED = ConcurrentHashMap.newKeySet();
	/** Players currently inside a vein-mine operation (guards against re-entrant events). */
	private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

	private VeinMiner() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ToggleVeinMinePayload.TYPE, ToggleVeinMinePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ToggleVeinMinePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			context.server().execute(() -> setEnabled(player, payload.enabled()));
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			ENABLED.remove(id);
			ACTIVE.remove(id);
		});

		PlayerBlockBreakEvents.AFTER.register(VeinMiner::onBlockBroken);
	}

	public static boolean isEnabled(Player player) {
		return ENABLED.contains(player.getUUID());
	}

	private static void setEnabled(ServerPlayer player, boolean enabled) {
		if (enabled) {
			ENABLED.add(player.getUUID());
		} else {
			ENABLED.remove(player.getUUID());
		}
		player.sendSystemMessage(Component.translatable(
				enabled ? "message.delversrealm.vein_mine.on" : "message.delversrealm.vein_mine.off"), true);
	}

	private static boolean isVeinTarget(BlockState state) {
		return state.is(ConventionalBlockTags.ORES) || state.is(BlockTags.LOGS);
	}

	private static void onBlockBroken(Level level, Player player, BlockPos origin, BlockState state, BlockEntity blockEntity) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (!ENABLED.contains(player.getUUID()) || ACTIVE.contains(player.getUUID())) {
			return;
		}
		if (player.isCreative() || !isVeinTarget(state)) {
			return;
		}
		// Only chain when the tool would actually yield drops (e.g. a pickaxe for ores).
		if (!player.hasCorrectToolForDrops(state)) {
			return;
		}

		List<BlockPos> vein = collectVein(serverLevel, origin, state.getBlock());
		if (vein.isEmpty()) {
			return;
		}

		ACTIVE.add(player.getUUID());
		try {
			for (BlockPos pos : vein) {
				ItemStack tool = player.getMainHandItem();
				// Stop before the tool breaks so a long vein never destroys the player's tool.
				if (tool.isEmpty() || (tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1)) {
					break;
				}
				if (!serverLevel.getBlockState(pos).is(state.getBlock())) {
					continue;
				}
				serverPlayer.gameMode.destroyBlock(pos);
			}
		} finally {
			ACTIVE.remove(player.getUUID());
		}
	}

	/** Breadth-first search over the 26 neighbours for connected blocks of the same type. */
	private static List<BlockPos> collectVein(ServerLevel level, BlockPos origin, Block block) {
		List<BlockPos> result = new ArrayList<>();
		Set<BlockPos> visited = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		visited.add(origin);
		queue.add(origin);

		while (!queue.isEmpty() && result.size() < MAX_BLOCKS) {
			BlockPos current = queue.poll();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						BlockPos next = current.offset(dx, dy, dz);
						if (!visited.add(next) || !level.isLoaded(next)) {
							continue;
						}
						if (level.getBlockState(next).is(block)) {
							result.add(next);
							queue.add(next);
							if (result.size() >= MAX_BLOCKS) {
								return result;
							}
						}
					}
				}
			}
		}
		return result;
	}
}
