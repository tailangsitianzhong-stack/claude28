package com.eyecontact;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Where all the tunnels of a branch mine come together, with what is kept there and the stairs up to the house; and far off one that has found something. */
public final class Mine {
	/** The middle of the room; one stands on that height. */
	public static final BlockPos HUB = new BlockPos(-1262, 48, 2478);
	/** Where somebody digs. */
	public static final BlockPos END = new BlockPos(-1310, 48, 2470);
	static final Map<BlockPos, BlockState> BLOCKS = new HashMap<>();

	private Mine() {}

	private static BlockState of(String what) {
		try {
			return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, what, false).blockState();
		} catch (CommandSyntaxException e) {
			throw new IllegalArgumentException(what, e);
		}
	}

	private static double hash(int x, int y, int z, int seed) {
		long n = x * 73428767L ^ y * 9122719L ^ z * 43828147L ^ seed * 83492791L;
		n = (n ^ n >>> 13) * 1274126177L;
		n ^= n >>> 16;
		return (n & 0xffff) / 65536.0;
	}

	/** Noise without edges. */
	private static double soft(double x, double y, double z, int seed) {
		int ix = Mth.floor(x);
		int iy = Mth.floor(y);
		int iz = Mth.floor(z);
		double sum = 0;
		for (int i = 0; i < 8; i++) {
			int a = i & 1;
			int b = i >> 1 & 1;
			int c = i >> 2;
			sum += hash(ix + a, iy + b, iz + c, seed) * (a == 1 ? x - ix : 1 - x + ix) * (b == 1 ? y - iy : 1 - y + iy) * (c == 1 ? z - iz : 1 - z + iz);
		}
		return sum;
	}

	/** What the rock is made of, as deep down as this. */
	private static String rock(int x, int y, int z, boolean deep) {
		double what = soft(x / 3.5, y / 3.5, z / 3.5, 1);
		double ore = soft(x / 1.8, y / 1.8, z / 1.8, 2);
		if (ore > 0.8) {
			String[] ores = {"coal_ore", "iron_ore", "coal_ore", "redstone_ore", "copper_ore"};
			String one = ores[(int) (hash(x >> 2, y >> 2, z >> 2, 3) * ores.length)];
			return deep ? "deepslate_" + one : one;
		}
		return deep ? what > 0.74 ? "tuff" : "deepslate" : what > 0.75 ? "andesite" : what < 0.25 ? "granite" : what < 0.29 ? "gravel" : "stone";
	}

	private static void put(BlockPos from, int x, int y, int z, String what) {
		BLOCKS.put(from.offset(x, y, z), of(what));
	}

	private static void dig(BlockPos from, int x0, int y0, int z0, int x1, int y1, int z1) {
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(x0, y0, z0), from.offset(x1, y1, z1))) {
			BLOCKS.put(pos.immutable(), Blocks.AIR.defaultBlockState());
		}
	}

	private static void rocks(BlockPos from, int x0, int y0, int z0, int x1, int y1, int z1, boolean deep) {
		for (BlockPos pos : BlockPos.betweenClosed(from.offset(x0, y0, z0), from.offset(x1, y1, z1))) {
			BLOCKS.put(pos.immutable(), of(rock(pos.getX(), pos.getY(), pos.getZ(), deep)));
		}
	}

	static {
		rocks(HUB, -26, -4, -20, 26, 14, 26, false);
		dig(HUB, -5, 0, -4, 5, 3, 6);
		// what nobody has bothered to take away
		for (int[] one : new int[][] {{-5, 3, -4}, {-5, 3, -3}, {5, 3, 6}, {-5, 3, 6}, {-5, 2, 6}}) {
			put(HUB, one[0], one[1], one[2], "stone");
		}
		for (int x = -5; x <= 5; x++) {
			for (int z = -4; z <= 6; z++) {
				if (soft(x / 2.2, 0, z / 2.2, 5) > 0.56) {
					put(HUB, x, -1, z, "cobblestone");
				}
			}
		}
		// the stairs up, along the wall
		for (int i = 0; i < 13; i++) {
			dig(HUB, i, i, -5, i, i + 3, -4);
			for (int z = -5; z <= -4; z++) {
				put(HUB, i, i, z, "cobblestone_stairs[facing=east]");
				for (int y = 0; y < Math.min(i, 4); y++) {
					put(HUB, i, y, z, "cobblestone");
				}
			}
		}
		for (int i = 6; i < 13; i += 5) {
			put(HUB, i, i + 2, -5, "wall_torch[facing=south]");
		}
		// one tunnel after another
		for (int side = -1; side <= 1; side += 2) {
			dig(HUB, side * 6, 0, 1, side * 22, 1, 1);
			for (int i = 9; i < 22; i += 3) {
				dig(HUB, side * i, 0, -9, side * i, 1, 12);
			}
			for (int i = 7; i < 22; i += 6) {
				put(HUB, side * i, 0, 1, "torch");
			}
		}
		dig(HUB, -5, 0, -5, -5, 1, -18);
		put(HUB, -5, 0, -8, "torch");
		dig(HUB, 0, 0, 7, 0, 1, 20);
		// what is kept here
		for (int y = 0; y < 2; y++) {
			put(HUB, -4, y, -4, "chest[facing=south,type=right]");
			put(HUB, -3, y, -4, "chest[facing=south,type=left]");
		}
		put(HUB, -2, 0, -4, "crafting_table");
		// and under the stairs
		put(HUB, 2, 0, -4, "furnace[facing=south,lit=true]");
		put(HUB, 2, 1, -4, "furnace[facing=south,lit=false]");
		put(HUB, 3, 0, -4, "furnace[facing=south,lit=true]");
		put(HUB, 3, 1, -4, "barrel[facing=south]");
		put(HUB, 3, 2, -4, "barrel[facing=south]");
		put(HUB, 5, 0, -1, "barrel[facing=up]");
		put(HUB, -5, 0, -1, "chest[facing=east,type=single]");
		put(HUB, -5, 0, 3, "cobblestone");
		put(HUB, -5, 1, 3, "cobblestone");
		put(HUB, -5, 0, 4, "cobblestone");
		// and light
		put(HUB, -2, 2, -4, "wall_torch[facing=south]");
		put(HUB, 0, 2, -5, "wall_torch[facing=south]");
		put(HUB, 3, 5, -5, "wall_torch[facing=south]");
		for (int x : new int[] {-3, 3}) {
			put(HUB, x, 2, 6, "wall_torch[facing=north]");
		}
		for (int z : new int[] {-1, 4}) {
			put(HUB, -5, 2, z, "wall_torch[facing=east]");
			put(HUB, 5, 2, z, "wall_torch[facing=west]");
		}

		for (int x = -4; x <= 3; x += 7) {
			put(HUB, x, 3, 2, "lantern[hanging=true]");
		}
		put(HUB, -4, 2, -4, "torch");
		put(HUB, -5, 0, 5, "torch");
		put(HUB, 5, 0, 5, "torch");

		// high grass right in front of the cameras
		for (int y = 0; y < 2; y++) {
			for (int x = 0; x < 6; x++) {
				for (int z = 0; z < 4; z++) {
					BLOCKS.put(new BlockPos(-1270 + x, 76 + y, 2505 + z), of("air"));
					BLOCKS.put(new BlockPos(-1304 + x, 80 + y, 2352 + z), of("air"));
				}
			}
		}

		// a wider window for the house, and the lamp not in front of it
		BLOCKS.put(new BlockPos(-1276, 78, 2512), of("air"));
		BLOCKS.put(new BlockPos(-1276, 78, 2514), of("lantern[hanging=true]"));
		for (int y = 77; y <= 78; y++) {
			BLOCKS.put(new BlockPos(-1275, y, 2508), of("glass"));
			BLOCKS.put(new BlockPos(-1274, y, 2508), of("glass"));
		}

		// and somebody who has found diamonds
		rocks(END, -6, -4, -8, 16, 8, 8, true);
		dig(END, 0, 0, -1, 9, 2, 1);
		dig(END, 1, 0, -2, 7, 3, 5);
		dig(END, 9, 0, 0, 16, 1, 0);
		for (int[] one : new int[][] {{-1, 0, 0}, {-1, 1, 0}, {-1, 1, -1}, {-1, 2, 0}, {-1, 1, 1}, {0, 2, -2}, {1, 1, -3}, {0, 1, -2}, {2, 1, -3}, {2, 2, -3}}) {
			put(END, one[0], one[1], one[2], "deepslate_diamond_ore");
		}
		put(END, 3, 1, -2, "wall_torch[facing=south]");
		put(END, 6, 1, -2, "wall_torch[facing=south]");
		put(END, 1, 0, 5, "torch");
		put(END, 7, 0, 5, "torch");
		put(END, 7, 0, 2, "torch");
		put(END, 0, 0, 1, "torch");
		put(END, 5, 0, 5, "torch");
		put(END, 3, 0, 5, "torch");
	}
}
