package com.delversrealm.item;

import com.delversrealm.storage.PortableStorage;
import com.delversrealm.storage.StorageContainer;
import com.delversrealm.storage.StorageMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Right-click: open the storage. Sneak + right-click: store every storable item from the main inventory.
 * While carried, mined drops (drill / vein miner) are stored automatically.
 */
public class PortableStorageItem extends Item {
	public PortableStorageItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (player.isSecondaryUseActive()) {
			int stored = PortableStorage.depositAll(player);
			serverPlayer.sendSystemMessage(Component.translatable("message.delversrealm.storage.deposited", stored), true);
		} else {
			StorageContainer container = new StorageContainer(stack);
			serverPlayer.openMenu(new SimpleMenuProvider(
					(id, inventory, p) -> new StorageMenu(id, inventory, container),
					Component.translatable("gui.delversrealm.storage.title")));
		}
		return InteractionResult.SUCCESS;
	}
}
