package com.delversrealm.companion;

import com.delversrealm.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Contract mechanics. Every companion corresponds to exactly one contract item, so contracts are never created
 * or lost:
 * <pre>
 *   recruit contract  --use on block-->  new companion  + empty contract
 *   empty contract    --use on companion-->  sealed contract (holds ALL companion data)
 *   sealed contract   --use on block-->  the same companion again + empty contract
 * </pre>
 */
public final class CompanionContracts {
	private CompanionContracts() {}

	public static boolean isContract(ItemStack stack) {
		Item item = stack.getItem();
		return item == ModItems.EMPTY_CONTRACT || item == ModItems.SEALED_CONTRACT || item == ModItems.COMPANION_CONTRACT
				|| item == ModItems.CONTRACT_WARRIOR || item == ModItems.CONTRACT_MINER || item == ModItems.CONTRACT_PRIEST;
	}

	/** Gives the player an item, dropping it at their feet when the inventory is full. */
	public static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack);
	}

	// ---------------------------------------------------------------- recruit

	/** Spawns a new companion at {@code pos}; {@code job == null} picks one at random. */
	public static CompanionEntity recruit(ServerLevel level, ServerPlayer player, Vec3 pos, CompanionJob job) {
		CompanionEntity companion = ModEntities.COMPANION.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (companion == null) {
			return null;
		}
		companion.snapTo(pos.x, pos.y, pos.z, player.getYRot() + 180.0f, 0.0f);
		if (job == null) {
			companion.recruit(player);
		} else {
			companion.recruit(player, job);
		}
		level.addFreshEntity(companion);
		return companion;
	}

	// ---------------------------------------------------------------- seal

	/** Seals {@code companion} into a sealed contract using one empty contract from {@code emptyStack}. */
	public static boolean seal(ServerPlayer player, CompanionEntity companion, ItemStack emptyStack) {
		if (!companion.isOwnedBy(player) || !companion.isAlive()) {
			return false;
		}
		ItemStack sealed = new ItemStack(ModItems.SEALED_CONTRACT);

		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.level().registryAccess());
		companion.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		tag.remove("UUID"); // the restored companion is a new entity

		sealed.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		sealed.set(DataComponents.CUSTOM_NAME, Component.translatable("item.delversrealm.sealed_contract.named", companion.getDisplayName()));
		sealed.set(DataComponents.LORE, new ItemLore(describe(companion)));

		companion.getNavigation().stop();
		companion.discard(); // equipment is inside the contract, so nothing drops
		emptyStack.shrink(1);
		give(player, sealed);
		player.sendSystemMessage(Component.translatable("companion.delversrealm.sealed", companion.getDisplayName()), true);
		return true;
	}

	private static List<Component> describe(CompanionEntity c) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("companion.delversrealm.lore.job", Component.translatable(c.getJob().translationKey())));
		lines.add(Component.translatable("companion.delversrealm.lore.level", c.getCompanionLevel()));
		lines.add(Component.translatable("companion.delversrealm.lore.health", Math.round(c.getHealth()), Math.round(c.getMaxHealth())));
		if (!c.getMainHandItem().isEmpty()) {
			lines.add(Component.translatable("companion.delversrealm.lore.holding", c.getMainHandItem().getHoverName()));
		}
		return lines;
	}

	// ---------------------------------------------------------------- release

	/** Restores the companion stored in {@code sealed}; the user becomes its owner. Returns null if the data is invalid. */
	public static CompanionEntity release(ServerLevel level, ServerPlayer player, ItemStack sealed, Vec3 pos) {
		CustomData data = sealed.get(DataComponents.CUSTOM_DATA);
		if (data == null || data.isEmpty()) {
			return null;
		}
		CompoundTag tag = data.copyTag();
		CompanionEntity companion = ModEntities.COMPANION.create(level, EntitySpawnReason.LOAD);
		if (companion == null) {
			return null;
		}
		companion.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
		companion.snapTo(pos.x, pos.y, pos.z, player.getYRot() + 180.0f, 0.0f);
		companion.setOwner(player); // whoever opens the contract becomes the owner (lets players trade companions)
		companion.getNavigation().stop();
		level.addFreshEntity(companion);
		sealed.shrink(1);
		give(player, new ItemStack(ModItems.EMPTY_CONTRACT));
		player.sendSystemMessage(Component.translatable("companion.delversrealm.released", companion.getDisplayName()), true);
		return companion;
	}
}
