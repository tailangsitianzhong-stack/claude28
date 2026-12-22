package com.delversrealm.companion;

import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The companion's equipment and backpack screen. It reuses the vanilla 9x3 chest screen, so no client code is needed:
 * <pre>
 *   row 0: [head][chest][legs][feet] [main hand][off hand] (3 decorative panes)
 *   rows 1-2: backpack (18 slots)
 * </pre>
 */
public class CompanionMenu extends AbstractContainerMenu {
	/** Equipment slots in the order they appear in the first row. */
	public static final EquipmentSlot[] EQUIPMENT = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
			EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};
	public static final int PLACEHOLDERS = 3;
	/** Index of the first backpack slot in this menu. */
	public static final int BACKPACK_START = EQUIPMENT.length + PLACEHOLDERS;
	public static final int MENU_SIZE = BACKPACK_START + CompanionEntity.BACKPACK_SIZE;

	private final CompanionEntity companion;

	public CompanionMenu(int id, Inventory playerInventory, CompanionEntity companion) {
		super(MenuType.GENERIC_9x3, id);
		this.companion = companion;

		for (int i = 0; i < EQUIPMENT.length; i++) {
			this.addSlot(new EquipmentSlotSlot(companion, EQUIPMENT[i], 8 + i * 18, 18));
		}
		Container panes = new SimpleContainer(PLACEHOLDERS);
		for (int i = 0; i < PLACEHOLDERS; i++) {
			ItemStack pane = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
			pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
			panes.setItem(i, pane);
			this.addSlot(new Slot(panes, i, 8 + (EQUIPMENT.length + i) * 18, 18) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player player) {
					return false;
				}
			});
		}
		SimpleContainer backpack = companion.getBackpack();
		for (int i = 0; i < CompanionEntity.BACKPACK_SIZE; i++) {
			this.addSlot(new Slot(backpack, i, 8 + (i % 9) * 18, 36 + (i / 9) * 18));
		}
		// Player inventory in the same place the vanilla 3-row chest screen draws it.
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 85 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 143));
		}
	}

	public CompanionEntity companion() {
		return companion;
	}

	@Override
	public boolean stillValid(Player player) {
		return companion.isAlive() && companion.isOwnedBy(player) && companion.distanceToSqr(player) < 64.0;
	}

	/** One equipment slot of the companion; only accepts items that belong there. */
	private static class EquipmentSlotSlot extends Slot {
		private final CompanionEntity companion;
		private final EquipmentSlot equipment;

		EquipmentSlotSlot(CompanionEntity companion, EquipmentSlot equipment, int x, int y) {
			super(companion.createEquipmentSlotContainer(equipment), 0, x, y);
			this.companion = companion;
			this.equipment = equipment;
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return companion.canWear(equipment, stack);
		}

		@Override
		public int getMaxStackSize() {
			return switch (equipment) {
				case MAINHAND, OFFHAND -> super.getMaxStackSize();
				default -> 1;
			};
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (slot == null || !slot.hasItem() || (index >= EQUIPMENT.length && index < BACKPACK_START)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		if (index < MENU_SIZE) {
			// Companion -> player inventory.
			this.moveItemStackTo(stack, MENU_SIZE, this.slots.size(), true);
		} else {
			// Player -> matching equipment slot if free, otherwise the backpack.
			boolean equipped = false;
			for (int i = 0; i < EQUIPMENT.length && !equipped; i++) {
				Slot target = this.slots.get(i);
				if (!target.hasItem() && target.mayPlace(stack) && isEquipmentPreferred(EQUIPMENT[i], stack)) {
					target.setByPlayer(stack.split(target.getMaxStackSize(stack)));
					equipped = true;
				}
			}
			if (!equipped) {
				this.moveItemStackTo(stack, BACKPACK_START, MENU_SIZE, false);
			}
		}
		slot.setChanged();
		// Always EMPTY: vanilla would otherwise repeat the move until the source is empty.
		return ItemStack.EMPTY;
	}

	/** Shift-click puts armour in the armour slots, but only real weapons and tools in the hands. */
	private boolean isEquipmentPreferred(EquipmentSlot slot, ItemStack stack) {
		EquipmentSlot natural = companion.getEquipmentSlotForItem(stack);
		if (natural.isArmor()) {
			return slot == natural;
		}
		if (stack.is(Items.SHIELD)) {
			return slot == EquipmentSlot.OFFHAND;
		}
		return false; // ordinary items go to the backpack; hands are filled by dragging or by right-clicking the companion
	}
}
