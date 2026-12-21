package com.delversrealm.mining;

import com.delversrealm.item.DrillItem;
import com.delversrealm.storage.PortableStorage;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Auto-pickup: while mining with a drill, or with the vein miner on, drops and experience from broken blocks
 * go straight to the player. Items go to a carried Portable Storage first, then the inventory; whatever does
 * not fit stays on the ground.
 *
 * <p>Fabric's AFTER break event fires <em>before</em> the block's loot is spawned, so breaks are only recorded
 * there and the fresh drops are collected at the end of the same server tick.
 */
public final class AutoPickup {
	private record Pending(UUID player, ServerLevel level, BlockPos pos) {}

	private static final List<Pending> PENDING = new ArrayList<>();

	private AutoPickup() {}

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register(AutoPickup::onBlockBroken);
		ServerTickEvents.END_SERVER_TICK.register(AutoPickup::collect);
	}

	public static boolean isActiveFor(Player player) {
		return player.getMainHandItem().getItem() instanceof DrillItem || VeinMiner.isEnabled(player);
	}

	private static void onBlockBroken(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (BulkBreak.isCreativeMode(serverPlayer) || !isActiveFor(player)) {
			return;
		}
		PENDING.add(new Pending(player.getUUID(), serverLevel, pos.immutable()));
	}

	private static void collect(MinecraftServer server) {
		if (PENDING.isEmpty()) {
			return;
		}
		List<Pending> batch = new ArrayList<>(PENDING);
		PENDING.clear();
		for (Pending p : batch) {
			ServerPlayer player = server.getPlayerList().getPlayer(p.player());
			if (player != null && player.level() == p.level()) {
				pickUpAround(player, p.level(), p.pos());
			}
		}
	}

	/** Collects drops spawned this tick (tickCount 0, or 1 if the entity already ticked once) around {@code pos}. */
	private static void pickUpAround(ServerPlayer player, ServerLevel level, BlockPos pos) {
		AABB area = new AABB(pos).inflate(1.0);
		for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, area, e -> e.tickCount <= 1 && !e.isRemoved())) {
			ItemStack remaining = drop.getItem().copy();
			int before = remaining.getCount();
			PortableStorage.depositIntoAny(player, remaining);
			if (!remaining.isEmpty()) {
				player.getInventory().add(remaining);
			}
			int taken = before - remaining.getCount();
			if (taken > 0) {
				player.take(drop, taken);
			}
			if (remaining.isEmpty()) {
				drop.discard();
			} else {
				drop.setItem(remaining);
			}
		}
		for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area, e -> e.tickCount <= 1 && !e.isRemoved())) {
			player.giveExperiencePoints(orb.getValue());
			orb.discard();
		}
	}
}
