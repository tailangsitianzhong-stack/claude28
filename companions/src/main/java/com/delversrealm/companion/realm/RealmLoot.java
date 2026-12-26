package com.delversrealm.companion.realm;

import com.delversrealm.companion.CompanionItems;
import net.fabricmc.fabric.api.loot.v3.FabricLootTableBuilder;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;

/** Puts contracts and charters into the chests of Delvers' Realm. */
final class RealmLoot {
	private static final String CHESTS = "chests/";

	private RealmLoot() {}

	static void init() {
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			Identifier id = key.identifier();
			if (!source.isBuiltin() || !id.getNamespace().equals("delversrealm") || !id.getPath().startsWith(CHESTS)) {
				return;
			}
			String chest = id.getPath().substring(CHESTS.length());
			if (chest.startsWith("dungeon_reward_")) {
				table.withPool(pool(item(CompanionItems.PARTY_CHARTER, 1), EmptyLootItem.emptyItem().setWeight(4)));
				table.withPool(pool(item(CompanionItems.COMPANION_CONTRACT, 3), item(CompanionItems.CONTRACT_WARRIOR, 2),
						item(CompanionItems.CONTRACT_PRIEST, 2), item(CompanionItems.CONTRACT_MINER, 2)));
			} else if (chest.equals("abyss_reward")) {
				table.withPool(pool(item(CompanionItems.PARTY_CHARTER, 1), EmptyLootItem.emptyItem().setWeight(1)));
			} else if (chest.equals("dungeon_treasure")) {
				amongTheRare(table, 6);
			} else if (chest.equals("dungeon_fate")) {
				amongTheRare(table, 4);
			}
		});
	}

	/** Contracts share the second pool of those chests with what else is hard to find. */
	private static void amongTheRare(LootTable.Builder table, int weight) {
		int[] index = {0};
		((FabricLootTableBuilder) table).modifyPools(pool -> {
			if (index[0]++ == 1) {
				pool.add(item(CompanionItems.COMPANION_CONTRACT, weight)).add(item(CompanionItems.EMPTY_CONTRACT, weight));
			}
		});
	}

	private static LootPool.Builder pool(LootPoolEntryContainer.Builder<?>... entries) {
		LootPool.Builder pool = LootPool.lootPool();
		for (LootPoolEntryContainer.Builder<?> entry : entries) {
			pool.add(entry);
		}
		return pool;
	}

	private static LootPoolEntryContainer.Builder<?> item(Item item, int weight) {
		return LootItem.lootTableItem(item).setWeight(weight);
	}
}
