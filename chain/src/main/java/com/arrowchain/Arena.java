package com.arrowchain;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The stage, built high in the air: a cave with a portal in it, and above it a shore of the nether that has the other portal. Both are land that
 * the game itself has made ({@link Terrain}). It is only built where there is nothing but air, and only its own blocks are taken away again.
 *
 * <p>Places are counted from where the player starts: right of them, up from the floor they stand on, and ahead the way they look.
 */
public final class Arena {
	/** How far the lowest block is under where the player starts, and the highest over it. */
	public static final int LOW = Terrain.CAVE.up;
	public static final int HIGH = Terrain.NETHER.up + Terrain.NETHER.high;

	/** Two blocks under where the player starts, to find the stage again after a restart. */
	private static final Block MIDDLE = Blocks.CHISELED_DEEPSLATE;
	private static final Block LOOKS = Blocks.CHISELED_POLISHED_BLACKSTONE;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE; // lava and water stay as they are
	/** The land is not turned to where somebody looks. */
	private static final Direction FACING = Direction.EAST;

	/** How many chunks away its middle can be. */
	private static final int FAR = (Terrain.NETHER.ahead + Terrain.NETHER.far) / 16 + 1;

	/** What does not stay as it was built. */
	private static final Set<Block> SPREADS = Set.of(Blocks.LAVA, Blocks.WATER, Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.WEEPING_VINES, Blocks.WEEPING_VINES_PLANT, Blocks.GLOW_LICHEN,
			Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM);

	private static final Map<UUID, Vec3> FROM = new HashMap<>();

	/** A built stage: the block at which its player starts, and the way it looks. */
	public record Stage(BlockPos middle, Direction facing) {
		public BlockPos at(int right, int up, int ahead) {
			Direction side = facing.getClockWise();
			return middle.offset(side.getStepX() * right + facing.getStepX() * ahead, up, side.getStepZ() * right + facing.getStepZ() * ahead);
		}

		/** The same, for a point between blocks: 0 right and 0 ahead is the middle of the first block, 0 up its floor. */
		public Vec3 point(double right, double up, double ahead) {
			Direction side = facing.getClockWise();
			return new Vec3(middle.getX() + 0.5 + side.getStepX() * right + facing.getStepX() * ahead, middle.getY() + up,
					middle.getZ() + 0.5 + side.getStepZ() * right + facing.getStepZ() * ahead);
		}

		/** The other way round. */
		public Vec3 place(Vec3 world) {
			Vec3 off = world.subtract(point(0, 0, 0));
			Direction side = facing.getClockWise();
			return new Vec3(off.x * side.getStepX() + off.z * side.getStepZ(), off.y, off.x * facing.getStepX() + off.z * facing.getStepZ());
		}
	}

	private Arena() {}

	static void clear() {
		FROM.clear();
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	/** Every block of it. */
	static Map<BlockPos, BlockState> plan(Stage stage) {
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		land(stage, blocks, Terrain.CAVE);
		land(stage, blocks, Terrain.NETHER);
		gate(stage, blocks, 0, Blocks.LODESTONE);
		gate(stage, blocks, Terrain.ABOVE, Blocks.CRYING_OBSIDIAN);
		blocks.put(stage.at(0, -2, 0), of(MIDDLE));
		blocks.put(stage.at(0, -2, 1), of(LOOKS));
		return blocks;
	}

	private static void land(Stage stage, Map<BlockPos, BlockState> blocks, Terrain land) {
		for (int up = land.up; up < land.up + land.high; up++) {
			for (int right = land.right; right < land.right + land.wide; right++) {
				for (int ahead = land.ahead; ahead < land.ahead + land.far; ahead++) {
					BlockState state = land.state(right, up, ahead);
					if (state != null && !state.isAir()) {
						blocks.put(stage.at(right, up, ahead), state);
					}
				}
			}
		}
	}

	/** A portal three wide and four high in its frame, with what tells which of the two it is under it. */
	private static void gate(Stage stage, Map<BlockPos, BlockState> blocks, int base, Block sign) {
		BlockState portal = of(Blocks.NETHER_PORTAL).setValue(NetherPortalBlock.AXIS, stage.facing().getClockWise().getAxis());
		for (int right = -2; right <= 2; right++) {
			for (int up = -1; up <= 4; up++) {
				boolean frame = Math.abs(right) == 2 || up == -1 || up == 4;
				blocks.put(stage.at(right, base + up, Terrain.GATE), frame ? of(Blocks.OBSIDIAN) : portal);
			}
			blocks.put(stage.at(right, base - 2, Terrain.GATE), of(sign));
		}
	}

	/** Builds one high above the player and takes them there; false if something is in the way. */
	public static boolean build(ServerPlayer player) {
		ServerLevel level = player.level();
		Optional<Stage> there = find(player);
		if (there.isPresent()) {
			stand(player, there.get());
			return true;
		}
		BlockPos at = player.blockPosition();
		int ground = Math.max(at.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
		for (int up = 20; up <= 60; up += 20) {
			int y = Math.min(level.getMaxY() - HIGH - 1, ground - LOW + up);
			Stage stage = new Stage(new BlockPos(at.getX(), y, at.getZ()), FACING);
			Map<BlockPos, BlockState> blocks = plan(stage);
			if (blocks.keySet().stream().allMatch(level::isEmptyBlock)) {
				blocks.forEach((pos, state) -> level.setBlock(pos, state, FLAGS));
				FROM.put(player.getUUID(), player.position());
				stand(player, stage);
				return true;
			}
		}
		return false;
	}

	/** Puts the player where the scene begins. */
	private static void stand(ServerPlayer player, Stage stage) {
		Vec3 start = stage.point(0, 0, 0);
		player.teleportTo(player.level(), start.x, start.y, start.z, java.util.Set.of(), stage.facing().toYRot(), 3.0f, true);
		player.resetFallDistance();
	}

	/** The one on which the player is. */
	public static Optional<Stage> find(ServerPlayer player) {
		ServerLevel level = player.level();
		int x = player.blockPosition().getX() >> 4;
		int z = player.blockPosition().getZ() >> 4;
		for (int cx = x - FAR; cx <= x + FAR; cx++) {
			for (int cz = z - FAR; cz <= z + FAR; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				for (int i = 0; chunk != null && i < chunk.getSectionsCount(); i++) {
					LevelChunkSection section = chunk.getSection(i);
					if (!section.maybeHas(state -> state.is(MIDDLE))) {
						continue;
					}
					BlockPos low = new BlockPos(cx << 4, chunk.getSectionYFromSectionIndex(i) << 4, cz << 4);
					for (BlockPos pos : BlockPos.betweenClosed(low, low.offset(15, 15, 15))) {
						if (level.getBlockState(pos).is(MIDDLE) && level.getBlockState(pos.relative(FACING)).is(LOOKS)) {
							Stage stage = new Stage(pos.above(2).immutable(), FACING);
							if (on(stage, player.position())) {
								return Optional.of(stage);
							}
						}
					}
				}
			}
		}
		return Optional.empty();
	}

	/** Whether a place in the world is in one of the two pieces of a stage. */
	public static boolean on(Stage stage, Vec3 at) {
		Vec3 place = stage.place(at);
		Terrain land = Terrain.at(place.y);
		return place.x >= land.right - 1 && place.x <= land.right + land.wide && place.y >= land.up - 1 && place.y <= land.up + land.high
				&& place.z >= land.ahead - 1 && place.z <= land.ahead + land.far;
	}

	/** Takes the stage away on which the player is, and takes them back. */
	public static boolean remove(ServerPlayer player) {
		Optional<Stage> found = find(player);
		if (found.isEmpty()) {
			return false;
		}
		ServerLevel level = player.level();
		BlockPos middle = found.get().middle();
		plan(found.get()).forEach((pos, state) -> {
			BlockState now = level.getBlockState(pos);
			boolean withered = state.is(Blocks.CRIMSON_NYLIUM) && now.is(Blocks.NETHERRACK); // it does that by itself where it is dark
			if (!state.isAir() && (now.is(state.getBlock()) || withered)) { // what somebody else has put there stays
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
			}
		});
		// and what has grown or run out of it in the meantime
		for (Terrain land : new Terrain[] {Terrain.CAVE, Terrain.NETHER}) {
			for (int up = land.up; up < land.up + land.high; up++) {
				for (int right = land.right; right < land.right + land.wide; right++) {
					for (int ahead = land.ahead; ahead < land.ahead + land.far; ahead++) {
						BlockPos pos = found.get().at(right, up, ahead);
						if (land.state(right, up, ahead) != null && SPREADS.contains(level.getBlockState(pos).getBlock())) { // only inside
							level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
						}
					}
				}
			}
		}
		Vec3 back = FROM.remove(player.getUUID());
		if (back == null) {
			back = new Vec3(middle.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, middle.getX(), middle.getZ()), middle.getZ() + 0.5);
		}
		player.teleportTo(level, back.x, back.y, back.z, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
		player.resetFallDistance();
		return true;
	}
}
