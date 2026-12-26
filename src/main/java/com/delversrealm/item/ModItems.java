package com.delversrealm.item;

import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.DelversRealm;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.world.RealmGate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

public final class ModItems {
	/** Craftable. 3x3, diamond-level. */
	public static final Item DRILL_PICK_MK1 = registerDrill("drill_pick_mk1", 1, 1800, 9.0f, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, Rarity.UNCOMMON);
	/** Needs Drill Cores. 5x5, netherite-level. */
	public static final Item DRILL_PICK_MK2 = registerDrill("drill_pick_mk2", 2, 3000, 12.0f, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, Rarity.RARE);
	/** Needs many Drill Cores. 7x7, netherite-level. */
	public static final Item DRILL_PICK_MK3 = registerDrill("drill_pick_mk3", 3, 5000, 16.0f, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, Rarity.EPIC);
	/** Upgrade material. Meant to drop from dungeons (Phase 3); creative-only for now. */
	public static final Item DRILL_CORE = register("drill_core", props -> new Item(fromBosses(props.rarity(Rarity.RARE))));

	/** Craftable. Highlights ores within 16 blocks. */
	public static final Item ORE_RADAR = register("ore_radar", props -> new OreRadarItem(props.stacksTo(1).rarity(Rarity.UNCOMMON), 16));
	/** Highlights ores within 32 blocks. */
	public static final Item ORE_RADAR_ADVANCED = register("ore_radar_advanced", props -> new OreRadarItem(props.stacksTo(1).rarity(Rarity.RARE), 32));
	/** Stores mined resources by type; auto-stores drill / vein-miner drops while carried. */
	public static final Item PORTABLE_STORAGE = register("portable_storage", props -> new PortableStorageItem(props.stacksTo(1).rarity(Rarity.UNCOMMON)));

	/** Use on a block to recruit a companion. */
	public static final Item COMPANION_CONTRACT = register("companion_contract", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), null));
	/** Recruit contracts with a fixed job (crafted from the plain contract plus one ingredient). */
	public static final Item CONTRACT_WARRIOR = register("contract_warrior", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.WARRIOR));
	public static final Item CONTRACT_MINER = register("contract_miner", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.MINER));
	public static final Item CONTRACT_PRIEST = register("contract_priest", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.PRIEST));
	/** Use on one of your companions to seal it into a contract. Returned after recruiting. */
	public static final Item EMPTY_CONTRACT = register("empty_contract", props -> new Item(props.stacksTo(16)));
	/** Holds a whole companion. Use on a block to release it. */
	public static final Item SEALED_CONTRACT = register("sealed_contract", props -> new SealedContractItem(props.stacksTo(1).rarity(Rarity.RARE)));

	/** Use to raise the party size limit by one (2 at the start, 6 at most). Craftable for now; dungeon loot later. */
	public static final Item PARTY_CHARTER = register("party_charter", props -> new PartyCharterItem(fromBosses(props.stacksTo(16).rarity(Rarity.UNCOMMON))));

	/** Opens crystal gates (amethyst-block frames) to the Crystal Caverns. */
	public static final Item CRYSTAL_KEY = register("crystal_key", props -> new GateKeyItem(props.stacksTo(1).rarity(Rarity.UNCOMMON), () -> RealmGate.CRYSTAL));
	/** Dropped by mana crystal ore. The material for dungeon keys. */
	public static final Item MANA_CRYSTAL = register("mana_crystal", Item::new);

	/** Opens a dungeon at a sealed altar in the Crystal Caverns; used in the air it points to the nearest one. */
	public static final Item DUNGEON_KEY = register("dungeon_key", props -> new DungeonKeyItem(null, lore(props.stacksTo(16).rarity(Rarity.RARE),
			"item.delversrealm.dungeon_key.lore", "item.delversrealm.dungeon_key.lore2")));
	// keys that lead to the dungeon of one theme
	public static final Item RUINS_DUNGEON_KEY = themeKey(DungeonTheme.RUINS);
	public static final Item CRYSTAL_DUNGEON_KEY = themeKey(DungeonTheme.CRYSTAL);
	public static final Item EMBER_DUNGEON_KEY = themeKey(DungeonTheme.EMBER);
	public static final Item OCEAN_DUNGEON_KEY = themeKey(DungeonTheme.OCEAN);
	public static final Item STORM_DUNGEON_KEY = themeKey(DungeonTheme.STORM);
	public static final Item BLOOD_DUNGEON_KEY = themeKey(DungeonTheme.BLOOD);

	/** Dropped by dungeon bosses; two make the key to the Forgotten Ruins. */
	public static final Item FORGOTTEN_TABLET = register("forgotten_tablet", props -> new Item(fromBosses(props.rarity(Rarity.RARE))));
	/** Opens gates (chiseled tuff brick frames) to the Forgotten Ruins; used in the air there it points to the nearest great ruin. */
	public static final Item FORGOTTEN_KEY = register("forgotten_key", props -> new ForgottenKeyItem(props.stacksTo(1).rarity(Rarity.RARE)));
	/** Dropped by ancient ore. */
	public static final Item FORGOTTEN_DUNGEON_KEY = register("forgotten_dungeon_key", props -> new ForgottenDungeonKeyItem(lore(props.stacksTo(16).rarity(Rarity.RARE),
			"item.delversrealm.forgotten_dungeon_key.lore", "item.delversrealm.forgotten_dungeon_key.lore2")));
	public static final Item ANCIENT_SHARD = register("ancient_shard", Item::new);
	/** Dropped by the guards of a great ruin; opens its vault. */
	public static final Item RUIN_SIGIL = register("ruin_sigil", props -> new Item(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), "item.delversrealm.ruin_sigil.lore")));
	/** From the vaults of the great ruins. Two go into the key to the Abyssal Kingdom. */
	public static final Item ROYAL_SEAL = register("royal_seal", props -> new Item(lore(props.rarity(Rarity.EPIC), "item.delversrealm.royal_seal.lore")));
	/** Takes its user and their companions back to the user's spawn point. Used up. */
	public static final Item RECALL_STONE = register("recall_stone", props -> new RecallStoneItem(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), "item.delversrealm.recall_stone.lore")));
	/** Heals its user, their companions and other players nearby. Used up. */
	public static final Item HEALING_INCENSE = register("healing_incense", props -> new HealingIncenseItem(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), "item.delversrealm.healing_incense.lore")));

	/** Opens gates (chiseled deepslate frames) to the Abyssal Kingdom; used in the air there it points to the castle and the seal towers. */
	public static final Item ABYSS_KEY = register("abyss_key", props -> new AbyssKeyItem(props.stacksTo(1).rarity(Rarity.EPIC)));
	/** Dropped by the guards of a seal tower; three open the castle. */
	public static final Item ABYSS_SIGIL = register("abyss_sigil", props -> new Item(lore(props.stacksTo(16).rarity(Rarity.RARE), "item.delversrealm.abyss_sigil.lore")));
	/** Opens the dungeons at the seal towers of the Abyssal Kingdom. */
	public static final Item ABYSS_DUNGEON_KEY = register("abyss_dungeon_key", props -> new AbyssDungeonKeyItem(lore(props.stacksTo(16).rarity(Rarity.RARE),
			"item.delversrealm.abyss_dungeon_key.lore", "item.delversrealm.forgotten_dungeon_key.lore2")));
	/** Dropped by abyss ore; four and four gold make netherite. */
	public static final Item ABYSS_SHARD = register("abyss_shard", Item::new);
	/** The materials of the new weapons: from thunder crystal ore, sun iron ore and umbral crystal ore. */
	public static final Item THUNDER_CRYSTAL = register("thunder_crystal", Item::new);
	public static final Item SUN_IRON = register("sun_iron", Item::new);
	public static final Item UMBRAL_CRYSTAL = register("umbral_crystal", Item::new);
	/** The weapons made of them; {@link RealmWeapons} says what they do. Attack 7, 10 and 9, speed 1.8, 1.1 and 1.6. */
	public static final Item THUNDER_SWORD = register("thunder_sword", props -> new ThunderSwordItem(weapon(props.sword(ToolMaterial.DIAMOND, 3.0f, -2.2f)
			.durability(1400).enchantable(14).repairable(THUNDER_CRYSTAL).rarity(Rarity.UNCOMMON), "thunder_sword", 5)));
	public static final Item SUN_GREATSWORD = register("sun_greatsword", props -> new SunGreatswordItem(weapon(props.sword(ToolMaterial.NETHERITE, 5.0f, -2.9f)
			.durability(1900).repairable(SUN_IRON).rarity(Rarity.RARE).fireResistant()
			.component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.6f)), "sun_greatsword", 6)));
	public static final Item UMBRAL_SCYTHE = register("umbral_scythe", props -> new UmbralScytheItem(weapon(props.sword(ToolMaterial.NETHERITE, 4.0f, -2.4f)
			.durability(2200).repairable(UMBRAL_CRYSTAL).rarity(Rarity.EPIC).fireResistant(), "umbral_scythe", 5)));
	// the weapons are put together from three parts each, made of what the monsters of one dungeon leave (and of its ore)
	public static final Item MOSSY_SHARD = material("mossy_shard", 64, Rarity.COMMON);
	public static final Item MOSSY_CORE = material("mossy_core", 64, Rarity.UNCOMMON);
	public static final Item CITADEL_CREST = material("citadel_crest", 16, Rarity.EPIC);
	public static final Item EMBER_IRON = material("ember_iron", 64, Rarity.COMMON);
	public static final Item EMBER_CORE = material("ember_core", 64, Rarity.UNCOMMON);
	public static final Item FORGE_SPARK = material("forge_spark", 16, Rarity.EPIC);
	public static final Item MAUSOLEUM_SHARD = material("mausoleum_shard", 64, Rarity.COMMON);
	public static final Item MAUSOLEUM_SOUL = material("mausoleum_soul", 64, Rarity.UNCOMMON);
	public static final Item COLOSSUS_HEART = material("colossus_heart", 16, Rarity.EPIC);

	public static final Item THUNDER_BLADE = material("thunder_blade", 16, Rarity.RARE);
	public static final Item THUNDER_GUARD = material("thunder_guard", 16, Rarity.RARE);
	public static final Item THUNDER_HILT = material("thunder_hilt", 16, Rarity.RARE);
	public static final Item SUN_BLADE = material("sun_blade", 16, Rarity.RARE);
	public static final Item SUN_GUARD = material("sun_guard", 16, Rarity.RARE);
	public static final Item SUN_HILT = material("sun_hilt", 16, Rarity.RARE);
	public static final Item UMBRAL_BLADE = material("umbral_blade", 16, Rarity.RARE);
	public static final Item UMBRAL_JOINT = material("umbral_joint", 16, Rarity.RARE);
	public static final Item UMBRAL_SHAFT = material("umbral_shaft", 16, Rarity.RARE);

	public static final Item OCEAN_SCALE = material("ocean_scale", 64, Rarity.COMMON);
	public static final Item TIDE_CORE = material("tide_core", 64, Rarity.UNCOMMON);
	public static final Item LEVIATHAN_PEARL = material("leviathan_pearl", 16, Rarity.EPIC);
	public static final Item TRIDENT_PRONGS = material("trident_prongs", 16, Rarity.RARE);
	public static final Item TRIDENT_COLLAR = material("trident_collar", 16, Rarity.RARE);
	public static final Item TRIDENT_SHAFT = material("trident_shaft", 16, Rarity.RARE);
	/** Attack 8, speed 1.8; water does not slow whoever holds it. */
	public static final Item POSEIDON_TRIDENT = register("poseidon_trident", props -> new PoseidonTridentItem(weapon(props.sword(ToolMaterial.NETHERITE, 3.0f, -2.2f)
			.attributes(ItemAttributeModifiers.builder()
					.add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 7.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
					.add(Attributes.WATER_MOVEMENT_EFFICIENCY, new AttributeModifier(DelversRealm.id("poseidon_trident"), 1.0, AttributeModifier.Operation.ADD_VALUE),
							EquipmentSlotGroup.MAINHAND, ItemAttributeModifiers.Display.hidden())
					.build())
			.durability(1800).repairable(OCEAN_SCALE).rarity(Rarity.EPIC).fireResistant(), "poseidon_trident", 4)));

	public static final Item STORM_SHARD = material("storm_shard", 64, Rarity.COMMON);
	public static final Item STORM_CORE = material("storm_core", 64, Rarity.UNCOMMON);
	public static final Item STORM_CREST = material("storm_crest", 16, Rarity.EPIC);
	public static final Item BLOOD_SHARD = material("blood_shard", 64, Rarity.COMMON);
	public static final Item BLOOD_CORE = material("blood_core", 64, Rarity.UNCOMMON);
	public static final Item REAPER_SKULL = material("reaper_skull", 16, Rarity.EPIC);
	public static final Item VERDANT_LASH = material("verdant_lash", 16, Rarity.RARE);
	public static final Item VERDANT_CROWN = material("verdant_crown", 16, Rarity.RARE);
	public static final Item VERDANT_GRIP = material("verdant_grip", 16, Rarity.RARE);
	/** Reaches six blocks, strongest at its tip. Attack 7, speed 1.5. */
	public static final Item VERDANT_WHIP = register("verdant_whip", props -> new VerdantWhipItem(weapon(props.sword(ToolMaterial.NETHERITE, 2.0f, -2.5f)
			.durability(1600).repairable(MOSSY_SHARD).rarity(Rarity.RARE).fireResistant(), "verdant_whip", 5)));
	public static final Item PRISM_HEAD = material("prism_head", 16, Rarity.RARE);
	public static final Item PRISM_BAND = material("prism_band", 16, Rarity.RARE);
	public static final Item PRISM_HANDLE = material("prism_handle", 16, Rarity.RARE);
	/** The slowest and heaviest. Attack 11, speed 0.9. */
	public static final Item PRISM_HAMMER = register("prism_hammer", props -> new PrismHammerItem(weapon(props.sword(ToolMaterial.NETHERITE, 6.0f, -3.1f)
			.durability(2000).repairable(MAUSOLEUM_SHARD).rarity(Rarity.EPIC).fireResistant()
			.component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.5f)), "prism_hammer", 5)));

	// from here on what the guards of the Forgotten Ruins leave, and the weapon made of it
	public static final Item TOMB_STEEL = material("tomb_steel", 64, Rarity.COMMON);
	public static final Item SENTINEL_GEAR = material("sentinel_gear", 64, Rarity.UNCOMMON);
	public static final Item WARDEN_CORE = material("warden_core", 16, Rarity.EPIC);
	public static final Item SAND_BLADES = material("sand_blades", 16, Rarity.RARE);
	public static final Item SAND_GUARDS = material("sand_guards", 16, Rarity.RARE);
	public static final Item SAND_HILTS = material("sand_hilts", 16, Rarity.RARE);
	/** Both blades in one item; the fastest, and stronger from behind. Attack 6, speed 2.9. */
	public static final Item SAND_KING_TWINBLADES = register("sand_king_twinblades", props -> new SandKingTwinbladesItem(weapon(props.sword(ToolMaterial.NETHERITE, 1.0f, -1.1f)
			.durability(2400).repairable(TOMB_STEEL).rarity(Rarity.EPIC).fireResistant(), "sand_king_twinblades", 6)));
	/** Of the three Forgotten dungeons; what makes the arms and armour of the Sand King and the Mist Hunter sunlit. */
	public static final Item SUN_SHARD = material("sun_shard", 64, Rarity.RARE);
	/** What the dungeons of the Abyssal Kingdom are searched for. */
	public static final Item ABYSS_SOUL = material("abyss_soul", 64, Rarity.RARE);
	/** In the chests of the sunlit Clocktower, Trial Corridor and Mist Corridor: all three go into the key to the Abyssal Kingdom. */
	public static final Item SUN_CORE = material("sun_core", 16, Rarity.EPIC);
	public static final Item SUN_CROWN = material("sun_crown", 16, Rarity.EPIC);
	public static final Item SUN_DISC = material("sun_disc", 16, Rarity.EPIC);
	public static final Item MIST_THREAD = material("mist_thread", 64, Rarity.COMMON);
	public static final Item MIST_STRING = material("mist_string", 16, Rarity.RARE);
	public static final Item MIST_PEARL = material("mist_pearl", 16, Rarity.RARE);
	public static final Item MIST_LIMBS = material("mist_limbs", 16, Rarity.RARE);
	/** Makes its own arrows. Attack 7 (a swipe has less of it, a fully drawn shot more), speed 2.2. */
	public static final Item MIST_LONGBOW = register("mist_longbow", props -> new MistLongbowItem(weapon(props.sword(ToolMaterial.NETHERITE, 2.0f, -1.8f)
			.durability(2400).repairable(MIST_THREAD).rarity(Rarity.EPIC).fireResistant()
			.component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.5f)), "mist_longbow", 6)));
	public static final Item PALE_HEARTWOOD = material("pale_heartwood", 64, Rarity.COMMON);
	public static final Item ASH_EMBER = material("ash_ember", 64, Rarity.COMMON);
	public static final Item ROYAL_CREST = material("royal_crest", 16, Rarity.RARE);
	public static final Item KING_AXE_HEAD = material("king_axe_head", 16, Rarity.RARE);
	public static final Item KING_AXE_VORTEX = material("king_axe_vortex", 16, Rarity.RARE);
	public static final Item KING_AXE_HAFT = material("king_axe_haft", 16, Rarity.RARE);
	/** The heaviest: slow, but everybody in front takes all of it. Attack 18, speed 0.8. */
	public static final Item WITHERED_KING_AXE = register("withered_king_axe", props -> new WitheredKingAxeItem(weapon(props.sword(ToolMaterial.NETHERITE, 13.0f, -3.2f)
			.durability(2600).repairable(ASH_EMBER).rarity(Rarity.EPIC).fireResistant(), "withered_king_axe", 6)));
	public static final Item SOUL_IRON = material("soul_iron", 64, Rarity.COMMON);
	public static final Item MIRE_FANG = material("mire_fang", 64, Rarity.COMMON);
	public static final Item SOULFIRE_CLAWS = material("soulfire_claws", 16, Rarity.RARE);
	public static final Item SOULFIRE_ORB = material("soulfire_orb", 16, Rarity.RARE);
	public static final Item SOULFIRE_HAFT = material("soulfire_haft", 16, Rarity.RARE);
	/** Throws balls of fire, and helps those on the player's side. Attack 9 (that of each ball), speed 1.5. */
	public static final Item SOULFIRE_STAFF = register("soulfire_staff", props -> new SoulfireStaffItem(weapon(props.sword(ToolMaterial.NETHERITE, 4.0f, -2.5f)
			.durability(2400).repairable(SOUL_IRON).rarity(Rarity.EPIC).fireResistant(), "soulfire_staff", 6)));

	/** The king's. Never breaks, and encourages the companions of whoever wears it. */
	public static final Item ABYSS_CROWN = register("abyss_crown", props -> new Item(AbyssCrown.properties(lore(props.stacksTo(1).rarity(Rarity.EPIC).fireResistant(), "item.delversrealm.abyss_crown.lore"))));

	/** Brings a knocked out companion back to her feet. */
	public static final Item REVIVAL_FEATHER = register("revival_feather", props -> new Item(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), "item.delversrealm.revival_feather.lore")));

	/** What there is to know about the mod, to be read in the game. */
	public static final Item GUIDE_BOOK = register("guide_book", props -> new GuideBookItem(lore(props.stacksTo(1), "item.delversrealm.guide_book.lore")));

	private ModItems() {}

	/** A line under the name that says where the item comes from. */
	private static Item.Properties fromBosses(Item.Properties props) {
		return lore(props, "item.delversrealm.from_bosses");
	}

	/** One of the weapons with controls of their own: a line about each of them, and blocks break in creative mode as well. */
	private static Item.Properties weapon(Item.Properties props, String name, int lines) {
		var blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
		// what swords are good at, except that those are no use in creative mode
		Tool tool = new Tool(List.of(
				Tool.Rule.minesAndDrops(HolderSet.direct(Blocks.COBWEB.builtInRegistryHolder()), 15.0f),
				Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.SWORD_INSTANTLY_MINES), Float.MAX_VALUE),
				Tool.Rule.overrideSpeed(blocks.getOrThrow(BlockTags.SWORD_EFFICIENT), 1.5f)
		), 1.0f, 2, true);
		Object[] keys = {Component.keybind("key.delversrealm.weapon_skill"), Component.keybind("key.delversrealm.weapon_second"), Component.keybind("key.delversrealm.weapon_third")};
		List<Component> lore = IntStream.rangeClosed(1, lines)
				.<Component>mapToObj(i -> Component.translatable("item.delversrealm." + name + ".lore" + i, keys).withStyle(ChatFormatting.GRAY)).toList();
		return props.component(DataComponents.TOOL, tool).component(DataComponents.LORE, new ItemLore(lore));
	}

	private static Item.Properties lore(Item.Properties props, String... keys) {
		return props.component(DataComponents.LORE, new ItemLore(Arrays.stream(keys)
				.map(key -> (Component) Component.translatable(key).withStyle(ChatFormatting.GRAY)).toList()));
	}

	public static void init() {
		ArmorSet.init();
		ArmorUpgradeRecipe.init();
		SunAltarMenu.init();
		ArmorEffects.init();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(GUIDE_BOOK);
			output.accept(DRILL_PICK_MK1);
			output.accept(DRILL_PICK_MK2);
			output.accept(DRILL_PICK_MK3);
			output.accept(ORE_RADAR);
			output.accept(ORE_RADAR_ADVANCED);
			output.accept(PORTABLE_STORAGE);
			output.accept(COMPANION_CONTRACT);
			output.accept(CONTRACT_WARRIOR);
			output.accept(CONTRACT_MINER);
			output.accept(CONTRACT_PRIEST);
			output.accept(EMPTY_CONTRACT);
			output.accept(PARTY_CHARTER);
			output.accept(CRYSTAL_KEY);
			output.accept(DUNGEON_KEY);
			output.accept(RUINS_DUNGEON_KEY);
			output.accept(CRYSTAL_DUNGEON_KEY);
			output.accept(EMBER_DUNGEON_KEY);
			output.accept(OCEAN_DUNGEON_KEY);
			output.accept(STORM_DUNGEON_KEY);
			output.accept(BLOOD_DUNGEON_KEY);
			output.accept(FORGOTTEN_KEY);
			output.accept(FORGOTTEN_DUNGEON_KEY);
			output.accept(ABYSS_KEY);
			output.accept(ABYSS_DUNGEON_KEY);
			output.accept(RECALL_STONE);
			output.accept(HEALING_INCENSE);
			output.accept(REVIVAL_FEATHER);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(DRILL_CORE);
			output.accept(MANA_CRYSTAL);
			output.accept(FORGOTTEN_TABLET);
			output.accept(ANCIENT_SHARD);
			output.accept(RUIN_SIGIL);
			output.accept(ROYAL_SEAL);
			output.accept(ABYSS_SHARD);
			output.accept(ABYSS_SIGIL);
			output.accept(THUNDER_CRYSTAL);
			output.accept(SUN_IRON);
			output.accept(UMBRAL_CRYSTAL);
			for (Item item : new Item[] {MOSSY_SHARD, MOSSY_CORE, CITADEL_CREST, EMBER_IRON, EMBER_CORE, FORGE_SPARK, MAUSOLEUM_SHARD, MAUSOLEUM_SOUL,
					COLOSSUS_HEART, THUNDER_BLADE, THUNDER_GUARD, THUNDER_HILT, SUN_BLADE, SUN_GUARD, SUN_HILT, UMBRAL_BLADE, UMBRAL_JOINT, UMBRAL_SHAFT,
					OCEAN_SCALE, TIDE_CORE, LEVIATHAN_PEARL, TRIDENT_PRONGS, TRIDENT_COLLAR, TRIDENT_SHAFT,
					STORM_SHARD, STORM_CORE, STORM_CREST, BLOOD_SHARD, BLOOD_CORE, REAPER_SKULL, VERDANT_LASH, VERDANT_CROWN, VERDANT_GRIP, PRISM_HEAD, PRISM_BAND, PRISM_HANDLE,
					TOMB_STEEL, SENTINEL_GEAR, WARDEN_CORE, SAND_BLADES, SAND_GUARDS, SAND_HILTS, MIST_THREAD, MIST_STRING, MIST_PEARL, MIST_LIMBS,
					PALE_HEARTWOOD, ASH_EMBER, ROYAL_CREST, KING_AXE_HEAD, KING_AXE_VORTEX, KING_AXE_HAFT,
					SOUL_IRON, MIRE_FANG, SOULFIRE_CLAWS, SOULFIRE_ORB, SOULFIRE_HAFT}) {
				output.accept(item);
			}
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(THUNDER_SWORD);
			output.accept(SUN_GREATSWORD);
			output.accept(UMBRAL_SCYTHE);
			output.accept(POSEIDON_TRIDENT);
			output.accept(VERDANT_WHIP);
			output.accept(PRISM_HAMMER);
			output.accept(SUN_SHARD);
			output.accept(ABYSS_SOUL);
			output.accept(SUN_CORE);
			output.accept(SUN_CROWN);
			output.accept(SUN_DISC);
			output.accept(SAND_KING_TWINBLADES);
			output.accept(MIST_LONGBOW);
			output.accept(WITHERED_KING_AXE);
			output.accept(SOULFIRE_STAFF);
			output.accept(ABYSS_CROWN);
			for (ArmorSet set : ArmorSet.values()) {
				set.items().forEach(output::accept);
			}
		});
	}

	private static Item themeKey(DungeonTheme theme) {
		String name = theme.id + "_dungeon_key";
		return register(name, props -> new DungeonKeyItem(theme, lore(props.stacksTo(16).rarity(Rarity.RARE), "item.delversrealm." + name + ".lore")));
	}

	/** A material or a part of a weapon: does nothing by itself but says where it comes from or what it becomes. */
	private static Item material(String name, int stack, Rarity rarity) {
		return register(name, props -> new Item(lore(props.stacksTo(stack).rarity(rarity), "item.delversrealm." + name + ".lore")));
	}

	private static Item registerDrill(String name, int radius, int durability, float speed,
			TagKey<Block> incorrectForDrops, Rarity rarity) {
		return register(name, props -> new DrillItem(
				props.durability(durability)
						.enchantable(15)
						.repairable(Items.DIAMOND)
						.rarity(rarity)
						.component(DataComponents.TOOL, drillTool(speed, incorrectForDrops)),
				radius));
	}

	/** One tool component covering pickaxe, axe, shovel and hoe blocks. */
	private static Tool drillTool(float speed, TagKey<Block> incorrectForDrops) {
		// Tags are not bound yet during item registration, so use the bootstrap lookup (as vanilla tools do).
		var blocks = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
		return new Tool(List.of(
				Tool.Rule.deniesDrops(blocks.getOrThrow(incorrectForDrops)),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_PICKAXE), speed),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_AXE), speed),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_SHOVEL), speed),
				Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_HOE), speed)
		), 1.0f, 1, true);
	}

	static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DelversRealm.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
	}
}
