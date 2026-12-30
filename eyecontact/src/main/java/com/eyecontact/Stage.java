package com.eyecontact;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The village, the house by the water south of it, and what has been dug under that house. */
public final class Stage {
	/** Where the player waits, unseen, while the scene plays around them: all of it can be seen from there. */
	public static final Vec3[] STANDS = {new Vec3(-1292.5, 100, 2425.5)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		BlockState state = Mine.BLOCKS.get(new BlockPos(x, y, z));
		if (state == null) {
			state = Terrain.state(x, y, z);
		}
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
