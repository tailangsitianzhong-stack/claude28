package com.topfive;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** A street under palms, along x: houses with their lawns to the north (that is where it all happens) and more of them across the road. */
final class Suburb {
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
	private static final BlockState TRUNK = Blocks.STRIPPED_JUNGLE_LOG.defaultBlockState();
	private static final BlockState LEAVES = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	/** Where they stand and how high they are. */
	private static final int[][] PALMS = {{-30, -3, 9}, {25, -9, 10}, {33, -4, 8}, {42, 9, 9}, {-22, -9, 10}, {-34, 8, 9}, {22, 27, 11}, {16, 26, 8}, {10, 28, 12}, {5, 26, 11}, {1, 27, 9}, {-4, 29, 12},
			{-10, 27, 10}, {-17, 26, 11}, {29, 28, 10}, {36, 26, 11}, {-27, 28, 9}, {-40, -8, 11}, {48, -8, 10}, {-45, 18, 11}, {52, 18, 9}};

	/** One storey under a flat gable. Its front, at z, faces the street. */
	private record House(int x, int wide, int z, int deep, boolean south, Block wall, Block roof, Block roofSlab, int doorAt, int doorWide, Block door, int[] windows) {
		private BlockState at(int x, int y, int z) {
			int in = x - this.x;
			int back = south ? this.z - z : z - this.z; // 0 is the front wall, -1 what the roof hangs over
			if (in < -1 || in > wide || back < -1 || back >= deep || y < 0) {
				return null;
			}
			int halves = 5 + Math.min(in + 1, wide - in); // how high the roof begins there
			boolean inside = in >= 0 && in < wide && back >= 0;
			if (y * 2 > halves || y * 2 + 1 < halves) {
				if (y * 2 > halves || !inside) {
					return null;
				}
				boolean front = back == 0;
				if (front && in >= doorAt && in < doorAt + doorWide && y < 2) {
					return door.defaultBlockState();
				}
				if (front && y == 1) {
					for (int window : windows) {
						if (in == window) {
							return pane(Blocks.LIGHT_GRAY_STAINED_GLASS_PANE);
						}
					}
				}
				if (back == 1 && y == 1) {
					for (int window : windows) {
						if (in == window) {
							return Blocks.BLACK_CONCRETE.defaultBlockState();
						}
					}
				}
				return wall.defaultBlockState();
			}
			if (back < 0) {
				return slab(Blocks.SMOOTH_QUARTZ_SLAB, halves % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
			}
			return halves % 2 == 0 ? slab(roofSlab, SlabType.BOTTOM) : inside ? roof.defaultBlockState() : slab(roofSlab, SlabType.TOP);
		}
	}

	private static final House[] HOUSES = {
			// the one of the skeleton
			new House(-9, 13, -5, 9, true, Blocks.SMOOTH_SANDSTONE, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, 5, 3, Blocks.LIGHT_GRAY_CONCRETE, new int[] {2, 10}),
			new House(-37, 13, -6, 9, true, Blocks.WHITE_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_SLAB, 8, 3, Blocks.WHITE_CONCRETE, new int[] {2, 5}),
			new House(24, 12, -9, 9, true, Blocks.SMOOTH_SANDSTONE, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_SLAB, 7, 3, Blocks.WHITE_TERRACOTTA, new int[] {2, 5}),
			new House(38, 13, -7, 9, true, Blocks.WHITE_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_SLAB, 2, 3, Blocks.LIGHT_GRAY_TERRACOTTA, new int[] {7, 10}),
			new House(13, 14, 16, 8, false, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.MUD_BRICKS, Blocks.MUD_BRICK_SLAB, 20, 0, Blocks.AIR, new int[] {2, 6, 7, 11}),
			new House(-5, 13, 16, 8, false, Blocks.QUARTZ_BLOCK, Blocks.SMOOTH_STONE, Blocks.SMOOTH_STONE_SLAB, 20, 0, Blocks.AIR, new int[] {3, 6, 10}),
			new House(-24, 13, 16, 8, false, Blocks.SMOOTH_SANDSTONE, Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, 2, 3, Blocks.WHITE_CONCRETE, new int[] {8, 10}),
			new House(33, 13, 16, 8, false, Blocks.WHITE_TERRACOTTA, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_SLAB, 8, 3, Blocks.BROWN_TERRACOTTA, new int[] {2, 5})};

	private Suburb() {}

	private static BlockState slab(Block block, SlabType type) {
		return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
	}

	private static BlockState pane(Block block) {
		return block.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
	}

	private static BlockState fence(Block block) {
		return block.defaultBlockState().setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);
	}

	static BlockState at(int x, int y, int z) {
		if (Math.abs(x) > 120 || Math.abs(z) > 100) {
			return y < 0 ? GRASS : AIR;
		}
		if (y < 0) {
			return y < -1 ? Blocks.STONE.defaultBlockState() : ground(x, z);
		}
		for (House house : HOUSES) {
			BlockState state = house.at(x, y, z);
			if (state != null) {
				return state;
			}
		}
		BlockState palm = palm(x, y, z);
		return palm != null ? palm : garden(x, y, z);
	}

	private static BlockState ground(int x, int z) {
		if (z == 13) {
			return Blocks.POLISHED_ANDESITE.defaultBlockState();
		}
		if (z >= -1 && z < 4) {
			return Blocks.CLAY.defaultBlockState();
		}
		if (z >= 4 && z < 13) {
			return Blocks.SMOOTH_QUARTZ.defaultBlockState();
		}
		if (z == 14 || z == 15) {
			return Blocks.SMOOTH_STONE.defaultBlockState();
		}
		return x >= -4 && x < 0 && z == -4 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : GRASS;
	}

	private static BlockState garden(int x, int y, int z) {
		// the step in front of the garage
		if (z == -4 && x >= -4 && x < 0) {
			return y == 0 ? slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM) : AIR;
		}
		// a white fence on one side of the house, a wall with yellow glass on the other
		if (z == -5 && x >= 4 && x < 18 && y < 2) {
			return y == 0 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : pane(Blocks.WHITE_STAINED_GLASS_PANE);
		}
		if (z == -5 && x >= -24 && x < -9 && y < 3) {
			return y < 2 ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : x % 4 == 0 ? Blocks.STRIPPED_OAK_LOG.defaultBlockState() : Blocks.YELLOW_STAINED_GLASS.defaultBlockState();
		}
		if (z == -5 && x >= -24 && x < -9 && y == 3) {
			return slab(Blocks.OAK_SLAB, SlabType.BOTTOM);
		}
		// between the houses across the road: an orange garage door, and walls
		if (z == 17 && x >= 8 && x < 13 && y < 3) {
			return y < 2 && x > 8 && x < 12 ? Blocks.ORANGE_TERRACOTTA.defaultBlockState() : Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
		}
		if (z == 18 && y < 2 && (x < -24 || x >= 46 || x >= -11 && x < -5 || x >= 27 && x < 33)) {
			return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		}
		if (z == -14 && y < 2) {
			return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		}
		// where the street ends
		if ((x == -52 || x == 70) && y < 2) {
			return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		}
		// poles for the wires
		if (z == 14 && Math.floorMod(x, 24) == 12 && y < 9) {
			return Blocks.DARK_OAK_FENCE.defaultBlockState();
		}
		// bushes
		if (z == 15 && y == 0 && Math.floorMod(x * 5 + 3, 17) < 3) {
			return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		}
		return AIR;
	}

	private static BlockState palm(int x, int y, int z) {
		for (int[] palm : PALMS) {
			int dx = Math.abs(x - palm[0]);
			int dz = Math.abs(z - palm[1]);
			int high = palm[2];
			if (dx > 4 || dz > 4 || y > high + 1) {
				continue;
			}
			if (dx == 0 && dz == 0) {
				return y < high ? TRUNK : LEAVES;
			}
			int far = Math.max(dx, dz);
			boolean leaf = dx == 0 || dz == 0 ? switch (far) {
				case 1 -> y == high;
				case 2 -> y == high;
				case 3 -> y == high || y == high - 1;
				default -> y == high - 1 || y == high - 2;
			} : dx == dz && (far == 1 ? y == high : far == 2 ? y == high || y == high - 1 : far == 3 && y == high - 2);
			if (leaf) {
				return LEAVES;
			}
		}
		return null;
	}
}
