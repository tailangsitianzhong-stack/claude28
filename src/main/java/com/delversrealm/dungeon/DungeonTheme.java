package com.delversrealm.dungeon;

import com.delversrealm.block.ModBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** What a dungeon is built of. Blocks listed several times are used more often. */
public enum DungeonTheme {
	RUINS("ruins", ChatFormatting.GREEN,
			() -> new Block[] {Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS},
			() -> new Block[] {Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE, Blocks.MOSSY_COBBLESTONE},
			() -> Blocks.CHISELED_STONE_BRICKS, () -> Blocks.STONE_BRICK_STAIRS, () -> Blocks.VERDANT_FROGLIGHT,
			() -> ModBlocks.AZURE_CRYSTAL, () -> ModBlocks.AZURE_CLUSTER, () -> Blocks.WATER),
	CRYSTAL("crystal", ChatFormatting.LIGHT_PURPLE,
			() -> new Block[] {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS},
			() -> new Block[] {Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES},
			() -> ModBlocks.VIOLET_CRYSTAL, () -> Blocks.DEEPSLATE_BRICK_STAIRS, () -> Blocks.PEARLESCENT_FROGLIGHT,
			() -> ModBlocks.ROSE_CRYSTAL, () -> ModBlocks.ROSE_CLUSTER, () -> Blocks.WATER),
	EMBER("ember", ChatFormatting.GOLD,
			() -> new Block[] {Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.NETHER_BRICKS},
			() -> new Block[] {Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.SMOOTH_BASALT},
			() -> Blocks.CHISELED_POLISHED_BLACKSTONE, () -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, () -> Blocks.OCHRE_FROGLIGHT,
			() -> ModBlocks.AMBER_CRYSTAL, () -> ModBlocks.AMBER_CLUSTER, () -> Blocks.MAGMA_BLOCK),
	/** The castle of the Abyssal Kingdom; never a dungeon under an ordinary altar. */
	ABYSS("abyss", ChatFormatting.AQUA,
			() -> new Block[] {ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, ModBlocks.CRACKED_ABYSS_BRICKS},
			() -> new Block[] {ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_BRICKS, ModBlocks.CRACKED_ABYSS_BRICKS},
			() -> ModBlocks.CHISELED_ABYSS_BRICKS, () -> ModBlocks.ABYSS_BRICK_STAIRS, () -> ModBlocks.ABYSS_LAMP,
			() -> ModBlocks.ABYSS_CRYSTAL, () -> ModBlocks.ABYSS_CLUSTER, () -> Blocks.SOUL_SAND),
	/** A temple at the bottom of the sea. After the others because blocks remember a theme by its number. */
	OCEAN("ocean", ChatFormatting.DARK_AQUA,
			() -> new Block[] {Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.PRISMARINE, Blocks.DARK_PRISMARINE},
			() -> new Block[] {Blocks.POLISHED_TUFF, Blocks.POLISHED_TUFF, Blocks.TUFF_BRICKS, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE},
			() -> Blocks.WAXED_OXIDIZED_CHISELED_COPPER, () -> Blocks.PRISMARINE_BRICK_STAIRS, () -> Blocks.SEA_LANTERN,
			() -> ModBlocks.AZURE_CRYSTAL, () -> ModBlocks.AZURE_CLUSTER, () -> Blocks.WATER),
	/** A temple in which lightning is kept: harder than the others. */
	STORM("storm", ChatFormatting.BLUE,
			() -> new Block[] {Blocks.PURPUR_BLOCK, Blocks.PURPUR_BLOCK, Blocks.PURPUR_BLOCK, Blocks.PURPUR_PILLAR},
			() -> new Block[] {Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES},
			() -> Blocks.WAXED_CHISELED_COPPER, () -> Blocks.WAXED_CUT_COPPER_STAIRS, () -> Blocks.PEARLESCENT_FROGLIGHT,
			() -> ModBlocks.VIOLET_CRYSTAL, () -> Blocks.AMETHYST_CLUSTER, () -> Blocks.WAXED_COPPER_GRATE),
	/** Catacombs in which red crystal drinks the life of whoever comes: as hard as the storm temple. */
	BLOOD("blood", ChatFormatting.DARK_RED,
			() -> new Block[] {Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS},
			() -> new Block[] {Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_BRICKS},
			() -> Blocks.BONE_BLOCK, () -> Blocks.RED_NETHER_BRICK_STAIRS, () -> ModBlocks.BLOOD_LAMP,
			() -> ModBlocks.BLOOD_CRYSTAL, () -> ModBlocks.BLOOD_CLUSTER, () -> Blocks.NETHER_WART_BLOCK);

	/** What the altars of the Crystal Caverns lead to. Adding to this list changes the plan of every seed. */
	public static final List<DungeonTheme> ORDINARY = List.of(RUINS, CRYSTAL, EMBER, OCEAN, STORM, BLOOD);

	public final String id;
	public final ChatFormatting color;
	private final Supplier<Block[]> walls;
	private final Supplier<Block[]> floors;
	public final Supplier<Block> accent;
	public final Supplier<Block> stairs;
	public final Supplier<Block> light;
	public final Supplier<Block> crystal;
	public final Supplier<Block> cluster;
	/** Fills the sunken pools. */
	public final Supplier<Block> pool;

	DungeonTheme(String id, ChatFormatting color, Supplier<Block[]> walls, Supplier<Block[]> floors, Supplier<Block> accent, Supplier<Block> stairs,
			Supplier<Block> light, Supplier<Block> crystal, Supplier<Block> cluster, Supplier<Block> pool) {
		this.id = id;
		this.color = color;
		this.walls = walls;
		this.floors = floors;
		this.accent = accent;
		this.stairs = stairs;
		this.light = light;
		this.crystal = crystal;
		this.cluster = cluster;
		this.pool = pool;
	}

	/** How many times as much its monsters can take as those of the first dungeons. */
	public double toughness() {
		return this == STORM || this == BLOOD || this == ABYSS ? 1.25 : 1.0;
	}

	/** How many times as hard its monsters hit. */
	double force() {
		return this == STORM || this == BLOOD || this == ABYSS ? 1.15 : 1.0;
	}

	public Component title() {
		return Component.translatable("dungeon.delversrealm." + id).withStyle(color);
	}

	Block wall(RandomSource random) {
		Block[] all = walls.get();
		return all[random.nextInt(all.length)];
	}

	Block floor(RandomSource random) {
		Block[] all = floors.get();
		return all[random.nextInt(all.length)];
	}
}
