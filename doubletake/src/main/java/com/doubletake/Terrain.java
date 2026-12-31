package com.doubletake;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The land as the game itself has made it, a village and all that is around it; what has been changed about it is in Stage. */
public final class Terrain {
	public static final int HIGH;
	public static final int WIDE;
	public static final int LONG;
	/** Its lowest, northernmost and westernmost block. */
	public static final int Y;
	public static final int Z;
	public static final int X;
	/** On what height one stands by the edge. */
	public static final int GROUND = 80;
	/** 0: ground that nobody sees, 1: air. */
	private static final BlockState[] STATES;
	/** How high one stands on a block, from its foot. */
	private static final Map<BlockState, Float> TOPS = new HashMap<>();
	/** Each column as runs from its lowest block up: where its first run is, how long each is and of what. */
	private static final int[] COLUMNS;
	private static final byte[] LENGTHS;
	private static final short[] IDS;

	static {
		try (InputStream file = Terrain.class.getResourceAsStream("/data/doubletake/stage/land.bin"); DataInputStream in = new DataInputStream(new GZIPInputStream(file))) {
			HIGH = in.readInt();
			LONG = in.readInt();
			WIDE = in.readInt();
			Y = in.readInt();
			Z = in.readInt();
			X = in.readInt();
			STATES = new BlockState[in.readInt() + 2];
			STATES[1] = Blocks.AIR.defaultBlockState();
			for (int i = 2; i < STATES.length; i++) {
				STATES[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, in.readUTF(), false).blockState();
			}
			byte[] counts = in.readNBytes(LONG * WIDE);
			COLUMNS = new int[counts.length + 1];
			for (int i = 0; i < counts.length; i++) {
				COLUMNS[i + 1] = COLUMNS[i] + (counts[i] & 0xff);
			}
			byte[] runs = in.readNBytes(COLUMNS[counts.length] * 3);
			LENGTHS = new byte[COLUMNS[counts.length]];
			IDS = new short[LENGTHS.length];
			for (int i = 0; i < LENGTHS.length; i++) {
				LENGTHS[i] = runs[i * 3];
				IDS[i] = (short) ((runs[i * 3 + 1] & 0xff) << 8 | runs[i * 3 + 2] & 0xff);
			}
		} catch (IOException | CommandSyntaxException e) {
			throw new IllegalStateException("the land cannot be read", e);
		}
	}

	private Terrain() {}

	private static int cell(int x, int y, int z) {
		y -= Y;
		z -= Z;
		x -= X;
		if (y < 0) {
			return 0;
		}
		if (y >= HIGH || z < 0 || z >= LONG || x < 0 || x >= WIDE) {
			return 1;
		}
		int column = z * WIDE + x;
		int up = 0;
		for (int run = COLUMNS[column]; run < COLUMNS[column + 1]; run++) {
			up += LENGTHS[run] & 0xff;
			if (y < up) {
				return IDS[run];
			}
		}
		return 1;
	}

	/** Null where there is ground that nobody sees. */
	public static BlockState state(int x, int y, int z) {
		return STATES[cell(x, y, z)];
	}

	private static float top(int x, int y, int z) {
		return TOPS.computeIfAbsent(Stage.state(x, y, z), state -> {
			VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
			return shape.isEmpty() || state.getBlock() instanceof DoorBlock ? 0 : (float) shape.max(Direction.Axis.Y);
		});
	}

	/** How high the ground is there on which one can stand, the nearest to that height. */
	public static double floor(double x, double z, double near) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		int by = Mth.floor(near + 0.5);
		for (int off = 0; off < 24; off++) {
			for (int y : new int[] {by - off, by + off}) {
				float top = top(bx, y - 1, bz);
				if (top > 0 && top(bx, y, bz) == 0 && top(bx, y + 1, bz) == 0) {
					return y - 1 + top;
				}
			}
		}
		return near;
	}

	/** The highest place there on which one can stand. */
	public static double top(double x, double z) {
		for (int y = Y + HIGH; y > Y; y--) {
			float top = top(Mth.floor(x), y - 1, Mth.floor(z));
			if (top > 0) {
				return y - 1 + top;
			}
		}
		return Y;
	}

	/** Whether that point is in something solid. */
	public static boolean solid(double x, double y, double z) {
		int by = Mth.floor(y);
		return y - by < top(Mth.floor(x), by, Mth.floor(z));
	}
}
