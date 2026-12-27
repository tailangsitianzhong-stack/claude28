package com.delversrealm.client.guide;

import com.delversrealm.DelversRealm;
import com.delversrealm.ally.Allies;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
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
			String key = "guide.delversrealm." + id + ".body";
			// some sections have more to say when there are allies
			String allies = Allies.words(key);
			return Component.translatable(Language.getInstance().has(allies) ? allies : key, keys.stream().map(Component::keybind).toArray());
		}
	}

	/** A thing of the mod the allies come from. */
	private static Item ally(String name) {
		return BuiltInRegistries.ITEM.getValue(DelversRealm.id(name));
	}

	/** The chapter about allies, if there can be any. */
	private static Stream<Chapter> allies() {
		return Allies.exist() ? Stream.of(new Chapter("allies", List.of(
				new Section("contracts", ally("companion_contract")),
				new Section("jobs", ally("contract_miner")),
				new Section("orders", Items.BREAD, "key.delversrealm.companion_wheel"),
				new Section("revival", ally("revival_feather"))))) : Stream.empty();
	}

	private static Stream<Section> allyRecipes() {
		return Allies.exist() ? Stream.of(Section.recipes("recipes_allies", ally("companion_contract"), ally("companion_contract"), ally("empty_contract"),
				ally("contract_warrior"), ally("contract_miner"), ally("contract_priest"), ally("revival_feather"), ModItems.HEALING_INCENSE)) : Stream.empty();
	}

	public static List<Chapter> chapters() {
		return Stream.of(Stream.of(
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
						new Section("sun_dungeons", ModItems.SUN_CORE),
						new Section("abyss", ModItems.ABYSS_KEY),
						new Section("abyss_foes", ModItems.ABYSS_SIGIL),
						new Section("deep", ModItems.ABYSS_DUNGEON_KEY))),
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
						new Section("sunlit", ModItems.SUN_SHARD, List.of(), null, null, List.of(ModBlocks.SUN_ALTAR.asItem())),
						new Section("abyss_arms", ModItems.KING_AXE_HEAD),
						new Section("king_axe", ModItems.WITHERED_KING_AXE, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("soulfire", ModItems.SOULFIRE_STAFF, "key.delversrealm.weapon_skill", "key.delversrealm.weapon_second", "key.delversrealm.weapon_third"),
						new Section("abyssal", ModItems.ABYSS_SOUL, List.of(), null, null, List.of(ModBlocks.ABYSS_ALTAR.asItem()))))), allies(), Stream.of(
				new Chapter("armor", Stream.concat(Stream.of(new Section("armor", Items.DIAMOND_CHESTPLATE)),
						booked().map(Section::armor)).toList()),
				new Chapter("recipes", Stream.of(Stream.of(
						Section.recipes("recipes_tools", ModItems.DRILL_PICK_MK2, ModItems.GUIDE_BOOK, ModItems.DRILL_PICK_MK1, ModItems.DRILL_PICK_MK2,
								ModItems.DRILL_PICK_MK3, ModItems.ORE_RADAR, ModItems.ORE_RADAR_ADVANCED, ModItems.PORTABLE_STORAGE, ModBlocks.SUN_ALTAR.asItem(), ModBlocks.ABYSS_ALTAR.asItem()),
						Section.recipes("recipes_keys", ModItems.RUINS_DUNGEON_KEY, ModItems.CRYSTAL_KEY, ModItems.DUNGEON_KEY, ModItems.RUINS_DUNGEON_KEY,
								ModItems.EMBER_DUNGEON_KEY, ModItems.CRYSTAL_DUNGEON_KEY, ModItems.OCEAN_DUNGEON_KEY, ModItems.STORM_DUNGEON_KEY, ModItems.BLOOD_DUNGEON_KEY,
								ModItems.FORGOTTEN_KEY, ModItems.FORGOTTEN_DUNGEON_KEY, ModItems.ABYSS_KEY, ModItems.ABYSS_DUNGEON_KEY, ModItems.RECALL_STONE)), allyRecipes(), Stream.of(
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
						Section.recipes("recipes_other", ModItems.MANA_CRYSTAL))).flatMap(part -> part).toList()),
				// three chapters, as one page of the contents would not hold them all
				new Chapter("bosses", bosses(theme -> !theme.isForgotten() && !theme.isDeep())),
				new Chapter("bosses_forgotten", bosses(DungeonTheme::isForgotten)),
				new Chapter("bosses_deep", bosses(DungeonTheme::isDeep))), hidden()).flatMap(part -> part).toList();
	}

	private static List<Section> bosses(Predicate<DungeonTheme> where) {
		return Arrays.stream(Bestiary.Entry.values()).filter(entry -> entry.theme != null && where.test(entry.theme)).map(Section::boss).toList();
	}

	/** About the hidden boss: not a word before it has been met, and only about the forms that have been. Each with how to fight it. */
	private static Stream<Chapter> hidden() {
		List<Section> sections = Arrays.stream(Bestiary.Entry.values())
				.filter(entry -> entry.theme == null && Bestiary.has(Minecraft.getInstance().player, entry))
				.flatMap(entry -> Stream.of(Section.boss(entry), new Section(entry.id + "_guide", ModItems.SEALED_KEY)))
				.toList();
		return sections.isEmpty() ? Stream.empty() : Stream.of(new Chapter("void", sections));
	}

	/** The sets the book has words about. */
	private static Stream<ArmorSet> booked() {
		return Arrays.stream(ArmorSet.values()).filter(set -> Language.getInstance().has("guide.delversrealm.set_" + set.id + ".title"));
	}

	private GuideContents() {}
}
