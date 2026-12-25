package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * The armour of the dungeons and of the two realms, four pieces for each. Its look is a model of its own for every piece (RealmArmorRenderer),
 * not the flat texture other armour has. Names, tags and item models come from tools/gen_armor.py.
 */
public enum ArmorSet {
	/** Of the mossy ruins: as much armour as diamond and netherite, like all of them; toughness between the two, like the next three; none wears out sooner than halfway between them. */
	VERDANT_KING(35, 2.5f, props -> props),
	/** Of the ember fortress; does not burn. */
	SUN_IRON(37, 2.5f, Item.Properties::fireResistant),
	/** Of the crystal mausoleum; lasts longest. */
	PRISM(40, 2.5f, props -> props),
	/** Of the ocean droplet. */
	SEA_KING(35, 2.5f, props -> props),
	/** Of the purple lightning, a harder dungeon: a little better, as tough as netherite. */
	THUNDER(37, 3.0f, props -> props),
	/** Of the crystal of blood, the other hard one. */
	UMBRAL(37, 3.0f, props -> props),
	/*
	 * Those of the four weapons of the realms, a step above: netherite's toughness and hold against knockback for the two of
	 * the Forgotten Ruins, more of everything for the two of the Abyssal Kingdom, also than sun shards make of the former
	 * (item/SunUpgrade). None of them burns.
	 */
	SAND_KING(40, 3.0f, 0.1f, false, Item.Properties::fireResistant),
	MIST(40, 3.0f, 0.1f, false, Item.Properties::fireResistant),
	WITHERED_KING(48, 5.0f, 0.125f, true, Item.Properties::fireResistant),
	SOULFIRE(48, 5.0f, 0.125f, true, Item.Properties::fireResistant);

	/** Of each piece of a dungeon's set; four of them make half of what netherite gives. */
	private static final float STURDY = 0.05f;

	public final String id = name().toLowerCase(Locale.ROOT);
	private final Map<ArmorType, Item> items = new EnumMap<>(ArmorType.class);

	ArmorSet(int durability, float toughness, UnaryOperator<Item.Properties> more) {
		this(durability, toughness, STURDY, false, more);
	}

	ArmorSet(int durability, float toughness, float sturdy, boolean abyssal, UnaryOperator<Item.Properties> more) {
		// diamond's and netherite's 20 in all; those of the abyss 26, with two more on head and chest and one on legs and feet
		int high = abyssal ? 2 : 0;
		int low = abyssal ? 1 : 0;
		Map<ArmorType, Integer> defense = Map.of(ArmorType.HELMET, 3 + high, ArmorType.CHESTPLATE, 8 + high, ArmorType.LEGGINGS, 6 + low,
				ArmorType.BOOTS, 3 + low, ArmorType.BODY, 11);
		ArmorMaterial material = new ArmorMaterial(durability, defense, 14, SoundEvents.ARMOR_EQUIP_DIAMOND, toughness, sturdy,
				TagKey.create(Registries.ITEM, DelversRealm.id("repairs_" + id + "_armor")), ResourceKey.create(EquipmentAssets.ROOT_ID, DelversRealm.id(id)));
		for (ArmorType piece : new ArmorType[] {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS}) {
			items.put(piece, ModItems.register(id + "_" + piece.getName(), props -> new Item(more.apply(props.humanoidArmor(material, piece).rarity(sturdy > STURDY ? Rarity.EPIC : Rarity.RARE)))));
		}
	}

	/** Called for its side effect: the items exist from when this class is loaded, which a server would never do by itself. */
	static void init() {}

	public Set<ArmorType> pieces() {
		return items.keySet();
	}

	public Item get(ArmorType piece) {
		return items.get(piece);
	}

	/** From top to bottom. */
	public Collection<Item> items() {
		return items.values();
	}

	/** The set a piece belongs to, or null if it is something else. */
	public static ArmorSet of(ItemStack stack) {
		for (ArmorSet set : values()) {
			for (Item item : set.items.values()) {
				if (stack.is(item)) {
					return set;
				}
			}
		}
		return null;
	}
}
