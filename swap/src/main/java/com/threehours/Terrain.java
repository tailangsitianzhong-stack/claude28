package com.threehours;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The village and the land around it, as the game itself has made them, written by tools/gen_village.py. Places are those of the dimension. */
public final class Terrain {
	public static final int HIGH;
	public static final int WIDE;
	public static final int LONG;
	/** Its lowest, northernmost and westernmost block. */
	public static final int Y;
	public static final int Z;
	public static final int X;
	private static final short[] CELLS;
	/** 0: ground that nobody sees, 1: air. */
	private static final BlockState[] STATES;
	private static final float[] TOPS;

	static {
		try (InputStream file = Terrain.class.getResourceAsStream("/data/threehours/stage/village.bin"); DataInputStream in = new DataInputStream(new GZIPInputStream(file))) {
			HIGH = in.readInt();
			LONG = in.readInt();
			WIDE = in.readInt();
			Y = in.readInt();
			Z = in.readInt();
			X = in.readInt();
			STATES = new BlockState[in.readInt() + 2];
			TOPS = new float[STATES.length];
			TOPS[0] = 1;
			STATES[1] = Blocks.AIR.defaultBlockState();
			for (int i = 2; i < STATES.length; i++) {
				STATES[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, in.readUTF(), false).blockState();
				VoxelShape shape = STATES[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
				TOPS[i] = shape.isEmpty() ? 0 : (float) shape.max(Direction.Axis.Y);
			}
			CELLS = new short[HIGH * LONG * WIDE];
			for (int i = 0; i < CELLS.length; i++) {
				CELLS[i] = in.readShort();
			}
		} catch (IOException | CommandSyntaxException e) {
			throw new IllegalStateException("the village cannot be read", e);
		}
	}

	private Terrain() {}

	private static int cell(int x, int y, int z) {
		y -= Y;
		z -= Z;
		x -= X;
		return y >= HIGH ? 1 : y < 0 || z < 0 || z >= LONG || x < 0 || x >= WIDE ? 0 : CELLS[(y * LONG + z) * WIDE + x];
	}

	/** Null where there is ground that nobody sees. */
	public static BlockState state(int x, int y, int z) {
		return STATES[cell(x, y, z)];
	}

	/** How high the ground is there on which one can stand, the nearest to that height. */
	public static double floor(double x, double z, double near) {
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		int by = Mth.floor(near + 0.5);
		for (int off = 0; off < 9; off++) {
			for (int y : new int[] {by - off, by + off}) {
				float top = TOPS[cell(bx, y - 1, bz)];
				if (top > 0 && TOPS[cell(bx, y, bz)] == 0 && TOPS[cell(bx, y + 1, bz)] == 0) {
					return y - 1 + top;
				}
			}
		}
		return near;
	}

	/** Whether that point is in something solid. */
	public static boolean rock(Vec3 at) {
		int y = Mth.floor(at.y);
		return at.y - y < TOPS[cell(Mth.floor(at.x), y, Mth.floor(at.z))];
	}
}
