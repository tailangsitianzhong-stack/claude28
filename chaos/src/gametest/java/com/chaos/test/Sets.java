package com.chaos.test;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What is built for the scenes: the place of the skeleton, and a mine. The cave and its vault are the game's own. */
final class Sets {
	private Sets() {}

	private static void put(ServerLevel level, BlockPos at, BlockState what) {
		level.setBlock(at, what, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** Between 0 and 1, and much the same close by. */
	private static double noise(double x, double y, double z, int seed) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		int iz = (int) Math.floor(z);
		double sum = 0;
		for (int i = 0; i < 8; i++) {
			int dx = i & 1;
			int dy = i >> 1 & 1;
			int dz = i >> 2 & 1;
			double part = smooth(dx == 0 ? 1 - (x - ix) : x - ix) * smooth(dy == 0 ? 1 - (y - iy) : y - iy) * smooth(dz == 0 ? 1 - (z - iz) : z - iz);
			long h = (ix + dx) * 73856093L ^ (iy + dy) * 19349663L ^ (iz + dz) * 83492791L ^ seed * 2654435761L;
			h = (h ^ h >>> 15) * 0x2c1b3c6dL;
			h ^= h >>> 12;
			sum += part * ((h & 0xffff) / 65535.0);
		}
		return sum;
	}

	private static double smooth(double v) {
		return v * v * (3 - 2 * v);
	}

	private static BlockState rock(double x, double y, double z) {
		if (noise(x / 5, y / 4, z / 5, 1) > 0.72) {
			return Blocks.ANDESITE.defaultBlockState();
		}
		if (noise(x / 6, y / 5, z / 6, 2) > 0.76) {
			return Blocks.TUFF.defaultBlockState();
		}
		if (noise(x / 2.2, y / 2.2, z / 2.2, 3) > 0.80) {
			return Blocks.COAL_ORE.defaultBlockState();
		}
		if (noise(x / 2.0, y / 2.0, z / 2.0, 4) > 0.84) {
			return Blocks.IRON_ORE.defaultBlockState();
		}
		return Blocks.STONE.defaultBlockState();
	}

	/** A floor of dark stone with fire in its cracks, ribs all along it, and behind it the skull. */
	static void domain(ServerLevel level) {
		Place p = Place.DOMAIN;
		int wide = 58;
		for (int a = -wide; a <= wide; a++) {
			for (int c = -wide; c <= wide; c++) {
				double far = Math.hypot(a, c);
				if (far > wide) {
					continue;
				}
				double crack = Math.abs(noise(a / 6.0, 0, c / 6.0, 21) - 0.5);
				BlockState what = crack < 0.022 && far > 3 ? Blocks.MAGMA_BLOCK.defaultBlockState() : noise(a / 3.0, 0, c / 3.0, 22) > 0.68 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
						: noise(a / 2.0, 0, c / 2.0, 23) > 0.72 ? Blocks.BONE_BLOCK.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
				put(level, p.block(a, -1, c), what);
				put(level, p.block(a, -2, c), Blocks.BLACKSTONE.defaultBlockState());
			}
		}
		BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
		for (int c = -44; c <= 24; c += 11) { // the ribs
			for (double t = 0; t <= 1; t += 0.006) {
				double turned = Math.PI * (0.02 + 0.40 * t);
				double a = 25 * Math.cos(turned) + 2;
				double b = 27 * Math.sin(turned);
				double thick = 1.5 - 0.9 * t;
				for (double da = -thick; da <= thick; da += 0.5) {
					for (double dc = -thick; dc <= thick; dc += 0.5) {
						put(level, p.block(a + da, b, c + dc), bone);
						put(level, p.block(-a - da, b, c + dc), bone);
					}
				}
			}
		}
		for (int a = -5; a <= 5; a++) { // what the throne stands on
			for (int c = 6; c <= 14; c++) {
				put(level, p.block(a, 0, c), (c == 6 || Math.abs(a) == 5 ? Blocks.POLISHED_BLACKSTONE_BRICK_SLAB : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
			}
		}
	}

	/** How far the cave behind them goes to each side, that many blocks back; and how high its floor is there. */
	static int wide(int back) {
		return back < 0 ? 1 : back < 2 ? 2 : back < 5 ? 3 : back < 9 ? 4 : 5;
	}

	static int step(int back) {
		return back < 5 ? 0 : Math.min(5, (back - 3) / 2);
	}

	static void mine(ServerLevel level) {
		Place p = Place.MINE;
		for (int a = -12; a <= 12; a++) {
			for (int b = -5; b <= 14; b++) {
				for (int c = -40; c <= 14; c++) {
					int back = -c;
					int wide = wide(back);
					int step = step(back);
					int high = step + (back < 1 ? 3 : back < 5 ? 4 : 5);
					boolean open = c < 2 && back < 30 && Math.abs(a) <= wide && b >= step && b < high && noise(a / 2.0 + 9, b / 2.0, c / 2.0, 31) < (Math.abs(a) == wide || b == high - 1 ? 0.62 : 2);
					put(level, p.block(a, b, c), open ? Blocks.CAVE_AIR.defaultBlockState() : rock(a + 90, b + 90, c + 90));
				}
			}
		}
		for (int c = -4; c <= 12; c++) { // where they dig
			for (int a = -1; a <= 1; a++) {
				for (int b = -1; b <= 3; b++) {
					if (c >= 2 || b < 0) {
						put(level, p.block(a, b, c), Blocks.STONE.defaultBlockState());
					}
				}
			}
		}
		for (int[] ore : new int[][] {{0, 1, 2}, {-1, 1, 2}, {0, 1, 4}, {1, 2, 2}, {0, 0, 3}}) {
			put(level, p.block(ore[0], ore[1], ore[2]), Blocks.IRON_ORE.defaultBlockState());
		}
		put(level, p.block(2, 1, 0), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST));
		put(level, p.block(-5, 2, -5), rock(1, 2, -5));
		put(level, p.block(-4, 2, -5), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST));
		for (int c = -10; c > -28; c -= 6) {
			put(level, p.block(0, step(-c) + 3, c), Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 9));
		}
	}
}
