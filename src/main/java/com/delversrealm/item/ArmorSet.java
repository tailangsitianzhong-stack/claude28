package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
 * The armour of the dungeons, four pieces for each. Its look is a model of its own for every piece (RealmArmorRenderer),
 * not the flat texture other armour has. Names, tags and item models come from tools/gen_armor.py.
 */
public enum ArmorSet {
	/** Of the mossy ruins: as good as diamond. */
	VERDANT_KING(35, 2.0f, 0.0f);

	public final String id = name().toLowerCase(Locale.ROOT);
	private final Map<ArmorType, Item> items = new EnumMap<>(ArmorType.class);

	ArmorSet(int durability, float toughness, float knockbackResistance) {
		Map<ArmorType, Integer> defense = Map.of(ArmorType.HELMET, 3, ArmorType.CHESTPLATE, 8, ArmorType.LEGGINGS, 6, ArmorType.BOOTS, 3, ArmorType.BODY, 11);
		ArmorMaterial material = new ArmorMaterial(durability, defense, 14, SoundEvents.ARMOR_EQUIP_DIAMOND, toughness, knockbackResistance,
				TagKey.create(Registries.ITEM, DelversRealm.id("repairs_" + id + "_armor")), ResourceKey.create(EquipmentAssets.ROOT_ID, DelversRealm.id(id)));
		for (ArmorType piece : new ArmorType[] {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS}) {
			items.put(piece, ModItems.register(id + "_" + piece.getName(), props -> new Item(props.humanoidArmor(material, piece).rarity(Rarity.RARE))));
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
