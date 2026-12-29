package com.topfive;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** A quiet street under hills: it runs along x, driveways to the south, houses on the other side. */
final class Valley {
	/** Where they stand, how high they are, how wide, and whether they are yellow already. */
	private static final int[][] TREES = {{-25, -15, 7, 3, 0}, {-46, -13, 6, 2, 1}, {-52, 8, 6, 3, 1}, {-60, -13, 8, 3, 1}, {-40, -24, 8, 4, 0}, {-30, -26, 9, 3, 0}, {-10, -26, 9, 4, 0}, {-55, -28, 10, 4, 0}, {-38, 9, 8, 3, 1}, {-70, 8, 9, 4, 0},
			{-72, -20, 9, 4, 1}, {4, -24, 8, 3, 0}, {-18, -30, 10, 4, 0}, {-64, 12, 9, 4, 1}};
	/** Of the houses: from where along x, how wide, how far back, walls and roof. */
	private static final Object[][] HOUSES = {{-32, 14, -16, Blocks.LIGHT_GRAY_CONCRETE, Blocks.TUFF_BRICKS, Blocks.TUFF_BRICK_SLAB}, {-54, 16, -17, Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_SLAB},
			{-76, 16, -17, Blocks.BROWN_TERRACOTTA, Blocks.TUFF_BRICKS, Blocks.TUFF_BRICK_SLAB}, {-12, 15, -17, Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_SLAB}, {-100, 17, -17, Blocks.MUD_BRICKS, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_SLAB}};

	private Valley() {}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	/** How high the hills are there. */
	private static int hills(int x, int z) {
		double away = Math.max(Math.max(-x - 78, 0) * 0.55 + Math.max(-z - 40, 0) * 0.6, 0);
		double wave = 5 + 2.4 * Math.sin(x * 0.05 + 1) + 2 * Math.sin(z * 0.07 + x * 0.03) + 1.2 * Math.sin(x * 0.17 + z * 0.11);
		return (int) Math.round(Math.min(away * 0.55, 6 + wave * 1.15));
	}

	static BlockState at(int x, int y, int z) {
		int high = hills(x, z);
		if (y < high) {
			return of(y < high - 2 || y < -1 ? Blocks.STONE : high > 0 ? (x * 7 + z * 13 & 7) < 3 ? Blocks.PODZOL : Blocks.COARSE_DIRT : ground(x, z));
		}
		if (high > 0) {
			// woods, far away
			return y < high + 3 && Math.floorMod(x * 31 + z * 17, 7) == 0 ? of(Blocks.SPRUCE_LEAVES).setValue(LeavesBlock.PERSISTENT, true) : of(Blocks.AIR);
		}
		for (Object[] house : HOUSES) {
			BlockState state = house((int) house[0], (int) house[1], (int) house[2], (Block) house[3], (Block) house[4], (Block) house[5], x, y, z);
			if (state != null) {
				return state;
			}
		}
		for (int[] tree : TREES) {
			int dx = x - tree[0];
			int dz = z - tree[1];
			if (dx == 0 && dz == 0 && y < tree[2]) {
				return of(Blocks.OAK_LOG);
			}
			double up = y - tree[2] + 1;
			if (y > 1 && dx * dx + dz * dz + up * up * 0.8 < tree[3] * tree[3] + 0.8) {
				return tree[4] == 1 && Math.floorMod(x * 7 + y * 11 + z * 5, 9) < 2 ? of(Blocks.YELLOW_TERRACOTTA) : of(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
			}
		}
		// a hedge between two driveways, a pole, bushes
		if (x >= -20 && x < -11 && z >= 1 && z < 6 && y < (z == 1 || x == -12 ? 1 : 2)) {
			return of(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
		}
		if (x == -15 && z == -10 && y < 13) {
			return of(Blocks.DARK_OAK_FENCE);
		}
		if (z == -14 && y == 0 && Math.floorMod(x * 5, 13) < 4) {
			return of(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
		}
		return of(Blocks.AIR);
	}

	private static Block ground(int x, int z) {
		if (z >= 0) {
			return x < -11 && x >= -20 && z >= 1 || x < -30 && z > 2 || z > 14 ? Blocks.GRASS_BLOCK : Blocks.LIGHT_GRAY_CONCRETE_POWDER;
		}
		if (z >= -9) {
			return Blocks.LIGHT_GRAY_CONCRETE_POWDER;
		}
		return z >= -11 ? Blocks.SMOOTH_STONE : Blocks.GRASS_BLOCK;
	}

	private static BlockState house(int from, int wide, int front, Block wall, Block roof, Block slab, int x, int y, int z) {
		int in = x - from;
		int back = front - z;
		if (in < -1 || in > wide || back < -1 || back >= 9) {
			return null;
		}
		int halves = 6 + Math.min(in + 1, wide - in);
		boolean inside = in >= 0 && in < wide && back >= 0;
		if (y * 2 > halves) {
			return null;
		}
		if (y * 2 + 1 < halves) {
			if (!inside) {
				return null;
			}
			if (back == 0 && y < 2 && in >= wide - 5 && in < wide - 1) {
				return of(Blocks.WHITE_CONCRETE);
			}
			if (back == 0 && y == 1 && (in == 3 || in == 4)) {
				return of(Blocks.WHITE_STAINED_GLASS_PANE).setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
			}
			return of(back == 1 && y == 1 && (in == 3 || in == 4) ? Blocks.BLACK_CONCRETE : wall);
		}
		return halves % 2 == 0 ? of(slab).setValue(SlabBlock.TYPE, SlabType.BOTTOM) : inside ? of(roof) : of(slab).setValue(SlabBlock.TYPE, SlabType.TOP);
	}
}
