package com.delversrealm.item;

import com.delversrealm.storage.ModComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;

/**
 * What the sun shards of the Forgotten dungeons make of the Sand King's and the Mist Hunter's arms and armour: the same
 * thing, marked {@link ModComponents#SUNLIT} and stronger by one step. It stays the same item, so all it can do and what
 * its set gives is as before. The recipes are armor_upgrade recipes whose result has the mark (tools/gen_sun.py).
 */
public final class SunUpgrade {
	/** How much more a sunlit weapon deals than it did, of all that it dealt. */
	public static final double WEAPON = 1.2;
	/** What each sunlit piece of armour gives more, of armour and of toughness. */
	public static final double ARMOUR = 1.0;

	/** Makes a freshly upgraded thing stronger. */
	static void strengthen(ItemStack stack) {
		ItemAttributeModifiers before = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> after = before.modifiers().stream().map(SunUpgrade::stronger).toList();
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(after));
		boolean weapon = before.modifiers().stream().anyMatch(e -> e.modifier().is(Item.BASE_ATTACK_DAMAGE_ID));
		Component line = Component.translatable("item.delversrealm.sunlit." + (weapon ? "weapon" : "armor")).withStyle(ChatFormatting.GOLD);
		stack.set(DataComponents.LORE, stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).withLineAdded(line));
	}

	private static ItemAttributeModifiers.Entry stronger(ItemAttributeModifiers.Entry entry) {
		AttributeModifier modifier = entry.modifier();
		double amount = modifier.amount();
		if (modifier.is(Item.BASE_ATTACK_DAMAGE_ID)) {
			amount = (1.0 + amount) * WEAPON - 1.0; // one is what a bare hand deals
		} else if (entry.attribute().equals(Attributes.ARMOR) || entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
			amount += ARMOUR;
		} else {
			return entry;
		}
		return new ItemAttributeModifiers.Entry(entry.attribute(), new AttributeModifier(modifier.id(), amount, modifier.operation()), entry.slot(), entry.display());
	}

	private SunUpgrade() {}
}
