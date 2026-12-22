package com.delversrealm.companion;

import com.delversrealm.network.CompanionCommandPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Server side of the command wheel: validates and applies an order to the owner's companions. */
public final class CompanionCommands {
	/** Only companions this close to the owner (same dimension) hear the order. */
	public static final double RANGE = 64.0;
	/** Companion id meaning "every companion in range". */
	public static final int ALL = -1;

	private CompanionCommands() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(CompanionCommandPayload.TYPE, CompanionCommandPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CompanionCommandPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			context.server().execute(() -> {
				CompanionCommand command = CompanionCommand.byId(payload.command());
				if (command != null) {
					int affected = execute(player, command, payload.target());
					player.sendSystemMessage(affected > 0
							? Component.translatable("companion.delversrealm.command_done", Component.translatable(command.translationKey()), affected)
							: Component.translatable("companion.delversrealm.command_none"), true);
				}
			});
		});
	}

	/** The player's own companions within {@link #RANGE}, or just the one with entity id {@code target}. */
	public static List<CompanionEntity> targets(ServerPlayer player, int target) {
		ServerLevel level = player.level();
		AABB area = player.getBoundingBox().inflate(RANGE);
		return level.getEntitiesOfClass(CompanionEntity.class, area, c ->
				c.isAlive() && c.isOwnedBy(player) && c.distanceToSqr(player) <= RANGE * RANGE
						&& (target == ALL || c.getId() == target));
	}

	/** Applies {@code command}; returns how many companions obeyed. */
	public static int execute(ServerPlayer player, CompanionCommand command, int target) {
		List<CompanionEntity> companions = targets(player, target);
		if (command == CompanionCommand.MINE) {
			companions.removeIf(c -> c.getJob() != CompanionJob.MINER);
		}
		if (command == CompanionCommand.FOLLOW || command == CompanionCommand.STAY || command == CompanionCommand.MINE) {
			companions.removeIf(CompanionEntity::isDowned); // no orders while knocked out; she can still be recalled
		}
		for (CompanionEntity c : companions) {
			switch (command) {
				case FOLLOW -> c.setMode(CompanionMode.FOLLOW);
				case STAY -> c.setMode(CompanionMode.STAY);
				case MINE -> c.setMode(CompanionMode.MINE);
				case RECALL -> recall(player, c);
				case RETURN_ITEM -> returnItem(player, c);
			}
		}
		return companions.size();
	}

	private static void recall(ServerPlayer player, CompanionEntity c) {
		c.getNavigation().stop();
		c.setTarget(null);
		Entity vehicle = c.getVehicle();
		if (vehicle != null) {
			c.stopRiding();
		}
		c.snapTo(player.getX(), player.getY(), player.getZ(), c.getYRot(), c.getXRot());
		c.fallDistance = 0;
	}

	private static void returnItem(ServerPlayer player, CompanionEntity c) {
		c.returnEquipment(player);
	}
}
