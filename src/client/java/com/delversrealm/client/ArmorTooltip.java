package com.delversrealm.client;

import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.ArmorSet;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** Tells on each piece of an {@link ArmorSet} what the set does, how much of it the player wears, and what of that is at work. */
public final class ArmorTooltip {
	private ArmorTooltip() {}

	static void init() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			ArmorSet set = ArmorSet.of(stack);
			if (set == null) {
				return;
			}
			LocalPlayer player = Minecraft.getInstance().player;
			int worn = player == null ? 0 : ArmorEffects.worn(player, set);
			String key = "armor.delversrealm." + set.id;
			lines.add(1, Component.translatable("armor.delversrealm.set", Component.translatable(key), worn, ArmorEffects.FULL).withStyle(ChatFormatting.GOLD));
			lines.addAll(2, List.of(effect(key, ArmorEffects.HALF, worn), effect(key, ArmorEffects.FULL, worn)));
			Item weapon = ArmorEffects.weaponOf(set);
			if (weapon != null) {
				boolean on = worn >= ArmorEffects.FULL && player.getMainHandItem().is(weapon);
				lines.add(4, Component.translatable("armor.delversrealm.weapon", weapon.getDefaultInstance().getHoverName())
						.withStyle(on ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
			}
		});
	}

	private static Component effect(String key, int pieces, int worn) {
		return Component.translatable("armor.delversrealm.pieces", pieces, Component.translatable(key + "." + pieces))
				.withStyle(worn >= pieces ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY);
	}
}
