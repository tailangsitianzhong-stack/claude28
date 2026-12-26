package com.delversrealm.dungeon;

import com.delversrealm.block.ModBlocks;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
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
			() -> ModBlocks.BLOOD_CRYSTAL, () -> ModBlocks.BLOOD_CLUSTER, () -> Blocks.NETHER_WART_BLOCK),
	/** The three of the Forgotten Ruins, whose way leads over chasms: a tower full of gears under the overgrown city, */
	CLOCKTOWER("clocktower", ChatFormatting.GOLD,
			() -> new Block[] {Blocks.TUFF_BRICKS, Blocks.TUFF_BRICKS, Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF, Blocks.WAXED_WEATHERED_CUT_COPPER},
			() -> new Block[] {Blocks.POLISHED_TUFF, Blocks.POLISHED_TUFF, Blocks.POLISHED_TUFF, Blocks.WAXED_EXPOSED_CUT_COPPER},
			() -> Blocks.WAXED_CHISELED_COPPER, () -> Blocks.TUFF_BRICK_STAIRS, () -> Blocks.OCHRE_FROGLIGHT,
			() -> ModBlocks.AZURE_CRYSTAL, () -> ModBlocks.AZURE_CLUSTER, () -> Blocks.WAXED_WEATHERED_COPPER_GRATE),
	/** the galleries in which the kings under the dunes try whoever comes, */
	TOMB("tomb", ChatFormatting.YELLOW,
			() -> new Block[] {Blocks.CUT_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE},
			() -> new Block[] {Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE},
			() -> Blocks.CHISELED_SANDSTONE, () -> Blocks.SMOOTH_SANDSTONE_STAIRS, () -> Blocks.GLOWSTONE,
			() -> ModBlocks.AMBER_CRYSTAL, () -> ModBlocks.AMBER_CLUSTER, () -> Blocks.SAND),
	/** and the galleries of the wood in the mist, where nothing is what it seems. */
	MIST("mist", ChatFormatting.WHITE,
			() -> new Block[] {Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS,
					Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.RESIN_BRICKS},
			() -> new Block[] {Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_PLANKS, Blocks.PALE_OAK_PLANKS, Blocks.STRIPPED_PALE_OAK_WOOD},
			() -> Blocks.CHISELED_RESIN_BRICKS, () -> Blocks.PALE_OAK_STAIRS, () -> Blocks.SHROOMLIGHT,
			() -> ModBlocks.VIOLET_CRYSTAL, () -> Blocks.AMETHYST_CLUSTER, () -> Blocks.WATER),
	/** The three of the Abyssal Kingdom, whose way leads through riddles: the prison below its towers, */
	GAOL("gaol", ChatFormatting.BLUE,
			() -> new Block[] {ModBlocks.CRACKED_ABYSS_BRICKS, ModBlocks.CRACKED_ABYSS_BRICKS, ModBlocks.ABYSS_BRICKS, Blocks.DEEPSLATE_TILES},
			() -> new Block[] {Blocks.COBBLED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES},
			() -> Blocks.CHISELED_DEEPSLATE, () -> Blocks.POLISHED_DEEPSLATE_STAIRS, () -> ModBlocks.ABYSS_LAMP,
			() -> ModBlocks.ABYSS_CRYSTAL, () -> ModBlocks.ABYSS_CLUSTER, () -> Blocks.GRAVEL),
	/** the cathedral of coloured light, */
	CATHEDRAL("cathedral", ChatFormatting.LIGHT_PURPLE,
			() -> new Block[] {Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_BRICKS, Blocks.SMOOTH_QUARTZ},
			() -> new Block[] {ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_TILES, ModBlocks.ABYSS_TILES, Blocks.POLISHED_DEEPSLATE},
			() -> Blocks.CHISELED_QUARTZ_BLOCK, () -> Blocks.QUARTZ_STAIRS, () -> Blocks.SEA_LANTERN,
			() -> ModBlocks.VIOLET_CRYSTAL, () -> Blocks.AMETHYST_CLUSTER, () -> Blocks.PURPLE_STAINED_GLASS),
	/** and the palace whose lights were eaten. */
	PALACE("palace", ChatFormatting.DARK_PURPLE,
			() -> new Block[] {Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.SMOOTH_BASALT},
			() -> new Block[] {Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS},
			() -> Blocks.GILDED_BLACKSTONE, () -> Blocks.POLISHED_BLACKSTONE_STAIRS, () -> Blocks.CRYING_OBSIDIAN,
			() -> ModBlocks.ABYSS_CRYSTAL, () -> ModBlocks.ABYSS_CLUSTER, () -> Blocks.SCULK);

	/** What the altars of the Crystal Caverns lead to. Adding to this list changes the plan of every seed. */
	public static final List<DungeonTheme> ORDINARY = List.of(RUINS, CRYSTAL, EMBER, OCEAN, STORM, BLOOD);

	/** What the altars at the great ruins lead to, each in its own part of that realm. */
	public static final List<DungeonTheme> FORGOTTEN = List.of(CLOCKTOWER, TOMB, MIST);

	/** What the altars at the seal towers of the Abyssal Kingdom lead to (see {@link AbyssAltars}). */
	public static final List<DungeonTheme> DEEP = List.of(GAOL, CATHEDRAL, PALACE);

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

	public static Optional<DungeonTheme> byId(String id) {
		return Arrays.stream(values()).filter(theme -> theme.id.equals(id)).findFirst();
	}

	/** Whether it lies under the Forgotten Ruins: a way over chasms, to be walked without companions. */
	public boolean isForgotten() {
		return FORGOTTEN.contains(this);
	}

	/** Whether it lies under a seal tower of the Abyssal Kingdom: riddles between the fights, and companions may come along. */
	public boolean isDeep() {
		return DEEP.contains(this);
	}

	/** How many times as much its monsters can take as those of the first dungeons. */
	public double toughness() {
		return isDeep() ? 1.6 : isForgotten() ? 1.4 : this == STORM || this == BLOOD || this == ABYSS ? 1.25 : 1.0;
	}

	/** How many times as hard its monsters hit. */
	double force() {
		return isDeep() ? 1.35 : isForgotten() ? 1.2 : this == STORM || this == BLOOD || this == ABYSS ? 1.15 : 1.0;
	}

	public Component title() {
		return Component.translatable("dungeon.delversrealm." + id).withStyle(color);
	}

	Block wall(RandomSource random) {
		Block[] all = walls.get();
		return all[random.nextInt(all.length)];
	}

	Block[] floors() {
		return floors.get();
	}

	Block floor(RandomSource random) {
		Block[] all = floors.get();
		return all[random.nextInt(all.length)];
	}
}
