package com.doubletake;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A village on a cliff, as the game itself has made it. */
public final class Stage {
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(-9991.5, 100, -6372.5)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		BlockState state = Terrain.state(x, y, z);
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
