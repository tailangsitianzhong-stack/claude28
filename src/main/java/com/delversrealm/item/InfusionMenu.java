package com.delversrealm.item;

import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.DelversRealm;
import com.delversrealm.block.InfusionAltarBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * An altar: one place for a piece of arms or armour, and a button that pours one shard or soul of the player's own into it. The
 * piece keeps what it was given; it goes back to the player when the screen is shut.
 */
public class InfusionMenu extends AbstractContainerMenu {
	/** The button of {@link #clickMenuButton}: one shard. */
	public static final int POUR = 0;
	/** Ticks the altar goes on shining after a shard, and after the one that filled the piece. */
	public static final int SHINES = 100;
	public static final int SHINES_FULL = 200;
	public static final int WIDTH = 176;
	public static final int HEIGHT = 166;
	public static final int SLOT_X = 62;
	public static final int SLOT_Y = 19;
	private static final int INVENTORY_Y = 84;

	public static final MenuType<InfusionMenu> SUN = type(Infusion.SUN);
	public static final MenuType<InfusionMenu> ABYSS = type(Infusion.ABYSS);

	/** What this altar pours. */
	public final Infusion infusion;

	private final ContainerLevelAccess access;
	private final Container table = new SimpleContainer(1);

	static void init() {
		Registry.register(BuiltInRegistries.MENU, DelversRealm.id("sun_altar"), SUN);
		Registry.register(BuiltInRegistries.MENU, DelversRealm.id("abyss_altar"), ABYSS);
	}

	/** With what makes the client's copy. */
	private static MenuType<InfusionMenu> type(Infusion infusion) {
		return new MenuType<>((id, inventory) -> new InfusionMenu(id, inventory, ContainerLevelAccess.NULL, infusion), FeatureFlags.VANILLA_SET);
	}

	public InfusionMenu(int id, Inventory inventory, ContainerLevelAccess access, Infusion infusion) {
		super(infusion == Infusion.SUN ? SUN : ABYSS, id);
		this.infusion = infusion;
		this.access = access;
		this.addSlot(new Slot(table, 0, SLOT_X, SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return Infusion.of(stack) == infusion;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
	}

	public ItemStack piece() {
		return table.getItem(0);
	}

	@Override
	public boolean clickMenuButton(Player player, int button) {
		ItemStack piece = piece();
		if (button != POUR || !Infusion.takesShards(piece) || !player.hasInfiniteMaterials() && !take(player.getInventory())) {
			return false;
		}
		Infusion.pour(piece);
		table.setChanged();
		broadcastChanges();
		access.execute((level, pos) -> {
			ServerLevel server = (ServerLevel) level;
			boolean full = Infusion.isFull(piece);
			ParticleOptions sparks = infusion == Infusion.SUN ? ParticleTypes.WAX_ON : DungeonMonster.SOUL_LIGHT;
			double fast = infusion == Infusion.SUN ? 1.0 : 0.02; // the sparks of wax hardly move otherwise
			InfusionAltarBlock.shine(server, pos, full ? SHINES_FULL : SHINES);
			if (full) {
				server.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0f, 0.8f);
				server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2f, 1.4f);
				server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 40, 0.1, 0.2, 0.1, 0.12);
				server.sendParticles(sparks, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 30, 0.5, 0.4, 0.5, 2.0 * fast);
			} else {
				float higher = 0.8f + 0.8f * Infusion.power(piece) / Infusion.cost(piece);
				server.playSound(null, pos, infusion == Infusion.SUN ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.5f, higher);
				server.sendParticles(sparks, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.3, 0.2, 0.3, fast);
			}
		});
		return true;
	}

	private boolean take(Inventory inventory) {
		for (ItemStack stack : inventory.getNonEquipmentItems()) {
			if (stack.is(infusion.shard())) {
				stack.shrink(1);
				inventory.setChanged();
				return true;
			}
		}
		return false;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack was = stack.copy();
		boolean moved = index == 0 ? this.moveItemStackTo(stack, 1, this.slots.size(), true) : this.moveItemStackTo(stack, 0, 1, false);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return was;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (!player.level().isClientSide()) {
			this.clearContainer(player, table);
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(access, player, infusion.altar());
	}
}
