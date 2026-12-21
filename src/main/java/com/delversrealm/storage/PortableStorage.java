package com.delversrealm.storage;

import com.delversrealm.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Storage rules and operations for the Portable Storage item. */
public final class PortableStorage {
	/** Number of distinct item types a storage can hold (one per slot of the 9x6 view). */
	public static final int MAX_TYPES = 54;
	public static final int MAX_PER_TYPE = 1_000_000;

	private PortableStorage() {}

	public static boolean isStorage(ItemStack stack) {
		return stack.is(ModItems.PORTABLE_STORAGE);
	}

	/** Plain stackable items only: tools, armour, named or enchanted items are never auto-stored. */
	public static boolean isStorable(ItemStack stack) {
		return !stack.isEmpty()
				&& stack.getMaxStackSize() > 1
				&& stack.getComponentsPatch().isEmpty()
				&& !isStorage(stack);
	}

	public static StorageContents contents(ItemStack storage) {
		return storage.getOrDefault(ModComponents.STORAGE, StorageContents.EMPTY);
	}

	public static List<ItemStack> findStorages(Inventory inventory) {
		List<ItemStack> result = new ArrayList<>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack s = inventory.getItem(i);
			if (isStorage(s)) {
				result.add(s);
			}
		}
		return result;
	}

	/** Moves as much of {@code stack} as fits into {@code storage}; shrinks {@code stack}; returns the amount moved. */
	public static int deposit(ItemStack storage, ItemStack stack) {
		if (!isStorable(stack)) {
			return 0;
		}
		StorageContents contents = contents(storage);
		Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
		int current = contents.count(id);
		if (current == 0 && contents.types() >= MAX_TYPES) {
			return 0;
		}
		int moved = Math.min(stack.getCount(), MAX_PER_TYPE - current);
		if (moved <= 0) {
			return 0;
		}
		storage.set(ModComponents.STORAGE, contents.with(id, current + moved));
		stack.shrink(moved);
		return moved;
	}

	/** Tries every storage in the player's inventory. Returns the amount stored. */
	public static int depositIntoAny(Player player, ItemStack stack) {
		int total = 0;
		for (ItemStack storage : findStorages(player.getInventory())) {
			if (stack.isEmpty()) {
				break;
			}
			total += deposit(storage, stack);
		}
		return total;
	}

	/** Removes up to {@code max} items of the given type (at most one full stack) and returns them. */
	public static ItemStack withdraw(ItemStack storage, Identifier id, int max) {
		StorageContents contents = contents(storage);
		int have = contents.count(id);
		Item item = BuiltInRegistries.ITEM.getValue(id);
		if (have <= 0 || item == null) {
			return ItemStack.EMPTY;
		}
		int take = Math.min(Math.min(max, have), item.getDefaultMaxStackSize());
		storage.set(ModComponents.STORAGE, contents.with(id, have - take));
		return new ItemStack(item, take);
	}

	/** Stores every storable item in the main inventory (hotbar excluded). Returns the number of items stored. */
	public static int depositAll(Player player) {
		Inventory inv = player.getInventory();
		int total = 0;
		for (int i = 9; i < 36; i++) {
			ItemStack stack = inv.getItem(i);
			if (isStorable(stack)) {
				total += depositIntoAny(player, stack);
			}
		}
		return total;
	}
}
