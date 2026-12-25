package com.delversrealm.item;

import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.storage.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * A key to the Forgotten dungeons that was given sun shards on a sun altar. It opens the sunlit, harder one of each of the
 * three, as often as its bearer likes, until that one is conquered; it remembers which those are, and with the third it is gone.
 */
public final class SunKey {
	/** Shards it takes. */
	public static final int COST = 5;

	private SunKey() {}

	public static boolean is(ItemStack stack) {
		return stack.is(ModItems.FORGOTTEN_DUNGEON_KEY) && stack.has(ModComponents.SUNLIT);
	}

	/** The ids of the dungeons it was carried through. */
	public static List<String> conquered(ItemStack stack) {
		return stack.getOrDefault(ModComponents.SUN_CONQUERED, List.of());
	}

	/** Makes a sunlit one of an ordinary key. */
	static void kindle(ItemStack stack) {
		stack.remove(ModComponents.SUN_POWER);
		stack.set(ModComponents.SUNLIT, Unit.INSTANCE);
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(DataComponents.ITEM_NAME, Component.translatable("item.delversrealm.sunlit_forgotten_dungeon_key"));
		describe(stack);
	}

	/** What is written under its name: each of the three, and whether it was conquered. */
	private static void describe(ItemStack stack) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable("item.delversrealm.sunlit_forgotten_dungeon_key.lore").withStyle(ChatFormatting.GRAY));
		for (DungeonTheme theme : DungeonTheme.FORGOTTEN) {
			boolean done = conquered(stack).contains(theme.id);
			lines.add(Component.literal(done ? "☀ " : "・ ").append(Component.translatable("dungeon.delversrealm." + theme.id)).withStyle(done ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
		}
		stack.set(DataComponents.LORE, new ItemLore(lines));
	}

	/** The player has conquered that sunlit dungeon: one sunlit key they carry that has not been there learns of it. */
	public static void conquer(ServerPlayer player, DungeonTheme theme) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!is(stack) || conquered(stack).contains(theme.id)) {
				continue;
			}
			List<String> all = new ArrayList<>(conquered(stack));
			all.add(theme.id);
			boolean last = all.size() >= DungeonTheme.FORGOTTEN.size();
			if (last) {
				player.getInventory().setItem(slot, ItemStack.EMPTY);
				player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.6f);
			} else {
				stack.set(ModComponents.SUN_CONQUERED, List.copyOf(all));
				describe(stack);
			}
			player.sendSystemMessage(Component.translatable("item.delversrealm.sunlit_forgotten_dungeon_key." + (last ? "spent" : "conquered"),
					theme.title(), DungeonTheme.FORGOTTEN.size() - all.size()).withStyle(ChatFormatting.GOLD));
			return;
		}
	}
}
