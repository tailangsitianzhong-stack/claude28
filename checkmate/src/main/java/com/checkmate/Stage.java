package com.checkmate;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A field, and on it two chairs that face each other. The table between them is not of blocks. */
public final class Stage {
	/** The middle of the table. */
	public static final double X = 22;
	public static final double Z = 0.5;
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(X, Terrain.GROUND + 14, Z)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		if (y == Terrain.GROUND && z == 0 && (x == 23 || x == 20)) {
			return Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, x == 23 ? Direction.EAST : Direction.WEST);
		}
		if (y >= Terrain.GROUND && y < Terrain.GROUND + 3 && x >= 19 && x <= 24 && z >= -2 && z <= 2) {
			return Blocks.AIR.defaultBlockState(); // nothing grows through the table
		}
		BlockState state = Terrain.state(x, y, z);
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
