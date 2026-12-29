package com.dreamhouse;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A field in front of a cave, looking west from there. The house will stand along x = 0 with its front to the east. */
public final class Stage {
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(12.5, Terrain.GROUND + 14, 0.5)};

	private Stage() {}

	public static BlockState state(int x, int y, int z) {
		BlockState state = Terrain.state(x, y, z);
		return state == null ? Blocks.STONE.defaultBlockState() : state;
	}
}
