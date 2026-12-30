package com.housecat;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** One room: the door in the west, a fire in the north, and the chests in the east. */
public final class House {
	private static final int Y = Terrain.GROUND;
	/** The lower half of the door; and the chest that is put in order. */
	public static final BlockPos DOOR = new BlockPos(13, Y, -1);
	public static final BlockPos CHEST = new BlockPos(22, Y, 2);
	static final Map<BlockPos, BlockState> BLOCKS = new HashMap<>();

	private House() {}

	private static BlockState of(String what) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, what, false).blockState();
		} catch (CommandSyntaxException e) {
			throw new IllegalArgumentException(what, e);
		}
	}

	private static void put(int x, int y, int z, String what) {
		BLOCKS.put(new BlockPos(x, Y + y, z), of(what));
	}

	private static void fill(int x0, int y0, int z0, int x1, int y1, int z1, String what) {
		BlockState state = of(what);
		for (BlockPos pos : BlockPos.betweenClosed(x0, Y + y0, z0, x1, Y + y1, z1)) {
			BLOCKS.put(pos.immutable(), state);
		}
	}

	static {
		// around it nothing that grows too high for the windows
		fill(4, 0, -9, 28, 9, 9, "air");
		fill(4, -1, -9, 28, -1, 9, "grass_block");
		for (int[] one : new int[][] {{11, 2}, {9, -5}, {7, 1}, {12, -6}, {8, 5}, {5, -3}, {16, -7}, {20, -6}}) {
			put(one[0], 0, one[1], (one[0] + one[1]) % 2 == 0 ? "short_grass" : "dandelion");
		}
		fill(9, -1, -1, 12, -1, -1, "dirt_path");
		put(12, -1, 0, "dirt_path");
		put(10, -1, 0, "dirt_path");
		put(8, -1, -2, "dirt_path");

		// the walls
		fill(13, -1, -4, 23, 4, 4, "oak_planks");
		fill(13, 0, -4, 23, 0, -4, "cobblestone");
		fill(13, 0, 4, 23, 0, 4, "cobblestone");
		fill(13, 0, -4, 13, 0, 4, "cobblestone");
		fill(23, 0, -4, 23, 0, 4, "cobblestone");
		fill(14, 0, -3, 22, 3, 3, "air");
		fill(14, -1, -3, 22, -1, 3, "spruce_planks");
		fill(14, 4, -3, 22, 4, 3, "spruce_planks");
		for (int x : new int[] {13, 23}) {
			for (int z : new int[] {-4, 4}) {
				fill(x, 0, z, x, 4, z, "spruce_log");
			}
			fill(x, 0, 1, x, 3, 1, "spruce_log");
		}
		fill(13, 0, -3, 13, 3, -3, "spruce_log");
		for (int x : new int[] {15, 20}) {
			fill(x, 0, -4, x, 3, -4, "spruce_log");
			fill(x, 4, -3, x, 4, 3, "spruce_log[axis=z]");
		}
		fill(13, 5, -5, 23, 5, 5, "spruce_slab");

		// the door, and beside it a window
		put(13, 0, -1, "oak_door[facing=east,half=lower,hinge=right,open=false]");
		put(13, 1, -1, "oak_door[facing=east,half=upper,hinge=right,open=false]");
		fill(13, 1, 2, 13, 2, 3, "glass_pane[north=true,south=true]");
		fill(21, 1, -4, 22, 2, -4, "glass_pane[east=true,west=true]");

		// the fire
		fill(16, 0, -5, 19, 4, -5, "bricks");
		fill(16, 0, -4, 19, 3, -4, "bricks");
		fill(17, -1, -4, 18, -1, -4, "netherrack");
		fill(17, 0, -4, 18, 0, -4, "fire");
		fill(17, 1, -4, 18, 1, -4, "air");
		fill(16, 2, -3, 19, 2, -3, "spruce_slab[type=top]");
		put(16, 3, -3, "potted_red_tulip");
		put(18, 3, -3, "candle[candles=3,lit=true]");
		put(19, 3, -3, "flower_pot");

		// what one has at home
		put(14, 0, -3, "barrel[facing=up]");
		put(14, 1, -3, "potted_fern");
		put(20, 0, -3, "crafting_table");
		put(21, 0, -3, "red_bed[facing=east,part=foot]");
		put(22, 0, -3, "red_bed[facing=east,part=head]");
		put(22, 0, 3, "barrel[facing=up]");
		put(22, 0, 2, "chest[facing=west]");
		put(22, 0, 1, "barrel[facing=west]");
		put(22, 2, 0, "lantern");
		put(22, 1, 3, "potted_fern");
		put(22, 0, 0, "barrel[facing=up]");
		put(22, 1, 0, "barrel[facing=west]");
		fill(14, 0, 3, 14, 1, 3, "bookshelf");
		put(15, 0, 3, "furnace[facing=north]");
		put(16, 0, 3, "smoker[facing=north]");
		// a rug where there is most room
		fill(16, 0, -1, 19, 0, 1, "red_carpet");
		fill(17, 0, 0, 18, 0, 0, "white_carpet");
		put(15, 3, 1, "lantern[hanging=true]");
		put(21, 3, -1, "lantern[hanging=true]");
	}
}
