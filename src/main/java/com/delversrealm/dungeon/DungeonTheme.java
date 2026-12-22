package com.delversrealm.dungeon;

import com.delversrealm.block.ModBlocks;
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
			() -> ModBlocks.AMBER_CRYSTAL, () -> ModBlocks.AMBER_CLUSTER, () -> Blocks.MAGMA_BLOCK);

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
