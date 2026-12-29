package com.topfive;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Closed rooms without windows. What stands in them is not of blocks. */
final class Rooms {
	private Rooms() {}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private static BlockState light(int level) {
		return of(Blocks.LIGHT).setValue(LightBlock.LEVEL, level);
	}

	/** Twelve by twelve, five high, with a ceiling that is for the fan. */
	static BlockState fan(int x, int y, int z) {
		if (x < -7 || x > 6 || z < -7 || z > 6 || y > 5) {
			return of(Blocks.AIR);
		}
		if (y < 0) {
			return of(Blocks.SPRUCE_PLANKS);
		}
		if (y == 5) {
			return of(Blocks.WHITE_CONCRETE);
		}
		if (x == -7 || x == 6 || z == -7 || z == 6) {
			return of(Blocks.CLAY);
		}
		return y == 2 && Math.floorMod(x, 5) == 0 && Math.floorMod(z, 5) == 0 ? light(14) : of(Blocks.AIR);
	}

	/** A small one at night, with something blue high on its wall. */
	static BlockState walk(int x, int y, int z) {
		if (x < -5 || x > 4 || z < -4 || z > 5 || y > 4) {
			return of(Blocks.AIR);
		}
		if (y < 0) {
			return of(Blocks.LIGHT_GRAY_TERRACOTTA);
		}
		if (y == 4) {
			return of(Blocks.GRAY_CONCRETE);
		}
		if (x == -5 || x == 4 || z == -4 || z == 5) {
			return of(y < 3 ? Blocks.PURPLE_TERRACOTTA : Blocks.BLUE_TERRACOTTA);
		}
		return y == 1 && (z == 3 || z == -1) && (x == -3 || x == 2) ? light(15) : of(Blocks.AIR);
	}
}
