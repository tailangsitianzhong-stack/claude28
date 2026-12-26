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
 * A key to the Forgotten or the abyssal dungeons that was filled on the altar of its realm. It opens the harder form of each of
 * the three, as often as its bearer likes, until that one is conquered; it remembers which those are, and with the third it is
 * gone. The one of the abyss leaves another key behind.
 */
public final class InfusedKey {
	/** What it takes. */
	public static final int COST = 5;

	private InfusedKey() {}

	public static boolean is(ItemStack stack) {
		for (Infusion infusion : Infusion.values()) {
			if (is(stack, infusion)) {
				return true;
			}
		}
		return false;
	}

	private static boolean is(ItemStack stack, Infusion infusion) {
		return stack.is(infusion.key()) && stack.has(infusion.full());
	}

	/** The ids of the dungeons it was carried through. */
	public static List<String> conquered(ItemStack stack) {
		return stack.getOrDefault(ModComponents.CONQUERED, List.of());
	}

	private static String name(Infusion infusion) {
		return infusion.key().getDescriptionId().replace("item.delversrealm.", "item.delversrealm." + infusion.id + "_");
	}

	/** Makes a full one of an ordinary key. */
	static void kindle(ItemStack stack, Infusion infusion) {
		stack.remove(ModComponents.INFUSED_POWER);
		stack.set(infusion.full(), Unit.INSTANCE);
		stack.set(DataComponents.MAX_STACK_SIZE, 1);
		stack.set(DataComponents.ITEM_NAME, Component.translatable(name(infusion)));
		describe(stack, infusion);
	}

	/** What is written under its name: each of the three, and whether it was conquered. */
	private static void describe(ItemStack stack, Infusion infusion) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable(name(infusion) + ".lore").withStyle(ChatFormatting.GRAY));
		for (DungeonTheme theme : infusion.dungeons()) {
			boolean done = conquered(stack).contains(theme.id);
			lines.add(Component.literal(done ? infusion.mark : "・ ").append(Component.translatable("dungeon.delversrealm." + theme.id)).withStyle(done ? infusion.colour : ChatFormatting.DARK_GRAY));
		}
		stack.set(DataComponents.LORE, new ItemLore(lines));
	}

	/** The player has conquered the harder form of that dungeon: one such key they carry that has not been there learns of it. */
	public static void conquer(ServerPlayer player, DungeonTheme theme) {
		Infusion infusion = theme.isDeep() ? Infusion.ABYSS : Infusion.SUN;
		int all = infusion.dungeons().size();
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!is(stack, infusion) || conquered(stack).contains(theme.id)) {
				continue;
			}
			List<String> now = new ArrayList<>(conquered(stack));
			now.add(theme.id);
			boolean last = now.size() >= all;
			if (last) {
				player.getInventory().setItem(slot, infusion == Infusion.ABYSS ? new ItemStack(ModItems.SEALED_KEY) : ItemStack.EMPTY);
				player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0f, 1.6f);
			} else {
				stack.set(ModComponents.CONQUERED, List.copyOf(now));
				describe(stack, infusion);
			}
			player.sendSystemMessage(Component.translatable(name(infusion) + (last ? ".spent" : ".conquered"), theme.title(), all - now.size()).withStyle(infusion.colour));
			return;
		}
	}
}
