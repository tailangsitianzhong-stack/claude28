package com.housecat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A field at the edge of a forest, and a small house in it with its door to the west. */
public final class Stage {
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(18.5, Terrain.GROUND + 14, 0.5)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		if (Plains.ON) {
			return Plains.state(x, y, z);
		}
		BlockState state = House.BLOCKS.get(new BlockPos(x, y, z));
		if (state == null) {
			state = Terrain.state(x, y, z);
		}
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
