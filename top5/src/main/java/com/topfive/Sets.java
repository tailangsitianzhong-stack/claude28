package com.topfive;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Where the pictures are taken: one place after another, too far apart to see one from the next. */
public final class Sets {
	/** Attack, fly, walk, dance, dinner, stroll. */
	public static final int MANY = 6;
	public static final int APART = 1024;
	/** Where one stands. */
	public static final int FLOOR = 64;
	static final int LOW = FLOOR - 8;
	static final int HIGH = FLOOR + 56;

	private Sets() {}

	/** The middle of a place. */
	public static int x(int set) {
		return set * APART;
	}

	static BlockState state(int x, int y, int z) {
		int set = Math.floorDiv(x + APART / 2, APART);
		if (set < 0 || set >= MANY) {
			return Blocks.AIR.defaultBlockState();
		}
		return state(set, x - x(set), y - FLOOR, z);
	}

	private static BlockState state(int set, int x, int y, int z) {
		if (set == 0) {
			return Suburb.at(x, y, z);
		}
		if (set == 1) {
			return Rooms.fan(x, y, z);
		}
		if (set == 2) {
			return Rooms.walk(x, y, z);
		}
		if (set == 5) {
			return Valley.at(x, y, z);
		}
		return y < 0 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
	}
}
