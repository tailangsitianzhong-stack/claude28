package com.delversrealm.client.guide;

import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.ArmorType;

/** What the guide book holds: chapters of sections. The words are in the language files (tools/gen_guide.py). */
public final class GuideContents {
	public record Chapter(String id, List<Section> sections) {
		public Component title() {
			return Component.translatable("guide.delversrealm.chapter." + id);
		}
	}

	/**
	 * A section of words, of recipes, or about one boss.
	 *
	 * @param keys  the key bindings the text names, in the order of its %1$s, %2$s…
	 * @param makes the things whose recipes a section of recipes shows, in order; null for a section of words. An empty
	 *              list takes every recipe no other section lists.
	 * @param boss  whom a section of the bestiary is about, otherwise null
	 * @param shows things drawn under the name of a section of words; a click on one leads to its recipe
	 */
	public record Section(String id, Item icon, List<String> keys, List<Item> makes, Bestiary.Entry boss, List<Item> shows) {
		Section(String id, Item icon, String... keys) {
			this(id, icon, List.of(keys), null, null, List.of());
		}

		private static Section recipes(String id, Item icon, Item... makes) {
			return new Section(id, icon, List.of(), List.of(makes), null, List.of());
		}

		private static Section boss(Bestiary.Entry entry) {
			return new Section(entry.id, null, List.of(), null, entry, List.of());
		}

		private static Section armor(ArmorSet set) {
			return new Section("set_" + set.id, set.get(ArmorType.CHESTPLATE), List.of(), null, null, List.copyOf(set.items()));
		}

		/** Whether the reader has met the boss it is about. */
		public boolean known() {
			return boss == null || Bestiary.has(Minecraft.getInstance().player, boss);
		}

		public Component title() {
			if (boss != null) {
				return known() ? boss.title() : Component.translatable("guide.delversrealm.boss.unknown");
			}
			return Component.translatable("guide.delversrealm." + id + ".title");
		}

		public Component body() {
			return Component.translatable("guide.delversrealm." + id + ".body", keys.stream().map(Component::keybind).toArray());
		}
	}

	public static List<Chapter> chapters() {
		return List.of(
				new Chapter("journey", List.of(
						new Section("start", ModItems.GUIDE_BOOK),
						new Section("mining", ModItems.DRILL_PICK_MK1, "key.delversrealm.toggle_vein_mine"),
						new Section("caverns", ModItems.CRYSTAL_KEY),
						new Section("dungeons", ModItems.DUNGEON_KEY),
						new Section("rules", Items.CAMPFIRE),
						new Section("foes", Items.SHIELD),
						new Section("ocean", ModItems.OCEAN_DUNGEON_KEY),
						new Section("storm", ModItems.STORM_DUNGEON_KEY),
						new Section("blood", ModItems.BLOOD_DUNGEON_KEY),
						new Section("rewards", ModItems.DRILL_CORE),
						new Section("ruins", ModItems.FORGOTTEN_KEY),
						new Section("guards", ModItems.RUIN_SIGIL),
						new Section("forgotten", ModItems.FORGOTTEN_DUNGEON_KEY),
						new Section("abyss", ModItems.ABYSS_KEY),
						new Section("abyss_foes", ModItems.ABYSS_SIGIL))),
				new Chapter("arms", List.of(
						new Section("parts", ModItems.THUNDER_BLADE),
						new Section("thunder", ModItems.THUNDER_SWORD, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("sun", ModItems.SUN_GREATSWORD, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("scythe", ModItems.UMBRAL_SCYTHE, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("trident", ModItems.POSEIDON_TRIDENT, "key.delversrealm.weapon_skill"),
						new Section("whip", ModItems.VERDANT_WHIP, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("hammer", ModItems.PRISM_HAMMER, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second"),
						new Section("relics", ModItems.SAND_BLADES),
						new Section("twinblades", ModItems.SAND_KING_TWINBLADES, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("longbow", ModItems.MIST_LONGBOW, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("sunlit", ModItems.SUN_SHARD),
						new Section("abyss_arms", ModItems.KING_AXE_HEAD),
						new Section("king_axe", ModItems.WITHERED_KING_AXE, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("soulfire", ModItems.SOULFIRE_STAFF, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"))),
				new Chapter("allies", List.of(
						new Section("contracts", ModItems.COMPANION_CONTRACT),
						new Section("jobs", ModItems.CONTRACT_MINER),
						new Section("orders", Items.BREAD, "key.delversrealm.companion_wheel"),
						new Section("revival", ModItems.REVIVAL_FEATHER))),
				new Chapter("armor", Stream.concat(Stream.of(new Section("armor", Items.DIAMOND_CHESTPLATE)),
						booked().map(Section::armor)).toList()),
				new Chapter("recipes", List.of(
						Section.recipes("recipes_tools", ModItems.DRILL_PICK_MK2, ModItems.GUIDE_BOOK, ModItems.DRILL_PICK_MK1, ModItems.DRILL_PICK_MK2,
								ModItems.DRILL_PICK_MK3, ModItems.ORE_RADAR, ModItems.ORE_RADAR_ADVANCED, ModItems.PORTABLE_STORAGE),
						Section.recipes("recipes_keys", ModItems.RUINS_DUNGEON_KEY, ModItems.CRYSTAL_KEY, ModItems.DUNGEON_KEY, ModItems.RUINS_DUNGEON_KEY,
								ModItems.EMBER_DUNGEON_KEY, ModItems.CRYSTAL_DUNGEON_KEY, ModItems.OCEAN_DUNGEON_KEY, ModItems.STORM_DUNGEON_KEY, ModItems.BLOOD_DUNGEON_KEY,
								ModItems.FORGOTTEN_KEY, ModItems.FORGOTTEN_DUNGEON_KEY, ModItems.ABYSS_KEY, ModItems.RECALL_STONE),
						Section.recipes("recipes_allies", ModItems.COMPANION_CONTRACT, ModItems.COMPANION_CONTRACT, ModItems.EMPTY_CONTRACT, ModItems.CONTRACT_WARRIOR,
								ModItems.CONTRACT_MINER, ModItems.CONTRACT_PRIEST, ModItems.REVIVAL_FEATHER, ModItems.HEALING_INCENSE),
						Section.recipes("recipes_weapons", ModItems.SUN_BLADE, ModItems.THUNDER_BLADE, ModItems.THUNDER_GUARD, ModItems.THUNDER_HILT,
								ModItems.THUNDER_SWORD, ModItems.SUN_BLADE, ModItems.SUN_GUARD, ModItems.SUN_HILT, ModItems.SUN_GREATSWORD,
								ModItems.UMBRAL_BLADE, ModItems.UMBRAL_JOINT, ModItems.UMBRAL_SHAFT, ModItems.UMBRAL_SCYTHE,
								ModItems.TRIDENT_PRONGS, ModItems.TRIDENT_COLLAR, ModItems.TRIDENT_SHAFT, ModItems.POSEIDON_TRIDENT,
								ModItems.VERDANT_LASH, ModItems.VERDANT_CROWN, ModItems.VERDANT_GRIP, ModItems.VERDANT_WHIP,
								ModItems.PRISM_HEAD, ModItems.PRISM_BAND, ModItems.PRISM_HANDLE, ModItems.PRISM_HAMMER,
								ModItems.SAND_BLADES, ModItems.SAND_GUARDS, ModItems.SAND_HILTS, ModItems.SAND_KING_TWINBLADES,
								ModItems.MIST_STRING, ModItems.MIST_PEARL, ModItems.MIST_LIMBS, ModItems.MIST_LONGBOW,
								ModItems.KING_AXE_HEAD, ModItems.KING_AXE_VORTEX, ModItems.KING_AXE_HAFT, ModItems.WITHERED_KING_AXE,
								ModItems.SOULFIRE_CLAWS, ModItems.SOULFIRE_ORB, ModItems.SOULFIRE_HAFT, ModItems.SOULFIRE_STAFF),
						Section.recipes("recipes_armor", ArmorSet.VERDANT_KING.get(ArmorType.CHESTPLATE),
								booked().flatMap(set -> set.items().stream()).toArray(Item[]::new)),
						Section.recipes(SUNLIT_RECIPES, ModItems.SUN_SHARD, sunlit().toArray(Item[]::new)),
						Section.recipes("recipes_other", ModItems.MANA_CRYSTAL))),
				// two chapters, as one page of the contents would not hold them all
				new Chapter("bosses", bosses(false)),
				new Chapter("bosses_forgotten", bosses(true)));
	}

	private static List<Section> bosses(boolean forgotten) {
		return Arrays.stream(Bestiary.Entry.values()).filter(entry -> entry.theme.isForgotten() == forgotten).map(Section::boss).toList();
	}

	/** The section of what sun shards make stronger; only it shows those recipes, the others leave them out. */
	static final String SUNLIT_RECIPES = "recipes_sunlit";

	/** What can be made sunlit. */
	private static Stream<Item> sunlit() {
		return Stream.concat(Stream.of(ModItems.SAND_KING_TWINBLADES, ModItems.MIST_LONGBOW), Stream.of(ArmorSet.SAND_KING, ArmorSet.MIST).flatMap(set -> set.items().stream()));
	}

	/** The sets the book has words about. */
	private static Stream<ArmorSet> booked() {
		return Arrays.stream(ArmorSet.values()).filter(set -> Language.getInstance().has("guide.delversrealm.set_" + set.id + ".title"));
	}

	private GuideContents() {}
}
