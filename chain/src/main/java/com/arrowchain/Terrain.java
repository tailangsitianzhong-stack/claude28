package com.arrowchain;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Two pieces of land as the game itself has made them, a cave and a shore of the nether, written by tools/gen_terrain.py. The nether lies above
 * the cave, so that its portal is right over the cave's.
 */
public final class Terrain {
	/** How far the nether is above the cave, and how far ahead both portals are. */
	public static final int ABOVE = 50;
	public static final int GATE = 22;
	/** Anything higher up than this is in the nether. */
	private static final int BETWEEN = 32;

	public static final Terrain CAVE = read("cave", 0, 0);
	public static final Terrain NETHER = read("nether", ABOVE, GATE);

	/** Where the first of its blocks is on the stage, and how many there are. */
	public final int up;
	public final int right;
	public final int ahead;
	public final int high;
	public final int wide;
	public final int far;
	private final byte[] cells;
	/** 0: rock of which only the outside is kept, 1: air. */
	private final BlockState[] states;
	private final boolean[] solid;

	private Terrain(DataInputStream in, int above, int gate) throws IOException, CommandSyntaxException {
		high = in.readInt();
		wide = in.readInt();
		far = in.readInt();
		up = in.readInt() + above;
		right = in.readInt();
		ahead = in.readInt() + gate;
		states = new BlockState[in.readInt() + 2];
		solid = new boolean[states.length];
		solid[0] = true;
		states[1] = Blocks.AIR.defaultBlockState();
		for (int i = 2; i < states.length; i++) {
			states[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, in.readUTF(), false).blockState();
			solid[i] = !states[i].getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
		}
		cells = in.readAllBytes();
	}

	private static Terrain read(String name, int above, int gate) {
		try (InputStream file = Terrain.class.getResourceAsStream("/data/arrowchain/stage/" + name + ".bin"); DataInputStream in = new DataInputStream(new GZIPInputStream(file))) {
			return new Terrain(in, above, gate);
		} catch (IOException | CommandSyntaxException e) {
			throw new IllegalStateException("the stage's " + name + " cannot be read", e);
		}
	}

	/** The one that is at that height. */
	public static Terrain at(double up) {
		return up > BETWEEN ? NETHER : CAVE;
	}

	/** Null where there is rock that nobody sees. */
	public BlockState state(int right, int up, int ahead) {
		return states[cell(right, up, ahead)];
	}

	private int cell(int right, int up, int ahead) {
		int y = up - this.up;
		int z = right - this.right;
		int x = ahead - this.ahead;
		return y < 0 || y >= high || z < 0 || z >= wide || x < 0 || x >= far ? 0 : cells[(y * wide + z) * far + x] & 255;
	}

	private boolean solid(int right, int up, int ahead) {
		if (ahead == GATE && Math.abs(right) <= 2 && up >= base() - 1 && up <= base() + 4) { // the portal in its frame
			return Math.abs(right) == 2 || up == base() - 1 || up == base() + 4;
		}
		return solid[cell(right, up, ahead)];
	}

	private int base() {
		return this == NETHER ? ABOVE : 0;
	}

	/** How high the ground is there on which one can stand, the nearest to that height. */
	public static double floor(double right, double ahead, double near) {
		double up = ground(right, ahead, near);
		return Double.isNaN(up) ? near : up;
	}

	/** The same, or not a number if there is none. */
	public static double ground(double right, double ahead, double near) {
		Terrain land = at(near);
		int x = Mth.floor(right + 0.5);
		int z = Mth.floor(ahead + 0.5);
		int y = Mth.floor(near + 0.5);
		for (int off = 0; off < 7; off++) {
			for (int up : new int[] {y + off, y - off}) {
				if (land.solid(x, up - 1, z) && !land.solid(x, up, z) && !land.solid(x, up + 1, z)) {
					return up;
				}
			}
		}
		return Double.NaN;
	}

	/** Whether that point is in the rock. */
	public static boolean rock(Vec3 at) {
		return at(at.y).solid(Mth.floor(at.x + 0.5), Mth.floor(at.y), Mth.floor(at.z + 0.5));
	}

	/** Whether nothing is in the way between two points of one of the pieces. */
	public static boolean free(Vec3 from, Vec3 to) {
		int steps = Math.max(1, (int) (from.distanceTo(to) * 5));
		for (int i = 0; i <= steps; i++) {
			if (rock(from.lerp(to, i / (double) steps))) {
				return false;
			}
		}
		return true;
	}
}
