package com.chaos.test;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What is built for the scenes: a cave with an old vault, the place of the skeleton, and a mine. */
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

	static void cave(ServerLevel level) {
		Place p = Place.CAVE;
		for (int a = -18; a <= 18; a++) {
			for (int b = -6; b <= 16; b++) {
				for (int c = -8; c <= 48; c++) {
					double wide = 3.2 + 2.6 * noise(c / 5.0, 0, 0, 6);
					double middle = 2.2 * (noise(c / 7.0, 3, 0, 7) - 0.5) * Math.min(1, Math.abs(c - 14) / 6.0);
					double high = 3.6 + 2.8 * noise(c / 4.0, 0, a / 4.0, 8);
					double off = (a - middle) / wide;
					boolean open = c > -5 && c < 24 && b >= 0 && (Math.abs(a) < 2 && b < 3 || off * off + Math.pow(b / high, 2) < 1 + 0.35 * (noise(a / 2.0, b / 2.0, c / 2.0, 9) - 0.5));
					put(level, p.block(a, b, c), open ? Blocks.CAVE_AIR.defaultBlockState() : b == -1 && noise(a / 3.0, 0, c / 3.0, 10) > 0.7 ? Blocks.GRAVEL.defaultBlockState() : rock(a + 50, b + 50, c + 50));
				}
			}
		}
		// the vault behind it, broken open to the cave
		Random random = new Random(2);
		for (int a = -5; a <= 5; a++) {
			for (int b = -1; b <= 6; b++) {
				for (int c = 23; c <= 34; c++) {
					boolean wall = Math.abs(a) == 5 || b == -1 || b == 6 || c == 23 || c == 34;
					boolean broken = c == 23 && b >= 0 && Math.abs(a) + 0.6 * b < 3.9 + random.nextDouble();
					BlockState stones = (random.nextInt(5) < 3 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
					put(level, p.block(a, b, c), wall && !broken ? stones : Blocks.CAVE_AIR.defaultBlockState());
				}
			}
		}
		for (int[] web : new int[][] {{-4, 5, 24}, {4, 5, 33}, {-4, 4, 33}, {4, 5, 25}, {-3, 5, 33}, {4, 0, 24}}) {
			put(level, p.block(web[0], web[1], web[2]), Blocks.COBWEB.defaultBlockState());
		}
		for (double[] torch : new double[][] {{0, 2, 3}, {0, 2, 13}}) { // somebody has been here
			for (int side : new int[] {-1, 1}) {
				for (int a = 0; a < 12; a++) {
					if (side == (torch[2] < 8 ? 1 : -1) && !level.getBlockState(p.block(side * a, torch[1], torch[2])).isAir()) {
						put(level, p.block(side * (a - 1), torch[1], torch[2]), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST));
						break;
					}
				}
			}
		}
		for (int c : new int[] {0, 7, 18, 22}) {
			put(level, p.block(0, 2, c), Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, c > 17 ? 9 : 10));
		}
		for (int a = -9; a <= 9; a++) { // drops of stone, and lichen that shines
			for (int c = -4; c < 23; c++) {
				for (int b = 3; b < 14; b++) {
					if (level.getBlockState(p.block(a, b, c)).isAir() && !level.getBlockState(p.block(a, b + 1, c)).isAir()) {
						double chance = noise(a * 3.7, 1, c * 3.7, 12);
						if (chance > 0.74) {
							put(level, p.block(a, b, c), Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
						} else if (chance < 0.17) {
							put(level, p.block(a, b, c), Blocks.GLOW_LICHEN.defaultBlockState().setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(Direction.UP), true));
						}
						break;
					}
				}
			}
		}
		for (int a : new int[] {-3, 3}) {
			put(level, p.block(a, 3, 27), Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 11));
		}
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
		String[] face = {"........", "........", ",......,", "........", ".##..##.", "...,,...", ".######.", "........"};
		int big = 3;
		for (int i = 0; i < 8 * big; i++) {
			for (int j = 0; j < 8 * big; j++) {
				for (int depth = 0; depth < 8; depth++) {
					char pixel = face[j / big].charAt(i / big);
					boolean eye = j / big == 4 && pixel == '#';
					BlockState what = pixel == '#' ? (eye && depth == 1 ? Blocks.REDSTONE_BLOCK : Blocks.BLACK_CONCRETE).defaultBlockState()
							: pixel == ',' ? Blocks.BLACK_CONCRETE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState();
					if (pixel == '#' && depth == 0) {
						continue; // the eyes and the mouth lie deeper
					}
					put(level, p.block(i - 4 * big + 0.5, 8 * big - 1 - j, 34 + depth), what);
				}
			}
		}
		for (int a = -2; a <= 2; a++) { // what the skeleton stands on
			for (int c = 7; c <= 9; c++) {
				put(level, p.block(a, 0, c), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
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
