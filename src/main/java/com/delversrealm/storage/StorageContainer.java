package com.delversrealm.storage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A 54-slot view of a Portable Storage item. Slot i shows the i-th stored item type (sorted by id),
 * as one stack of up to its max size with the total in the lore. Taking items reduces the stored count.
 */
public class StorageContainer implements Container {
	public static final int SIZE = PortableStorage.MAX_TYPES;

	private final ItemStack storage;
	private final List<Identifier> order = new ArrayList<>();

	public StorageContainer(ItemStack storage) {
		this.storage = storage;
		order.addAll(PortableStorage.contents(storage).counts().keySet());
		order.sort(Comparator.comparing(Identifier::toString));
	}

	public ItemStack storage() {
		return storage;
	}

	private Identifier idAt(int slot) {
		return slot >= 0 && slot < order.size() ? order.get(slot) : null;
	}

	@Override
	public int getContainerSize() {
		return SIZE;
	}

	@Override
	public boolean isEmpty() {
		return PortableStorage.contents(storage).counts().isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		Identifier id = idAt(slot);
		if (id == null) {
			return ItemStack.EMPTY;
		}
		int total = PortableStorage.contents(storage).count(id);
		Item item = BuiltInRegistries.ITEM.getValue(id);
		if (total <= 0 || item == null) {
			return ItemStack.EMPTY;
		}
		ItemStack shown = new ItemStack(item, Math.min(total, item.getDefaultMaxStackSize()));
		shown.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("gui.delversrealm.storage.total", total))));
		return shown;
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		Identifier id = idAt(slot);
		return id == null ? ItemStack.EMPTY : PortableStorage.withdraw(storage, id, amount);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return removeItem(slot, Integer.MAX_VALUE);
	}

	/** Anything placed into the view is stored (vanilla paths that call this); leftovers are not lost silently. */
	@Override
	public void setItem(int slot, ItemStack stack) {
		if (!stack.isEmpty()) {
			PortableStorage.deposit(storage, stack);
		}
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return false; // deposit via shift-click or sneak + use, never by dropping onto a slot
	}

	@Override
	public void setChanged() {}

	@Override
	public boolean stillValid(Player player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i) == storage) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void clearContent() {}
}
