package com.delversrealm.storage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 9x6 chest-style menu backed by a {@link StorageContainer}. Uses the vanilla chest screen. */
public class StorageMenu extends ChestMenu {
	private final StorageContainer container;

	public StorageMenu(int id, Inventory inventory, StorageContainer container) {
		super(MenuType.GENERIC_9x6, id, inventory, container, 6);
		this.container = container;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		if (index < StorageContainer.SIZE) {
			// Storage -> inventory: move one displayed stack.
			ItemStack shown = slot.getItem();
			ItemStack clean = new ItemStack(shown.getItem(), shown.getCount());
			int before = clean.getCount();
			player.getInventory().add(clean);
			int moved = before - clean.getCount();
			if (moved > 0) {
				container.removeItem(index, moved);
			}
		} else {
			// Inventory -> storage.
			ItemStack stack = slot.getItem();
			if (PortableStorage.deposit(container.storage(), stack) > 0) {
				slot.setChanged();
			}
		}
		// Always EMPTY: vanilla would otherwise repeat the move until the inventory is full / source empty.
		return ItemStack.EMPTY;
	}
}
