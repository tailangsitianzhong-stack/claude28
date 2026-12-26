package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.ruins.RuinStyle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The sealed altars of the Forgotten Ruins, one beside every great ruin. As in the Crystal Caverns they are placed when a
 * player first comes near, so that ruins found before this feature existed have one, too. The part of the realm a ruin
 * stands in says which dungeon its altar leads to.
 */
public final class RuinAltars {
	private static final int BUILD_DISTANCE = 56;
	/** From the middle of the ruin, none of which is wider than 15 blocks, to the middle of the platform. */
	private static final int NEAREST = 21;
	private static final int FARTHEST = 27;
	/** Ruins looked at in each direction when searching for altars. */
	private static final int RINGS = 3;

	/** An altar, or the ruin beside which there will be one, and what it leads to. */
	public record Found(BlockPos pos, DungeonTheme theme) {}

	private RuinAltars() {}

	/** What the altar at that ruin leads to. */
	static DungeonTheme theme(ServerLevel level, GreatRuins.Site site) {
		return switch (RuinStyle.of(level, site.centre())) {
			case SAND -> DungeonTheme.TOMB;
			case MIST -> DungeonTheme.MIST;
			default -> DungeonTheme.CLOCKTOWER;
		};
	}

	static DungeonTheme theme(ServerLevel level, Altar altar) {
		return theme(level, GreatRuins.site(level, altar.cellX(), altar.cellZ()));
	}

	/** The nearest altar of each dungeon, the nearest of all first; those that are not near are left out. */
	public static List<Found> nearest(ServerLevel level, BlockPos from) {
		DungeonData data = DungeonData.get(level.getServer());
		int cx = Math.floorDiv(from.getX(), GreatRuins.CELL);
		int cz = Math.floorDiv(from.getZ(), GreatRuins.CELL);
		Map<DungeonTheme, Found> best = new EnumMap<>(DungeonTheme.class);
		for (int x = cx - RINGS; x <= cx + RINGS; x++) {
			for (int z = cz - RINGS; z <= cz + RINGS; z++) {
				GreatRuins.Site site = GreatRuins.site(level, x, z);
				Optional<Altar> known = known(data, x, z);
				BlockPos pos = known.isPresent() ? known.get().base().orElse(null) : site.centre();
				if (pos != null) {
					best.merge(theme(level, site), new Found(pos, theme(level, site)), (a, b) ->
							GreatRuins.horizontal(a.pos(), from) <= GreatRuins.horizontal(b.pos(), from) ? a : b);
				}
			}
		}
		List<Found> found = new ArrayList<>(best.values());
		found.sort((a, b) -> Double.compare(GreatRuins.horizontal(a.pos(), from), GreatRuins.horizontal(b.pos(), from)));
		return found;
	}

	private static Optional<Altar> known(DungeonData data, int cellX, int cellZ) {
		return data.ruinAltars.stream().filter(a -> a.cellX() == cellX && a.cellZ() == cellZ).findFirst();
	}

	// ---------------------------------------------------------------- placing

	/** Builds the altars of the ruins a player has come close to. */
	static void tick(ServerLevel ruins) {
		DungeonData data = DungeonData.get(ruins.getServer());
		for (ServerPlayer player : ruins.players()) {
			int cx = Math.floorDiv(player.getBlockX(), GreatRuins.CELL);
			int cz = Math.floorDiv(player.getBlockZ(), GreatRuins.CELL);
			for (int x = cx - 1; x <= cx + 1; x++) {
				for (int z = cz - 1; z <= cz + 1; z++) {
					GreatRuins.Site site = GreatRuins.site(ruins, x, z);
					BlockPos c = site.centre();
					int around = FARTHEST + 8;
					if (GreatRuins.horizontal(c, player.blockPosition()) < BUILD_DISTANCE && known(data, x, z).isEmpty()
							&& ruins.hasChunksAt(c.getX() - around, c.getZ() - around, c.getX() + around, c.getZ() + around)) {
						data.ruinAltars.add(place(ruins, x, z, c, site.facing(), theme(ruins, site), NEAREST, FARTHEST));
						data.setDirty();
						return; // one at a time
					}
				}
			}
		}
	}

	/** On the most level and most open ground around the ruin or tower at {@code centre}, rather in front of it than behind it. */
	static Altar place(ServerLevel level, int cellX, int cellZ, BlockPos centre, Direction front, DungeonTheme theme, int nearest, int farthest) {
		BlockPos best = null;
		Direction facing = front;
		double lowest = Double.MAX_VALUE;
		for (int distance = nearest; distance <= farthest; distance += 2) {
			for (int step = 0; step < 32; step++) {
				double angle = step * Math.PI / 16.0;
				BlockPos column = centre.offset(Mth.floor(Math.cos(angle) * distance), 0, Mth.floor(Math.sin(angle) * distance));
				Direction away = Direction.getApproximateNearest(column.getX() - centre.getX(), 0, column.getZ() - centre.getZ());
				Ground ground = ground(level, column);
				if (ground == null) {
					continue;
				}
				double score = ground.uneven + trees(level, column) * 0.35 + (away == front ? 0.0 : away == front.getOpposite() ? 4.0 : 2.0)
						+ Math.abs(ground.y - centre.getY()) * 0.25 + distance * 0.05;
				if (score < lowest) {
					lowest = score;
					best = column.atY(ground.y);
					facing = away;
				}
			}
		}
		if (best != null) {
			fell(level, best);
			DungeonAltars.build(level, best, facing, theme.floors(), theme.wall(level.getRandom()), theme.accent.get(), 16);
		}
		return new Altar(cellX, cellZ, Optional.ofNullable(best), facing);
	}

	/** Under how many of 49 places on and around the platform the sky is hidden by leaves; whoever looks for the altar has to see it. */
	private static int trees(ServerLevel level, BlockPos column) {
		int trees = 0;
		for (int x = -9; x <= 9; x += 3) {
			for (int z = -9; z <= 9; z += 3) {
				trees += level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX() + x, column.getZ() + z)
						> level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX() + x, column.getZ() + z) ? 1 : 0;
			}
		}
		return trees;
	}

	/** The height for a platform, and how much the ground differs from it; water counts as very uneven. */
	private record Ground(int y, double uneven) {}

	/** Null where somebody has built something, or where the ruin itself reaches to. */
	private static Ground ground(ServerLevel level, BlockPos column) {
		int[] heights = new int[25];
		double uneven = 0.0;
		for (int i = 0; i < 25; i++) {
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.getX() + (i % 5 - 2) * 2, 0, column.getZ() + (i / 5 - 2) * 2);
			pos.setY(level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 1);
			while (pos.getY() > level.getMinY() && grows(level.getBlockState(pos))) {
				uneven += level.getBlockState(pos).is(BlockTags.LOGS) ? 0.3 : 0.0;
				pos.move(Direction.DOWN);
			}
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty()) {
				uneven += 3.0;
			} else if (!isGround(state)) {
				return null;
			}
			heights[i] = pos.getY() + 1;
		}
		Arrays.sort(heights);
		int y = heights[12];
		for (int height : heights) {
			uneven += Math.abs(height - y) * 0.4;
		}
		return new Ground(y, uneven);
	}

	/** Air, and whatever stands on the ground by itself. */
	private static boolean grows(BlockState state) {
		return state.isAir() || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.getFluidState().isEmpty() && state.canBeReplaced()
				|| state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(Blocks.PALE_HANGING_MOSS) || state.is(Blocks.PALE_MOSS_CARPET) || state.is(Blocks.MOSS_CARPET)
				|| state.is(Blocks.CACTUS) || state.is(Blocks.CACTUS_FLOWER) || state.is(Blocks.BROWN_MUSHROOM) || state.is(Blocks.RED_MUSHROOM) || state.is(Blocks.AZALEA)
				|| state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.SCULK_VEIN);
	}

	private static boolean isGround(BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL) || state.is(Blocks.SANDSTONE)
				|| state.is(Blocks.CLAY) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.PALE_MOSS_BLOCK) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.PODZOL)
				|| state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.SOUL_SAND) || state.is(Blocks.MUD) || state.is(Blocks.SCULK)
				|| state.is(Blocks.SMOOTH_BASALT) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE);
	}

	/** Trees on the platform's place go up to their tops; what is left of their leaves around it withers like that of any felled tree. */
	private static void fell(ServerLevel level, BlockPos base) {
		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				for (int y = 0; y <= 24; y++) {
					BlockPos pos = base.offset(x, y, z);
					if (!level.getBlockState(pos).isAir() && grows(level.getBlockState(pos))) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				for (int y = 0; y <= 25; y++) {
					BlockPos pos = base.offset(x, y, z);
					if (level.getBlockState(pos).getBlock() instanceof LeavesBlock leaves) {
						level.scheduleTick(pos, leaves, 1);
					}
				}
			}
		}
	}
}
