package com.housecat;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Open grassland, instead of everything else, for the film alone: when CAT_MEADOW is set. */
final class Plains {
	static final boolean ON = System.getenv("CAT_MEADOW") != null;
	private static final Block[] FLOWERS = {Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.AZURE_BLUET, Blocks.DANDELION};

	private Plains() {}

	/** 0 to 1, always the same for the same place. */
	private static double chance(int x, int z, int salt) {
		long h = x * 341873128712L + z * 132897987541L + salt * 7919L;
		h = (h ^ h >>> 31) * 0x7fb5d329728ea185L;
		h = (h ^ h >>> 27) * 0x81dadef4bc2dd44dL;
		return ((h ^ h >>> 33) >>> 11) / (double) (1L << 53);
	}

	private static double wave(double x, double z, double wide, int salt) {
		x /= wide;
		z /= wide;
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		double u = Mth.smoothstep(x - bx);
		double v = Mth.smoothstep(z - bz);
		return Mth.lerp2(u, v, chance(bx, bz, salt), chance(bx + 1, bz, salt), chance(bx, bz + 1, salt), chance(bx + 1, bz + 1, salt));
	}

	/** On what height one stands there: flat around the middle, hills further away. */
	private static int ground(int x, int z) {
		double far = Mth.clamp((Math.hypot(x - 18, z) - 14) / 60, 0, 1);
		return Terrain.GROUND + (int) Math.round(far * (wave(x, z, 34, 1) * 11 + wave(x, z, 13, 2) * 2.5 - 4.5));
	}

	static BlockState state(int x, int y, int z) {
		int ground = ground(x, z);
		if (y < ground) {
			return (y == ground - 1 ? Blocks.GRASS_BLOCK : y > ground - 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState();
		}
		int cx = Math.floorDiv(x, 18);
		int cz = Math.floorDiv(z, 18);
		if (y < ground + 14 && chance(cx, cz, 5) < 0.28) {
			// an oak
			int tx = cx * 18 + 4 + (int) (chance(cx, cz, 6) * 10);
			int tz = cz * 18 + 4 + (int) (chance(cx, cz, 7) * 10);
			if (Math.hypot(tx - 18, tz) > 38) {
				int up = y - ground(tx, tz);
				int trunk = 5 + (int) (chance(cx, cz, 8) * 2);
				int dx = Math.abs(x - tx);
				int dz = Math.abs(z - tz);
				if (dx == 0 && dz == 0 && up >= 0 && up < trunk) {
					return Blocks.OAK_LOG.defaultBlockState();
				}
				int wide = up == trunk - 3 || up == trunk - 2 ? 2 : up == trunk - 1 || up == trunk ? 1 : -1;
				if (dx <= wide && dz <= wide && !(dx == wide && dz == wide && (up == trunk || chance(x, z, y) < 0.5))) {
					return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
				}
			}
		}
		if (y == ground) {
			double patch = wave(x, z, 9, 3);
			if (chance(x, z, 9) < 0.02 + 0.2 * Math.max(0, patch - 0.62)) {
				return FLOWERS[(int) (wave(x, z, 11, 4) * 0.999 * FLOWERS.length)].defaultBlockState();
			}
			if (chance(x, z, 10) < 0.05 + 0.3 * Math.max(0, wave(x, z, 12, 11) - 0.45)) {
				return Blocks.SHORT_GRASS.defaultBlockState();
			}
		}
		return Blocks.AIR.defaultBlockState();
	}
}
