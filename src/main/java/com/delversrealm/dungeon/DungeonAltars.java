package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonAltarBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.world.ModDimensions;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sealed altars, one per {@link #CELL} x {@link #CELL} blocks of the Crystal Caverns. They are placed when a player first
 * comes near instead of during world generation, so they also turn up in caverns explored before this feature existed.
 */
public final class DungeonAltars {
	public static final int CELL = 192;
	private static final int BUILD_DISTANCE = 80;
	private static final int SEARCH = 16;
	private static final int MIN_Y = 34;
	private static final int MAX_Y = 115;

	private static final Set<Block> NATURAL = Set.of(Blocks.DEEPSLATE, Blocks.TUFF, Blocks.CALCITE, Blocks.SMOOTH_BASALT, Blocks.BASALT, Blocks.BLACKSTONE,
			Blocks.MAGMA_BLOCK, Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET, Blocks.ROOTED_DIRT, Blocks.CLAY, Blocks.GRAVEL, Blocks.STONE, Blocks.GRANITE,
			Blocks.DIORITE, Blocks.ANDESITE, Blocks.DIRT, Blocks.AZALEA, Blocks.FLOWERING_AZALEA, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.SPORE_BLOSSOM,
			Blocks.SMALL_DRIPLEAF, Blocks.BIG_DRIPLEAF, Blocks.BIG_DRIPLEAF_STEM, Blocks.GLOW_LICHEN, Blocks.AMETHYST_CLUSTER,
			ModBlocks.AZURE_CRYSTAL, ModBlocks.ROSE_CRYSTAL, ModBlocks.VIOLET_CRYSTAL, ModBlocks.AMBER_CRYSTAL,
			ModBlocks.AZURE_CLUSTER, ModBlocks.ROSE_CLUSTER, ModBlocks.AMBER_CLUSTER);

	private DungeonAltars() {}

	// ---------------------------------------------------------------- where they are

	private static Random random(ServerLevel level, int cellX, int cellZ) {
		return new Random(level.getSeed() ^ cellX * 341873128712L ^ cellZ * 132897987541L ^ 0x5EA1EDL);
	}

	/** The column around which the altar of a cell is (or will be) built. */
	private static BlockPos anchor(ServerLevel level, int cellX, int cellZ) {
		Random random = random(level, cellX, cellZ);
		random.nextInt(); // the first value of similar seeds is similar
		return new BlockPos(cellX * CELL + CELL / 2 + random.nextInt(97) - 48, 70, cellZ * CELL + CELL / 2 + random.nextInt(97) - 48);
	}

	/** The nearest altar, or where one will be found once someone goes there. */
	public static Optional<BlockPos> nearest(ServerLevel level, BlockPos from) {
		DungeonData data = DungeonData.get(level.getServer());
		int cx = Math.floorDiv(from.getX(), CELL);
		int cz = Math.floorDiv(from.getZ(), CELL);
		BlockPos best = null;
		for (int x = cx - 2; x <= cx + 2; x++) {
			for (int z = cz - 2; z <= cz + 2; z++) {
				Optional<Altar> known = data.altar(x, z);
				BlockPos pos = known.isPresent() ? known.get().base().orElse(null) : anchor(level, x, z);
				if (pos != null && (best == null || horizontal(pos, from) < horizontal(best, from))) {
					best = pos;
				}
			}
		}
		return Optional.ofNullable(best);
	}

	static double horizontal(BlockPos a, BlockPos b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	// ---------------------------------------------------------------- placing

	/** Builds the altars whose cell a player has come close to. */
	static void tick(ServerLevel caverns) {
		DungeonData data = DungeonData.get(caverns.getServer());
		for (ServerPlayer player : caverns.players()) {
			int cx = Math.floorDiv(player.getBlockX(), CELL);
			int cz = Math.floorDiv(player.getBlockZ(), CELL);
			for (int x = cx - 1; x <= cx + 1; x++) {
				for (int z = cz - 1; z <= cz + 1; z++) {
					BlockPos anchor = anchor(caverns, x, z);
					if (horizontal(anchor, player.blockPosition()) < BUILD_DISTANCE && data.altar(x, z).isEmpty()) {
						data.altars.add(place(caverns, x, z, anchor));
						data.setDirty();
						return; // one at a time
					}
				}
			}
		}
	}

	private static Altar place(ServerLevel level, int cellX, int cellZ, BlockPos anchor) {
		Direction facing = Direction.from2DDataValue(random(level, cellX, cellZ).nextInt(4));
		BlockPos best = null;
		double bestScore = 0.0;
		for (BlockPos column : BlockPos.spiralAround(anchor, SEARCH, Direction.EAST, Direction.SOUTH)) {
			for (int y = MIN_Y; y <= MAX_Y; y++) {
				BlockPos base = new BlockPos(column.getX(), y, column.getZ());
				if (level.getBlockState(base).isAir() && level.getBlockState(base.below()).isSolidRender() && level.getBlockState(base.above(5)).isAir()) {
					// Slightly prefers the middle levels, where most caverns connect.
					double score = score(level, base) - Math.abs(y - 70) * 0.002;
					if (score > bestScore) {
						bestScore = score;
						best = base;
					}
				}
			}
			if (bestScore > 0.92) {
				break; // good enough, and closer to the anchor
			}
		}
		if (best == null && score(level, anchor.above()) >= 0.0) {
			best = anchor.above(); // no open ground at all: carve it out of the rock
		}
		if (best != null) {
			build(level, best, facing, DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.CHISELED_DEEPSLATE, 6);
		}
		return new Altar(cellX, cellZ, Optional.ofNullable(best), facing);
	}

	/** Share of the platform's area that already fits (ground below, air above); negative when something built or liquid is in the way. */
	private static double score(ServerLevel level, BlockPos base) {
		int good = 0;
		int total = 0;
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				for (int y = -1; y <= 5; y++) {
					BlockState state = level.getBlockState(base.offset(x, y, z));
					if (!state.getFluidState().isEmpty() || !state.isAir() && !isNatural(state)) {
						return -1.0;
					}
					total += y < 0 ? 3 : 1;
					good += y < 0 ? (state.isAir() ? 0 : 3) : state.isAir() ? 1 : 0;
				}
			}
		}
		return (double) good / total;
	}

	private static boolean isNatural(BlockState state) {
		return NATURAL.contains(state.getBlock()) || state.is(ConventionalBlockTags.ORES) || state.canBeReplaced();
	}

	/** Position {@code right} and {@code forward} steps from the platform's centre, as seen by someone looking away from the gate. */
	private static BlockPos at(BlockPos base, Direction facing, int right, int forward) {
		return base.relative(facing.getClockWise(), right).relative(facing, forward);
	}

	private static final Block[] DEEPSLATE = {Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES, Blocks.POLISHED_DEEPSLATE};

	/** The platform with its gate and altar, standing on up to {@code deep} blocks of masonry where the ground falls away. */
	static void build(ServerLevel level, BlockPos base, Direction facing, Block[] tiles, Block brick, Block accent, int deep) {
		Random random = new Random(base.asLong());
		for (int r = -4; r <= 4; r++) {
			for (int f = -4; f <= 4; f++) {
				BlockPos column = at(base, facing, r, f);
				boolean corner = Math.abs(r) + Math.abs(f) > 6;
				for (int y = 0; y <= 5; y++) {
					level.setBlock(column.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
				if (corner) {
					continue;
				}
				level.setBlock(column.below(), tiles[random.nextInt(tiles.length)].defaultBlockState(), Block.UPDATE_ALL);
				for (int y = 2; y <= deep && level.getBlockState(column.below(y)).canBeReplaced(); y++) {
					level.setBlock(column.below(y), brick.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		// The gate's frame, its opening closed off by nothing: it stays empty until a key is used.
		for (int w = -1; w <= 2; w++) {
			for (int h = 0; h <= 3; h++) {
				if (w == -1 || w == 2 || h == 3) {
					level.setBlock(at(base, facing, w, -2).above(h), (h == 3 ? accent : brick).defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			BlockPos post = at(base, facing, side * 3, 3);
			level.setBlock(post, accent.defaultBlockState(), Block.UPDATE_ALL);
			level.setBlock(post.above(), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
		}
		level.setBlock(altarBlock(base, facing), ModBlocks.DUNGEON_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
	}

	public static BlockPos altarBlock(BlockPos base, Direction facing) {
		return at(base, facing, -3, 0);
	}

	/** Where someone coming out of the dungeon is put. */
	public static BlockPos arrival(BlockPos base, Direction facing) {
		return at(base, facing, 0, 1);
	}

	/** Fills or empties the gate and lights the altar accordingly. */
	static void setOpen(ServerLevel level, BlockPos base, Direction facing, boolean open) {
		Block frame = AbyssAltars.isCastle(level, base) ? ModBlocks.CHISELED_ABYSS_BRICKS : level.dimension() == ModDimensions.CRYSTAL_CAVERNS ? Blocks.CHISELED_DEEPSLATE
				: level.getBlockState(at(base, facing, -1, -2).above(3)).getBlock(); // those of the ruins and towers are of their dungeon's stone
		BlockPos altar = altarBlock(base, facing);
		if (level.getBlockState(altar).is(ModBlocks.DUNGEON_ALTAR)) {
			level.setBlock(altar, ModBlocks.DUNGEON_ALTAR.defaultBlockState().setValue(DungeonAltarBlock.LIT, open), Block.UPDATE_ALL);
		}
		if (open) {
			DungeonBuilder.gate(level, at(base, facing, 0, -2), facing.getClockWise(), frame);
		} else {
			for (int w = 0; w <= 1; w++) {
				for (int h = 0; h < 3; h++) {
					BlockPos pos = at(base, facing, w, -2).above(h);
					if (level.getBlockState(pos).is(ModBlocks.DUNGEON_GATE)) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
		}
	}
}
