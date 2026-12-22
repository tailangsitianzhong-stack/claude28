package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import com.delversrealm.companion.CompanionJob;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Function;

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
	public static final Item CRYSTAL_KEY = register("crystal_key", props -> new CrystalKeyItem(props.stacksTo(1).rarity(Rarity.UNCOMMON)));
	/** Dropped by mana crystal ore. The material for dungeon keys. */
	public static final Item MANA_CRYSTAL = register("mana_crystal", Item::new);

	/** Opens a dungeon at a sealed altar in the Crystal Caverns; used in the air it points to the nearest one. */
	public static final Item DUNGEON_KEY = register("dungeon_key", props -> new DungeonKeyItem(props.stacksTo(16).rarity(Rarity.RARE)));

	private ModItems() {}

	/** A line under the name that says where the item comes from. */
	private static Item.Properties fromBosses(Item.Properties props) {
		return props.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.delversrealm.from_bosses").withStyle(ChatFormatting.GRAY))));
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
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
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(DRILL_CORE);
			output.accept(MANA_CRYSTAL);
		});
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

	private static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DelversRealm.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
	}
}
