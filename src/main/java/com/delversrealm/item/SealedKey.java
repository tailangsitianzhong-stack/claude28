package com.delversrealm.item;

import com.delversrealm.storage.ModComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * The key to the gate under the throne. It is not used up there. Once it has opened that gate it opens a way to it from the altar
 * of any castle too, so that nobody has to beat the king of the abyss again for another try.
 */
public final class SealedKey {
	private SealedKey() {}

	public static boolean is(ItemStack stack) {
		return stack.is(ModItems.SEALED_KEY);
	}

	/** Whether it has opened the gate before. */
	public static boolean knowsTheWay(ItemStack stack) {
		return is(stack) && stack.has(ModComponents.UNSEALED);
	}

	/** Every such key of that player learns it. */
	public static void learn(ServerPlayer player) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (is(stack) && !knowsTheWay(stack)) {
				stack.set(ModComponents.UNSEALED, Unit.INSTANCE);
				stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.delversrealm.sealed_key.unsealed").withStyle(ChatFormatting.GRAY))));
			}
		}
	}
}
