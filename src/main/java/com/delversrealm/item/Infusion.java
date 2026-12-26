package com.delversrealm.item;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.storage.ModComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * What the treasure of a realm's dungeons, poured one piece at a time on the altar of that realm, does for the arms and armour
 * made there and for the key to those dungeons. Each piece gives a little and the last one a lot, and then the thing is
 * {@link #full}. It stays the same item, so all it can do and what its set gives is as before.
 */
public enum Infusion {
	/** Sun shards of the Forgotten dungeons, for the Sand King's and the Mist Hunter's. */
	SUN("sunlit", "sun", ChatFormatting.GOLD, "☀ "),
	/** Souls of the abyssal dungeons, for the Withered King's and those of the soulfire. */
	ABYSS("abyssal", "abyss", ChatFormatting.LIGHT_PURPLE, "✦ ");

	/** How much more a full weapon deals than a plain one, of all that it deals. */
	public static final double WEAPON = 1.2;
	/** What each full piece of armour gives more, of armour and of toughness. */
	public static final double ARMOUR = 1.0;
	/** The part of all that which filling it bit by bit gives; the rest comes with the last one. */
	public static final double BY_THE_WAY = 0.4;

	/** Names what is full of it: before the name of an item or a monster, for its look and what it is called. */
	public final String id;
	/** Names the altar and the power. */
	public final String words;
	public final ChatFormatting colour;
	/** Before a dungeon that a key has conquered. */
	final String mark;

	Infusion(String id, String words, ChatFormatting colour, String mark) {
		this.id = id;
		this.words = words;
		this.colour = colour;
		this.mark = mark;
	}

	/** What is poured. */
	public Item shard() {
		return this == SUN ? ModItems.SUN_SHARD : ModItems.ABYSS_SOUL;
	}

	/** Where it is poured. */
	public Block altar() {
		return this == SUN ? ModBlocks.SUN_ALTAR : ModBlocks.ABYSS_ALTAR;
	}

	/** On whatever is full of it. */
	public DataComponentType<Unit> full() {
		return this == SUN ? ModComponents.SUNLIT : ModComponents.ABYSSAL;
	}

	/** The key that takes it, and what that opens. */
	public Item key() {
		return this == SUN ? ModItems.FORGOTTEN_DUNGEON_KEY : ModItems.ABYSS_DUNGEON_KEY;
	}

	public List<DungeonTheme> dungeons() {
		return this == SUN ? DungeonTheme.FORGOTTEN : DungeonTheme.DEEP;
	}

	private boolean isWeapon(ItemStack stack) {
		return this == SUN ? stack.is(ModItems.SAND_KING_TWINBLADES) || stack.is(ModItems.MIST_LONGBOW)
				: stack.is(ModItems.WITHERED_KING_AXE) || stack.is(ModItems.SOULFIRE_STAFF);
	}

	/** Whether the pieces of that set take it. */
	public boolean fits(@Nullable ArmorSet set) {
		return this == SUN ? set == ArmorSet.SAND_KING || set == ArmorSet.MIST : set == ArmorSet.WITHERED_KING || set == ArmorSet.SOULFIRE;
	}

	/** The one that this thing takes, or null. */
	public static @Nullable Infusion of(ItemStack stack) {
		for (Infusion infusion : values()) {
			if (stack.is(infusion.key()) || infusion.isWeapon(stack) || infusion.fits(ArmorSet.of(stack))) {
				return infusion;
			}
		}
		return null;
	}

	/** How many this takes in all, 0 if none is anything to it. */
	public static int cost(ItemStack stack) {
		Infusion infusion = of(stack);
		if (infusion == null) {
			return 0;
		}
		if (stack.is(infusion.key())) {
			return InfusedKey.COST;
		}
		ArmorSet set = ArmorSet.of(stack);
		return set == null ? 8 : stack.is(set.get(ArmorType.CHESTPLATE)) ? 6 : stack.is(set.get(ArmorType.LEGGINGS)) ? 4 : 3;
	}

	public static boolean isFull(ItemStack stack) {
		Infusion infusion = of(stack);
		return infusion != null && stack.has(infusion.full());
	}

	/** How many it has had. */
	public static int power(ItemStack stack) {
		return isFull(stack) ? cost(stack) : stack.getOrDefault(ModComponents.INFUSED_POWER, 0);
	}

	public static boolean takesShards(ItemStack stack) {
		return cost(stack) > 0 && !isFull(stack);
	}

	/** How many the player carries, in the places that the screen of an altar shows. */
	public int carried(Player player) {
		return player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(shard())).mapToInt(ItemStack::getCount).sum();
	}

	/** One more; false, and nothing done, if it takes none. */
	public static boolean pour(ItemStack stack) {
		if (!takesShards(stack)) {
			return false;
		}
		Infusion infusion = of(stack);
		int cost = cost(stack);
		int power = power(stack) + 1;
		Component says = Component.translatable("item.delversrealm." + infusion.words + "_power", power, cost);
		if (stack.is(infusion.key())) {
			if (power < cost) {
				stack.set(ModComponents.INFUSED_POWER, power);
				infusion.says(stack, says);
			} else {
				InfusedKey.kindle(stack, infusion);
			}
		} else if (power < cost) {
			stack.set(ModComponents.INFUSED_POWER, power);
			infusion.strengthen(stack, BY_THE_WAY * power / cost, says);
		} else {
			stack.remove(ModComponents.INFUSED_POWER);
			stack.set(infusion.full(), Unit.INSTANCE);
			String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
			stack.set(DataComponents.ITEM_NAME, Component.translatable("item.delversrealm." + infusion.id + "_" + name));
			infusion.strengthen(stack, 1.0, Component.translatable("item.delversrealm." + infusion.id + "." + (infusion.isWeapon(stack) ? "weapon" : "armor")));
		}
		return true;
	}

	/** Gives it that share of the whole gain over what a new one has, and says so under its name. */
	private void strengthen(ItemStack stack, double share, Component says) {
		ItemAttributeModifiers plain = stack.getPrototype().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> stronger = plain.modifiers().stream().map(entry -> stronger(entry, share)).toList();
		stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(stronger));
		says(stack, says);
	}

	/** One coloured line after those that a new one has under its name. */
	private void says(ItemStack stack, Component says) {
		List<Component> lines = new ArrayList<>(stack.getPrototype().getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		lines.add(says.copy().withStyle(colour));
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
}
