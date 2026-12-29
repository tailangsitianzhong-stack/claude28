package com.lastvillager;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The land twice, far from each other: as it was, and as it is afterwards. */
public final class Stage {
	/** So far to the east everything is burnt. */
	public static final int LATER = 4096;
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(-1304.5, 100, 2344.5), new Vec3(-1304.5 + LATER, 100, 2344.5), new Vec3(-1262.5 + LATER, 100, 2500.5)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		boolean later = x >= Terrain.X + LATER;
		BlockState state = later ? Terrain.later().get(new BlockPos(x - LATER, y, z)) : null;
		if (state == null) {
			state = Terrain.state(later ? x - LATER : x, y, z);
		}
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
