package com.delversrealm.companion;

import com.delversrealm.DelversRealm;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The companion's equipment screen, laid out like the player's inventory: armour beside a picture of her, the other
 * hand, one row for her bag, and below it the player's own slots. Drawn by the client's CompanionScreen.
 */
public class CompanionMenu extends AbstractContainerMenu {
	/** Her slots, in menu order. The main hand is missing: her job's weapon is part of her. */
	public static final EquipmentSlot[] EQUIPMENT = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
	};
	/** Index of the first bag slot in this menu. */
	public static final int BACKPACK_START = EQUIPMENT.length;
	public static final int MENU_SIZE = BACKPACK_START + CompanionEntity.BACKPACK_SIZE;

	public static final int WIDTH = 176;
	public static final int HEIGHT = 204;
	public static final int BAG_Y = 90;
	public static final int INVENTORY_Y = 122;

	public static final MenuType<CompanionMenu> TYPE = new ExtendedMenuType<>(CompanionMenu::fromNetwork, ByteBufCodecs.VAR_INT);

	private final CompanionEntity companion;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, DelversRealm.id("companion"), TYPE);
	}

	/** The client's copy of the menu, for the companion with this entity id. */
	private static CompanionMenu fromNetwork(int id, Inventory inventory, Integer entityId) {
		return new CompanionMenu(id, inventory, (CompanionEntity) inventory.player.level().getEntity(entityId.intValue()));
	}

	public CompanionMenu(int id, Inventory playerInventory, CompanionEntity companion) {
		super(TYPE, id);
		this.companion = companion;

		for (int i = 0; i < 4; i++) {
			this.addSlot(new EquipmentSlotSlot(companion, EQUIPMENT[i], 8, 8 + i * 18));
		}
		this.addSlot(new EquipmentSlotSlot(companion, EquipmentSlot.OFFHAND, 77, 62));
		Container bag = playerInventory.player.level().isClientSide()
				? new SimpleContainer(CompanionEntity.BACKPACK_SIZE) : companion.getBackpack();
		for (int i = 0; i < CompanionEntity.BACKPACK_SIZE; i++) {
			this.addSlot(new Slot(bag, i, 8 + i * 18, BAG_Y) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return !CompanionGear.isWeaponOrTool(stack);
				}
			});
		}
		this.addStandardInventorySlots(playerInventory, 8, INVENTORY_Y);
	}

	public CompanionEntity companion() {
		return companion;
	}

	@Override
	public boolean stillValid(Player player) {
		return companion.isAlive() && !companion.isDowned() && companion.isOwnedBy(player) && companion.distanceToSqr(player) < 64.0;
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
			return equipment == EquipmentSlot.OFFHAND ? super.getMaxStackSize() : 1;
		}

		@Override
		public Identifier getNoItemIcon() {
			return switch (equipment) {
				case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
				case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
				case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
				case FEET -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
				default -> InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
			};
		}
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (slot == null || !slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		if (index < MENU_SIZE) {
			// Companion -> player inventory.
			this.moveItemStackTo(stack, MENU_SIZE, this.slots.size(), true);
		} else {
			// Player -> matching equipment slot if free, otherwise the bag.
			boolean equipped = false;
			for (int i = 0; i < EQUIPMENT.length && !equipped; i++) {
				Slot target = this.slots.get(i);
				if (!target.hasItem() && target.mayPlace(stack) && isEquipmentPreferred(EQUIPMENT[i], stack)) {
					target.setByPlayer(stack.split(target.getMaxStackSize(stack)));
					equipped = true;
				}
			}
			if (!equipped && !CompanionGear.isWeaponOrTool(stack)) {
				this.moveItemStackTo(stack, BACKPACK_START, MENU_SIZE, false);
			}
		}
		slot.setChanged();
		// Always EMPTY: vanilla would otherwise repeat the move until the source is empty.
		return ItemStack.EMPTY;
	}

	/** Shift-click puts armour in the armour slots and a shield in the other hand. */
	private boolean isEquipmentPreferred(EquipmentSlot slot, ItemStack stack) {
		EquipmentSlot natural = companion.getEquipmentSlotForItem(stack);
		if (natural.isArmor()) {
			return slot == natural;
		}
		return stack.is(Items.SHIELD) && slot == EquipmentSlot.OFFHAND;
	}
}
