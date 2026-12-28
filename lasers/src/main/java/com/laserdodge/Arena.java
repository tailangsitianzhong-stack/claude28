package com.laserdodge;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The stage: a dark hall in the sky that the lasers come down. It is only built where there is nothing but air, and only its own blocks are
 * taken away again. Two blocks under the floor mark its middle and the way it looks, so that it is found again after a restart.
 */
public final class Arena {
	/** Half its width inside, how far it goes ahead of the middle and behind it, and how high it is. */
	private static final int HALF = 6;
	private static final int AHEAD = 28;
	private static final int BEHIND = 8;
	private static final int HEIGHT = 7;
	private static final Block MIDDLE = Blocks.LODESTONE;
	private static final Block LOOKS = Blocks.CRYING_OBSIDIAN;

	/** Where one has come from, so as to go back there; not kept over a restart. */
	private static final Map<UUID, Vec3> FROM = new HashMap<>();

	/** A built stage: the block at which its player stands, and the way it looks. */
	public record Stage(BlockPos middle, Direction facing) {
		public Square square() {
			return new Square(new Vec3(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5), facing);
		}

		private BlockPos at(int right, int up, int ahead) {
			Direction side = facing.getClockWise();
			return middle.offset(side.getStepX() * right + facing.getStepX() * ahead, up, side.getStepZ() * right + facing.getStepZ() * ahead);
		}
	}

	private Arena() {}

	static void clear() {
		FROM.clear();
	}

	/** Every block of it, from where its player stands. */
	private static Map<BlockPos, BlockState> plan(Stage stage) {
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		BlockState dark = Blocks.BLACK_CONCRETE.defaultBlockState();
		BlockState line = Blocks.GRAY_CONCRETE.defaultBlockState();
		BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
		for (int ahead = -BEHIND; ahead <= AHEAD; ahead++) {
			boolean rib = Math.floorMod(ahead - 6, 7) == 0; // frames of light that show how far something is
			for (int right = -HALF - 1; right <= HALF + 1; right++) {
				boolean wall = Math.abs(right) > HALF;
				blocks.put(stage.at(right, -1, ahead), wall || rib ? dark : right % 3 == 0 ? line : dark);
				blocks.put(stage.at(right, HEIGHT, ahead), rib && Math.abs(right) <= 2 ? lamp : dark);
			}
			for (int up = 0; up < HEIGHT; up++) {
				for (int side : new int[] {-HALF - 1, HALF + 1}) {
					blocks.put(stage.at(side, up, ahead), rib && ahead > -BEHIND ? lamp : dark);
				}
			}
		}
		for (int right = -HALF; right <= HALF; right++) {
			for (int up = 0; up < HEIGHT; up++) {
				// the far end, with the mouth that they come out of
				blocks.put(stage.at(right, up, AHEAD), Math.abs(right) <= 2 && up >= 1 && up <= 3 ? Blocks.REDSTONE_BLOCK.defaultBlockState() : dark);
				// behind: nothing to be seen, but nobody falls out
				blocks.put(stage.at(right, up, -BEHIND), Blocks.BARRIER.defaultBlockState());
			}
		}
		// a little light everywhere, so that nothing spawns
		BlockState glimmer = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 7);
		for (int ahead = -BEHIND + 3; ahead < AHEAD; ahead += 6) {
			for (int right : new int[] {-4, 4}) {
				blocks.put(stage.at(right, HEIGHT - 2, ahead), glimmer);
			}
		}
		blocks.put(stage.at(0, -2, 0), MIDDLE.defaultBlockState());
		blocks.put(stage.at(0, -2, 1), LOOKS.defaultBlockState());
		return blocks;
	}

	/** Builds one high above the player and takes them there; false if something is in the way. */
	public static boolean build(ServerPlayer player) {
		ServerLevel level = player.level();
		if (find(player).isPresent()) {
			return true;
		}
		BlockPos at = player.blockPosition();
		int ground = Math.max(at.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
		for (int up = 30; up <= 70; up += 20) {
			int y = Math.min(level.getMaxY() - HEIGHT - 2, ground + up);
			Stage stage = new Stage(new BlockPos(at.getX(), y, at.getZ()), player.getDirection());
			Map<BlockPos, BlockState> blocks = plan(stage);
			if (blocks.keySet().stream().allMatch(level::isEmptyBlock)) {
				blocks.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS));
				FROM.put(player.getUUID(), player.position());
				Vec3 middle = stage.square().middle();
				player.teleportTo(level, middle.x, middle.y, middle.z, java.util.Set.of(), stage.facing().toYRot(), 10.0f, true);
				return true;
			}
		}
		return false;
	}

	/** The one on which the player stands. */
	public static Optional<Stage> find(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos at = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-AHEAD, -5, -AHEAD), at.offset(AHEAD, -2, AHEAD))) {
			if (!level.getBlockState(pos).is(MIDDLE)) {
				continue;
			}
			for (Direction facing : Direction.Plane.HORIZONTAL) {
				if (level.getBlockState(pos.relative(facing)).is(LOOKS)) {
					Stage stage = new Stage(pos.above(2).immutable(), facing);
					Vec3 inside = stage.square().inside(player.position());
					if (Math.abs(inside.x) <= HALF + 1 && inside.z >= -BEHIND && inside.z <= AHEAD && inside.y >= -1 && inside.y <= HEIGHT) {
						return Optional.of(stage);
					}
				}
			}
		}
		return Optional.empty();
	}

	/** Takes the stage away on which the player stands, and takes them back. */
	public static boolean remove(ServerPlayer player) {
		Optional<Stage> found = find(player);
		if (found.isEmpty()) {
			return false;
		}
		ServerLevel level = player.level();
		BlockPos middle = found.get().middle();
		plan(found.get()).forEach((pos, state) -> {
			if (level.getBlockState(pos).is(state.getBlock())) { // what somebody else has put there stays
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		});
		Vec3 back = FROM.remove(player.getUUID());
		if (back == null) {
			back = new Vec3(middle.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, middle.getX(), middle.getZ()), middle.getZ() + 0.5);
		}
		player.teleportTo(level, back.x, back.y, back.z, java.util.Set.of(), player.getYRot(), player.getXRot(), true);
		player.resetFallDistance();
		return true;
	}
}
