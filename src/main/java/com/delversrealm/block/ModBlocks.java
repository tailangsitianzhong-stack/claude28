package com.delversrealm.block;

import com.delversrealm.DelversRealm;
import com.delversrealm.item.Infusion;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Blocks of the Crystal Caverns. Their models, textures and loot come from tools/gen_crystal_caverns.py. */
public final class ModBlocks {
	/** The surface of an open gate; has no item. */
	public static final Block CRYSTAL_GATE = register("crystal_gate", CrystalGateBlock::new, BlockBehaviour.Properties.of()
			.noCollision().strength(-1.0f).sound(SoundType.GLASS).lightLevel(s -> 12).pushReaction(PushReaction.BLOCK).noLootTable(), false);

	public static final Block AZURE_CRYSTAL = crystal("azure_crystal", MapColor.COLOR_LIGHT_BLUE);
	public static final Block ROSE_CRYSTAL = crystal("rose_crystal", MapColor.COLOR_PINK);
	public static final Block VIOLET_CRYSTAL = crystal("violet_crystal", MapColor.COLOR_PURPLE);
	public static final Block AMBER_CRYSTAL = crystal("amber_crystal", MapColor.COLOR_ORANGE);
	public static final Block AZURE_CLUSTER = cluster("azure_cluster", MapColor.COLOR_LIGHT_BLUE);
	public static final Block ROSE_CLUSTER = cluster("rose_cluster", MapColor.COLOR_PINK);

	public static final Block AMBER_CLUSTER = cluster("amber_cluster", MapColor.COLOR_ORANGE);

	/** The red crystal of the Crimson Soul, from tools/gen_blood_crystal.py. */
	public static final Block BLOOD_CRYSTAL = crystal("blood_crystal", MapColor.COLOR_RED);
	public static final Block BLOOD_CLUSTER = cluster("blood_cluster", MapColor.COLOR_RED);
	public static final Block BLOOD_LAMP = register("blood_lamp", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
			.requiresCorrectToolForDrops().strength(1.5f).sound(SoundType.GLASS).lightLevel(s -> 15), true);

	/** Drops mana crystals, the material of the Crystal Caverns. */
	public static final Block MANA_CRYSTAL_ORE = register("mana_crystal_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 3.0f)
					.sound(SoundType.DEEPSLATE).lightLevel(s -> 5), true);
	public static final Block MANA_CRYSTAL_BLOCK = register("mana_crystal_block", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_CYAN).requiresCorrectToolForDrops().strength(5.0f, 6.0f).sound(SoundType.AMETHYST).lightLevel(s -> 14), true);

	/** Where sun shards strengthen arms and armour; data and textures come from tools/gen_sun.py. */
	public static final Block SUN_ALTAR = register("sun_altar", props -> new InfusionAltarBlock(Infusion.SUN, props), BlockBehaviour.Properties.of()
			.mapColor(MapColor.GOLD).requiresCorrectToolForDrops().strength(4.0f, 9.0f).sound(SoundType.STONE).noOcclusion().lightLevel(s -> s.getValue(InfusionAltarBlock.LIT) ? 14 : 8), true);
	/** The same with the souls of the abyss; from tools/gen_abyssal.py. */
	public static final Block ABYSS_ALTAR = register("abyss_altar", props -> new InfusionAltarBlock(Infusion.ABYSS, props), BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(4.0f, 9.0f).sound(SoundType.DEEPSLATE).noOcclusion().lightLevel(s -> s.getValue(InfusionAltarBlock.LIT) ? 14 : 8), true);
	public static final BlockEntityType<InfusionAltarBlockEntity> INFUSION_ALTAR_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
			DelversRealm.id("sun_altar"), FabricBlockEntityTypeBuilder.create(InfusionAltarBlockEntity::new, SUN_ALTAR, ABYSS_ALTAR).build());

	/** Ores of the new weapons, one in each dimension. Data and textures come from tools/gen_weapon_ores.py. */
	public static final Block THUNDER_CRYSTAL_ORE = register("thunder_crystal_ore", p -> new DropExperienceBlock(UniformInt.of(3, 7), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(4.5f, 3.0f)
					.sound(SoundType.DEEPSLATE).lightLevel(s -> 6), true);
	public static final Block SUN_IRON_ORE = register("sun_iron_ore", p -> new DropExperienceBlock(UniformInt.of(4, 8), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(4.0f, 3.0f)
					.sound(SoundType.STONE).lightLevel(s -> 4), true);
	public static final Block UMBRAL_CRYSTAL_ORE = register("umbral_crystal_ore", p -> new DropExperienceBlock(UniformInt.of(5, 10), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(5.0f, 3.0f)
					.sound(SoundType.DEEPSLATE).lightLevel(s -> 4), true);

	/** The surface of a gate into or out of a dungeon; has no item. Dungeon blocks come from tools/gen_dungeon.py. */
	public static final Block DUNGEON_GATE = register("dungeon_gate", DungeonGateBlock::new, BlockBehaviour.Properties.of()
			.noCollision().strength(-1.0f, 3600000.0f).sound(SoundType.GLASS).lightLevel(s -> 12).pushReaction(PushReaction.BLOCK).noLootTable(), false);
	/** Closes the doorways of a room while a fight is going on. */
	public static final Block DUNGEON_SEAL = register("dungeon_seal", Block::new, BlockBehaviour.Properties.of()
			.strength(-1.0f, 3600000.0f).sound(SoundType.AMETHYST).lightLevel(s -> 8).noOcclusion().isSuffocating((s, l, p) -> false)
			.isViewBlocking((s, l, p) -> false).pushReaction(PushReaction.BLOCK).noLootTable(), false);
	public static final Block DUNGEON_ALTAR = register("dungeon_altar", DungeonAltarBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE)
			.strength(-1.0f, 3600000.0f).sound(SoundType.DEEPSLATE).lightLevel(s -> s.getValue(DungeonAltarBlock.LIT) ? 14 : 9)
			.pushReaction(PushReaction.BLOCK).noLootTable(), false);

	/** Traps; breaking one in a dungeon only disarms it. */
	public static final Block SPIKE_TRAP = trap("spike_trap", DungeonTrapBlock.Spikes::new);
	public static final Block RUNE_PLATE = trap("rune_plate", DungeonTrapBlock.Plate::new);
	public static final Block DART_TRAP = trap("dart_trap", DungeonTrapBlock.Darts::new);
	public static final Block FLAME_VENT = trap("flame_vent", DungeonTrapBlock.Vent::new);
	public static final Block GEYSER_VENT = trap("geyser_vent", DungeonTrapBlock.Geyser::new);
	public static final Block CURRENT_VENT = trap("current_vent", DungeonTrapBlock.Current::new);
	public static final Block BOLT_PLATE = trap("bolt_plate", DungeonTrapBlock.Bolt::new);
	public static final Block ARC_COIL = trap("arc_coil", DungeonTrapBlock.Coil::new);
	public static final Block BLOOD_SPIKES = trap("blood_spikes", DungeonTrapBlock.BloodSpikes::new);
	public static final Block LEECH_CRYSTAL = register("leech_crystal", DungeonTrapBlock.Leech::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
			.strength(1.5f, 3600000.0f).sound(SoundType.AMETHYST).lightLevel(s -> s.getValue(DungeonTrapBlock.ARMED) ? 9 : 0).pushReaction(PushReaction.BLOCK).noLootTable(), false);

	/** Parts of the ways over the chasms under the Forgotten Ruins; none has an item. Their models come from tools/gen_dungeon.py. */
	public static final Block COURSE_STONE = register("course_stone", CourseBlock.Stone::new, course().noOcclusion().lightLevel(s ->
			s.getValue(CourseBlock.Stone.LOOK) == 1 ? 0 : s.getValue(CourseBlock.Stone.PHASE) == 2 ? 2 : 6), false);
	public static final Block BOUNCE_PAD = register("bounce_pad", CourseBlock.Pad::new, course().sound(SoundType.SLIME_BLOCK).lightLevel(s -> 8), false);
	public static final Block RISING_AIR = register("rising_air", CourseBlock.Draft::new, course().noCollision().noOcclusion(), false);
	public static final Block WAYPOINT_STELE = register("waypoint_stele", CourseBlock.Stele::new, course().noOcclusion().lightLevel(s -> 9), false);

	/** The surface of an open gate to the Forgotten Ruins; has no item. Blocks of the ruins come from tools/gen_forgotten_ruins.py. */
	public static final Block FORGOTTEN_GATE = register("forgotten_gate", ForgottenGateBlock::new, BlockBehaviour.Properties.of()
			.noCollision().strength(-1.0f).sound(SoundType.GLASS).lightLevel(s -> 12).pushReaction(PushReaction.BLOCK).noLootTable(), false);
	/** Drops ancient shards, the material of the Forgotten Ruins. */
	public static final Block ANCIENT_ORE = register("ancient_ore", p -> new DropExperienceBlock(UniformInt.of(4, 8), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(4.0f, 3.0f).sound(SoundType.STONE), true);

	/** The surface of an open gate to the Abyssal Kingdom; has no item. Blocks of the kingdom come from tools/gen_abyss_realm.py. */
	public static final Block ABYSS_GATE = register("abyss_gate", AbyssGateBlock::new, BlockBehaviour.Properties.of()
			.noCollision().strength(-1.0f).sound(SoundType.GLASS).lightLevel(s -> 9).pushReaction(PushReaction.BLOCK).noLootTable(), false);
	/** Drops abyss shards, the material of the Abyssal Kingdom. */
	public static final Block ABYSS_ORE = register("abyss_ore", p -> new DropExperienceBlock(UniformInt.of(5, 10), p),
			BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(5.0f, 3.0f).sound(SoundType.DEEPSLATE).lightLevel(s -> 4), true);
	public static final Block ABYSS_CRYSTAL = crystal("abyss_crystal", MapColor.COLOR_LIGHT_BLUE);
	public static final Block ABYSS_CLUSTER = cluster("abyss_cluster", MapColor.COLOR_LIGHT_BLUE);
	public static final Block ABYSS_BRICKS = register("abyss_bricks", Block::new, masonry(), true);
	public static final Block CRACKED_ABYSS_BRICKS = register("cracked_abyss_bricks", Block::new, masonry(), true);
	public static final Block CHISELED_ABYSS_BRICKS = register("chiseled_abyss_bricks", Block::new, masonry().lightLevel(s -> 3), true);
	public static final Block ABYSS_TILES = register("abyss_tiles", Block::new, masonry(), true);
	public static final Block ABYSS_BRICK_STAIRS = register("abyss_brick_stairs", p -> new StairBlock(ABYSS_BRICKS.defaultBlockState(), p), masonry(), true);
	public static final Block ABYSS_BRICK_SLAB = register("abyss_brick_slab", SlabBlock::new, masonry(), true);
	public static final Block ABYSS_BRICK_WALL = register("abyss_brick_wall", WallBlock::new, masonry().forceSolidOn(), true);
	public static final Block ABYSS_LAMP = register("abyss_lamp", Block::new, masonry().sound(SoundType.GLASS).lightLevel(s -> 15), true);

	private ModBlocks() {}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
			output.accept(AZURE_CRYSTAL);
			output.accept(ROSE_CRYSTAL);
			output.accept(VIOLET_CRYSTAL);
			output.accept(AMBER_CRYSTAL);
			output.accept(AZURE_CLUSTER);
			output.accept(ROSE_CLUSTER);
			output.accept(AMBER_CLUSTER);
			output.accept(BLOOD_CRYSTAL);
			output.accept(BLOOD_CLUSTER);
			output.accept(BLOOD_LAMP);
			output.accept(MANA_CRYSTAL_ORE);
			output.accept(MANA_CRYSTAL_BLOCK);
			output.accept(SUN_ALTAR);
			output.accept(ABYSS_ALTAR);
			output.accept(ANCIENT_ORE);
			output.accept(ABYSS_CRYSTAL);
			output.accept(ABYSS_CLUSTER);
			output.accept(ABYSS_ORE);
			output.accept(THUNDER_CRYSTAL_ORE);
			output.accept(SUN_IRON_ORE);
			output.accept(UMBRAL_CRYSTAL_ORE);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(output -> {
			for (Block block : new Block[] {ABYSS_BRICKS, CRACKED_ABYSS_BRICKS, ABYSS_BRICK_STAIRS, ABYSS_BRICK_SLAB, ABYSS_BRICK_WALL, CHISELED_ABYSS_BRICKS, ABYSS_TILES, ABYSS_LAMP}) {
				output.accept(block);
			}
		});
	}

	private static BlockBehaviour.Properties masonry() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLUE).requiresCorrectToolForDrops().strength(3.0f, 12.0f).sound(SoundType.DEEPSLATE_BRICKS);
	}

	private static Block crystal(String name, MapColor color) {
		return register(name, Block::new, BlockBehaviour.Properties.of().mapColor(color).strength(1.2f).requiresCorrectToolForDrops()
				.sound(SoundType.AMETHYST).lightLevel(s -> 10), true);
	}

	private static BlockBehaviour.Properties course() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0f, 3600000.0f).sound(SoundType.STONE).pushReaction(PushReaction.BLOCK).noLootTable();
	}

	private static Block trap(String name, Function<BlockBehaviour.Properties, Block> factory) {
		return register(name, factory, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5f, 3600000.0f).sound(SoundType.STONE)
				.pushReaction(PushReaction.BLOCK).noLootTable(), false);
	}

	private static Block cluster(String name, MapColor color) {
		return register(name, p -> new AmethystClusterBlock(7.0f, 10.0f, p), BlockBehaviour.Properties.of().mapColor(color).forceSolidOn()
				.noOcclusion().sound(SoundType.AMETHYST_CLUSTER).strength(0.8f).lightLevel(s -> 7).pushReaction(PushReaction.DESTROY), true);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties, boolean item) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, DelversRealm.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		if (item) {
			ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, DelversRealm.id(name));
			Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		}
		return block;
	}
}
