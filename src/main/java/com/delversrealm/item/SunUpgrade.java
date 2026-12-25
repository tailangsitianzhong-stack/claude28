package com.delversrealm.item;

import com.delversrealm.storage.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;

/**
 * Sun power: what the sun shards of the Forgotten dungeons, poured one at a time on a sun altar, do for the Sand King's and the
 * Mist Hunter's arms and armour. Each shard gives a little and the last one a lot, and then the thing is
 * {@link ModComponents#SUNLIT}. It stays the same item, so all it can do and what its set gives is as before.
 */
public final class SunUpgrade {
	/** How much more a sunlit weapon deals than a plain one, of all that it deals. */
	public static final double WEAPON = 1.2;
	/** What each sunlit piece of armour gives more, of armour and of toughness. */
	public static final double ARMOUR = 1.0;
	/** The part of all that which filling it shard by shard gives; the rest comes with the last shard. */
	public static final double BY_THE_WAY = 0.4;

	/** How many shards this takes in all, 0 if sun shards are nothing to it. */
	public static int cost(ItemStack stack) {
		if (stack.is(ModItems.SAND_KING_TWINBLADES) || stack.is(ModItems.MIST_LONGBOW)) {
			return 8;
		}
		if (stack.is(ModItems.FORGOTTEN_DUNGEON_KEY)) {
			return SunKey.COST;
		}
		ArmorSet set = ArmorSet.of(stack);
		if (set != ArmorSet.SAND_KING && set != ArmorSet.MIST) {
			return 0;
		}
		return stack.is(set.get(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE)) ? 6
				: stack.is(set.get(net.minecraft.world.item.equipment.ArmorType.LEGGINGS)) ? 4 : 3;
	}

	/** How many shards it has had. */
	public static int power(ItemStack stack) {
		return stack.has(ModComponents.SUNLIT) ? cost(stack) : stack.getOrDefault(ModComponents.SUN_POWER, 0);
	}

	public static boolean takesShards(ItemStack stack) {
		return cost(stack) > 0 && !stack.has(ModComponents.SUNLIT);
	}

	/** One shard more; false, and nothing done, if it takes none. */
	public static boolean pour(ItemStack stack) {
		if (!takesShards(stack)) {
			return false;
		}
		int cost = cost(stack);
		int power = power(stack) + 1;
		if (stack.is(ModItems.FORGOTTEN_DUNGEON_KEY)) {
			if (power < cost) {
				stack.set(ModComponents.SUN_POWER, power);
				says(stack, Component.translatable("item.delversrealm.sun_power", power, cost));
			} else {
				SunKey.kindle(stack);
			}
		} else if (power < cost) {
			stack.set(ModComponents.SUN_POWER, power);
			strengthen(stack, BY_THE_WAY * power / cost, Component.translatable("item.delversrealm.sun_power", power, cost));
		} else {
			stack.remove(ModComponents.SUN_POWER);
			stack.set(ModComponents.SUNLIT, Unit.INSTANCE);
			String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			stack.set(DataComponents.ITEM_NAME, Component.translatable("item.delversrealm.sunlit_" + name));
			boolean weapon = ArmorSet.of(stack) == null;
			strengthen(stack, 1.0, Component.translatable("item.delversrealm.sunlit." + (weapon ? "weapon" : "armor")));
		}
		return true;
	}

	/** Gives it that share of the whole gain over what a new one has, and says so under its name. */
	private static void strengthen(ItemStack stack, double share, Component says) {
		ItemAttributeModifiers plain = stack.getPrototype().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> stronger = plain.modifiers().stream().map(entry -> stronger(entry, share)).toList();
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(stronger));
		says(stack, says);
	}

	/** One golden line after those that a new one has under its name. */
	private static void says(ItemStack stack, Component says) {
		List<Component> lines = new ArrayList<>(stack.getPrototype().getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		lines.add(says.copy().withStyle(ChatFormatting.GOLD));
		stack.set(DataComponents.LORE, new ItemLore(lines));
	}

	private static ItemAttributeModifiers.Entry stronger(ItemAttributeModifiers.Entry entry, double share) {
		AttributeModifier modifier = entry.modifier();
		double amount = modifier.amount();
		if (modifier.is(Item.BASE_ATTACK_DAMAGE_ID)) {
			amount = (1.0 + amount) * (1.0 + (WEAPON - 1.0) * share) - 1.0; // one is what a bare hand deals
		} else if (entry.attribute().equals(Attributes.ARMOR) || entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
			amount += ARMOUR * share;
		} else {
			return entry;
		}
		return new ItemAttributeModifiers.Entry(entry.attribute(), new AttributeModifier(modifier.id(), amount, modifier.operation()), entry.slot(), entry.display());
	}

	private SunUpgrade() {}
}
