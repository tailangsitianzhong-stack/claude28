package com.delversrealm.ruins;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** What ruins are built of and which guards wait in them, by biome. */
public enum RuinStyle {
	STONE(new Block[] {Blocks.STONE_BRICKS, Blocks.TUFF_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.TUFF_BRICKS},
			new Block[] {Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.POLISHED_TUFF},
			Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_TUFF, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
			Blocks.WAXED_WEATHERED_COPPER_BULB, Blocks.PACKED_MUD, Blocks.SUSPICIOUS_GRAVEL),
	SAND(new Block[] {Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE},
			new Block[] {Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE},
			Blocks.CHISELED_SANDSTONE, Blocks.CUT_RED_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB, Blocks.SANDSTONE_WALL,
			Blocks.WAXED_COPPER_BULB, Blocks.SAND, Blocks.SUSPICIOUS_SAND),
	MIST(new Block[] {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS},
			new Block[] {Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES},
			Blocks.CHISELED_DEEPSLATE, Blocks.RESIN_BRICKS, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_WALL,
			Blocks.WAXED_OXIDIZED_COPPER_BULB, Blocks.GRAVEL, Blocks.SUSPICIOUS_GRAVEL),
	/** All over the Abyssal Kingdom, whatever the biome. */
	ABYSS(new Block[] {ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.CRACKED_ABYSS_BRICKS},
			new Block[] {ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_BRICKS},
			ModBlocks.CHISELED_ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICK_STAIRS, ModBlocks.ABYSS_BRICK_SLAB, ModBlocks.ABYSS_BRICK_WALL,
			ModBlocks.ABYSS_LAMP, Blocks.SOUL_SOIL, Blocks.SUSPICIOUS_GRAVEL);

	private final Block[] bricks;
	private final Block[] tiles;
	final Block accent;
	final Block pillar;
	final Block stairs;
	final Block slab;
	final Block wall;
	private final Block light;
	/** The ground of the arena; nothing that trees grow on. */
	final Block soil;
	final Block suspicious;

	RuinStyle(Block[] bricks, Block[] tiles, Block accent, Block pillar, Block stairs, Block slab, Block wall, Block light, Block soil, Block suspicious) {
		this.bricks = bricks;
		this.tiles = tiles;
		this.accent = accent;
		this.pillar = pillar;
		this.stairs = stairs;
		this.slab = slab;
		this.wall = wall;
		this.light = light;
		this.soil = soil;
		this.suspicious = suspicious;
	}

	public static RuinStyle of(LevelReader level, BlockPos pos) {
		String biome = level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("");
		return switch (biome) {
			case "buried_dunes" -> SAND;
			case "silent_mistwood" -> MIST;
			case "ashen_waste", "pale_thicket", "sculk_fen" -> ABYSS;
			default -> STONE;
		};
	}

	BlockState brick(RandomSource random) {
		return bricks[random.nextInt(bricks.length)].defaultBlockState();
	}

	BlockState tile(RandomSource random) {
		return tiles[random.nextInt(tiles.length)].defaultBlockState();
	}

	BlockState light() {
		return light.defaultBlockState().trySetValue(BlockStateProperties.LIT, true);
	}

	/** Loot table of the chests that stand about. */
	String chest() {
		return this == ABYSS ? "chests/abyss_common" : "chests/ruin_common";
	}

	/** The trial spawner settings in data/delversrealm/trial_spawner/. */
	Identifier guards(String kind) {
		return this == ABYSS ? DelversRealm.id("abyss/" + kind) : DelversRealm.id("ruins/" + name().toLowerCase(Locale.ROOT) + "/" + kind);
	}
}
