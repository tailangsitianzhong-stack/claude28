package com.doubletake;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The village, and east of its last houses the land breaks off and goes on seven blocks lower. */
public final class Stage {
	/** Where the scene is, from north to south; the first block that is lower there; and how much lower. */
	public static final int Z = 2342;
	public static final int EDGE = -1284;
	public static final int DEEP = 7;
	/** Where the player waits, unseen, while the scene plays around them. */
	public static final Vec3[] STANDS = {new Vec3(EDGE - 0.5, Terrain.GROUND + 16, Z)};

	private Stage() {}

	private static double soft(double from, double to, double x) {
		double u = Mth.clamp((x - from) / (to - from), 0, 1);
		return u * u * (3 - 2 * u);
	}

	/** Where it breaks off: as straight as a cliff ever is where one stands, and less so farther away. */
	private static int edge(int z) {
		double far = soft(3, 14, Math.abs(z - Z));
		return EDGE + (int) Math.round(far * (3.2 * Math.sin(z * 0.19 + 1) + 2.1 * Math.sin(z * 0.43) + 1.1 * Math.sin(z * 1.1)));
	}

	/** So much lower than it was. */
	private static int lower(int x, int z) {
		int out = x - edge(z);
		if (out < 0) {
			return 0;
		}
		double deep = DEEP * (1 - soft(26, 60, Math.abs(z - Z))) * (1 - soft(48, 95, out));
		if (out < 2 && Math.abs(z - Z) > 4) { // here and there something sticks out
			deep *= Math.sin(z * 0.7 + out * 2) > 0.45 ? 0.55 : 1;
		}
		return (int) Math.round(deep);
	}

	public static BlockState state(int x, int y, int z) {
		int up = y + lower(x, z);
		BlockState state = Terrain.state(x, up, z);
		if (state != null) {
			return state.is(Blocks.DIRT) && deep(x, up, z) ? rock(x, y, z) : state;
		}
		return rock(x, y, z);
	}

	/** Whether there are more than three blocks above it. */
	private static boolean deep(int x, int y, int z) {
		BlockState above = Terrain.state(x, y + 3, z);
		return above == null || above.is(Blocks.DIRT) || above.is(Blocks.GRASS_BLOCK) || above.is(Blocks.STONE);
	}

	/** What nobody has ever seen before. */
	private static BlockState rock(int x, int y, int z) {
		return Math.sin(x * 0.9 + y * 0.5) + Math.sin(y * 0.8 - z * 0.6) > 1.45 ? Blocks.ANDESITE.defaultBlockState() : Blocks.STONE.defaultBlockState();
	}
}
