package com.arrowchain;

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
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The stage, built high in the air: a cave with a portal at its far end, and behind a gap a piece of nether that begins with a portal. It is
 * only built where there is nothing but air, and only its own blocks are taken away again.
 *
 * <p>Places are counted from where the player starts: right of them, up from the floor they stand on, and ahead the way they look.
 */
public final class Arena {
	/** The two portals, so far ahead; what goes into the first comes out of the second. */
	public static final int CAVE_GATE = 18;
	public static final int NETHER_GATE = 32;
	public static final int APART = NETHER_GATE - CAVE_GATE;

	/** The cave and the nether inside: half their widths, where they begin and end, and how high they are. */
	public static final int CAVE_HALF = 8;
	public static final int CAVE_FROM = -5;
	public static final int CAVE_TO = CAVE_GATE - 1;
	public static final int CAVE_HIGH = 8;
	public static final int NETHER_HALF = 10;
	public static final int NETHER_FROM = NETHER_GATE + 1;
	public static final int NETHER_TO = 58;
	public static final int NETHER_HIGH = 10;

	/** Two blocks under where the player starts, to find the stage again after a restart. */
	private static final Block MIDDLE = Blocks.CHISELED_DEEPSLATE;
	private static final Block LOOKS = Blocks.CHISELED_TUFF;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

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
	}

	private Arena() {}

	static void clear() {
		FROM.clear();
	}

	/** The same numbers for the same place, so that the rock looks broken but is always built the same. */
	private static int noise(int a, int b, int c, int of) {
		int n = a * 73856093 ^ b * 19349663 ^ c * 83492791;
		n ^= n >>> 13;
		n *= 0x5bd1e995;
		return Math.floorMod(n ^ n >>> 15, of);
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private static BlockState stone(int right, int up, int ahead) {
		return of(switch (noise(right / 2, up / 2, ahead / 2, 9)) {
			case 0, 1 -> Blocks.ANDESITE;
			case 2 -> Blocks.COBBLESTONE;
			case 3 -> Blocks.TUFF;
			case 4 -> Blocks.DEEPSLATE;
			default -> noise(right, up, ahead, 23) == 0 ? (noise(ahead, up, right, 2) == 0 ? Blocks.IRON_ORE : Blocks.COAL_ORE) : Blocks.STONE;
		});
	}

	private static BlockState hell(int right, int up, int ahead) {
		return of(switch (noise(right / 2, up / 2, ahead / 2, 12)) {
			case 0 -> Blocks.BLACKSTONE;
			case 1 -> Blocks.BASALT;
			default -> noise(right, up, ahead, 17) == 0 ? Blocks.NETHER_QUARTZ_ORE : Blocks.NETHERRACK;
		});
	}

	/** Every block of it. */
	static Map<BlockPos, BlockState> plan(Stage stage) {
		Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
		cave(stage, blocks);
		nether(stage, blocks);
		gate(stage, blocks, CAVE_GATE);
		gate(stage, blocks, NETHER_GATE);
		blocks.put(stage.at(0, -2, 0), of(MIDDLE));
		blocks.put(stage.at(0, -2, 1), of(LOOKS));
		return blocks;
	}

	private static void cave(Stage stage, Map<BlockPos, BlockState> blocks) {
		for (int ahead = CAVE_FROM - 2; ahead <= CAVE_GATE + 2; ahead++) {
			for (int right = -CAVE_HALF - 2; right <= CAVE_HALF + 2; right++) {
				blocks.put(stage.at(right, -2, ahead), of(Blocks.STONE));
				blocks.put(stage.at(right, -1, ahead), stone(right, -1, ahead));
				for (int up = 0; up <= CAVE_HIGH + 1; up++) {
					// rock that comes in from the walls and down from the roof, but never near the middle
					int in = noise(ahead / 2, up / 2, right < 0 ? 1 : 2, 3) + (up >= CAVE_HIGH - 2 ? 1 : 0);
					int down = noise(right / 2, ahead / 2, 3, 3);
					boolean rock = ahead < CAVE_FROM || ahead > CAVE_TO || Math.abs(right) > CAVE_HALF - in || up >= CAVE_HIGH - down;
					blocks.put(stage.at(right, up, ahead), rock ? stone(right, up, ahead) : of(Blocks.AIR));
				}
			}
		}
		for (int ahead = CAVE_FROM + 1; ahead < CAVE_TO; ahead++) {
			for (int right = -CAVE_HALF + 2; right <= CAVE_HALF - 2; right++) {
				// stalactites, only high up
				if (Math.abs(right) >= 2 && noise(right, 7, ahead, 19) == 0) {
					int up = CAVE_HIGH - 1;
					while (up > 5 && !blocks.get(stage.at(right, up, ahead)).isAir()) {
						up--;
					}
					if (blocks.get(stage.at(right, up, ahead)).isAir() && !blocks.get(stage.at(right, up + 1, ahead)).isAir()) {
						blocks.put(stage.at(right, up, ahead), of(Blocks.POINTED_DRIPSTONE).setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
								.setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP));
					}
				}
			}
		}
		for (int ahead = CAVE_FROM + 2; ahead < CAVE_TO; ahead += 5) {
			for (int side : new int[] {-1, 1}) {
				int right = side * (CAVE_HALF - 2);
				blocks.put(stage.at(right, -1, ahead), of(Blocks.STONE));
				blocks.put(stage.at(right, 0, ahead), of(Blocks.TORCH));
			}
		}
		light(stage, blocks, CAVE_FROM + 1, CAVE_TO, 4, CAVE_HIGH - 4, 14);
	}

	private static void nether(Stage stage, Map<BlockPos, BlockState> blocks) {
		for (int ahead = NETHER_GATE - 2; ahead <= NETHER_TO + 2; ahead++) {
			for (int right = -NETHER_HALF - 2; right <= NETHER_HALF + 2; right++) {
				blocks.put(stage.at(right, -2, ahead), of(Blocks.NETHERRACK));
				BlockState floor = hell(right, -1, ahead);
				int patch = noise(Math.floorDiv(right, 3), 11, ahead / 3, 7);
				if (Math.abs(right) >= 6 && patch <= 1) {
					floor = of(patch == 0 ? Blocks.SOUL_SOIL : Blocks.MAGMA_BLOCK);
				}
				boolean inside = ahead >= NETHER_FROM && ahead <= NETHER_TO && Math.abs(right) <= NETHER_HALF;
				// pools of lava along the sides, flush with the floor, which holds them in
				if (inside && Math.abs(right) >= 7 && Math.abs(right) < NETHER_HALF && Math.floorMod(ahead, 9) >= 4 && Math.floorMod(ahead, 9) <= 7) {
					floor = of(Blocks.LAVA);
				}
				blocks.put(stage.at(right, -1, ahead), floor);
				for (int up = 0; up <= NETHER_HIGH + 1; up++) {
					int in = noise(ahead / 2, up / 2, right < 0 ? 4 : 5, 3) + (up >= NETHER_HIGH - 2 ? 1 : 0);
					boolean low = up <= 1 && Math.abs(right) >= 7;
					boolean rock = !inside || !low && Math.abs(right) > NETHER_HALF - in || up >= NETHER_HIGH - noise(right / 2, ahead / 2, 6, 3);
					blocks.put(stage.at(right, up, ahead), rock ? hell(right, up, ahead) : of(Blocks.AIR));
				}
			}
		}
		// pillars of brick, clusters of glowstone and a few blue fires
		for (int ahead = NETHER_FROM + 6; ahead < NETHER_TO - 3; ahead += 9) {
			for (int right : new int[] {-6, 6}) {
				for (int up = 0; up < NETHER_HIGH; up++) {
					blocks.put(stage.at(right, up, ahead), of(Blocks.NETHER_BRICKS));
				}
			}
		}
		for (int ahead = NETHER_FROM + 1; ahead < NETHER_TO; ahead++) {
			for (int right = -NETHER_HALF + 2; right <= NETHER_HALF - 2; right++) {
				if (noise(right / 2, 13, ahead / 2, 9) == 0 && noise(right, 13, ahead, 3) != 0) {
					for (int up = NETHER_HIGH - 1; up >= NETHER_HIGH - 3; up--) {
						if (blocks.get(stage.at(right, up, ahead)).isAir() && !blocks.get(stage.at(right, up + 1, ahead)).isAir()) {
							blocks.put(stage.at(right, up, ahead), of(Blocks.GLOWSTONE));
						}
					}
				}
				if (Math.abs(right) == 8 && Math.floorMod(ahead, 9) == 1) {
					blocks.put(stage.at(right, -1, ahead), of(Blocks.SOUL_SOIL));
					blocks.put(stage.at(right, 0, ahead), of(Blocks.SOUL_FIRE));
				}
			}
		}
		light(stage, blocks, NETHER_FROM, NETHER_TO, 5, NETHER_HIGH - 5, 14);
	}

	/** Unseen lights, so that everything can be made out in a video and nothing else comes to life in the dark. */
	private static void light(Stage stage, Map<BlockPos, BlockState> blocks, int from, int to, int side, int up, int level) {
		BlockState light = of(Blocks.LIGHT).setValue(LightBlock.LEVEL, level);
		for (int ahead = from + 1; ahead <= to; ahead += 5) {
			for (int right : new int[] {-side, 0, side}) {
				BlockPos pos = stage.at(right, up, ahead);
				if (blocks.get(pos).isAir()) {
					blocks.put(pos, light);
				}
			}
		}
	}

	/** A portal three wide and four high in its frame, with what marks it as the stage's under it. */
	private static void gate(Stage stage, Map<BlockPos, BlockState> blocks, int ahead) {
		BlockState portal = of(Blocks.NETHER_PORTAL).setValue(NetherPortalBlock.AXIS, stage.facing().getClockWise().getAxis());
		for (int right = -2; right <= 2; right++) {
			for (int up = -1; up <= 4; up++) {
				boolean frame = Math.abs(right) == 2 || up == -1 || up == 4;
				blocks.put(stage.at(right, up, ahead), frame ? of(Blocks.OBSIDIAN) : portal);
			}
			blocks.put(stage.at(right, -2, ahead), of(Blocks.LODESTONE));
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
		for (int up = 30; up <= 70; up += 20) {
			int y = Math.min(level.getMaxY() - NETHER_HIGH - 4, ground + up);
			Stage stage = new Stage(new BlockPos(at.getX(), y, at.getZ()), player.getDirection());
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
		BlockPos at = player.blockPosition();
		int far = NETHER_TO + 3;
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-far, -NETHER_HIGH - 3, -far), at.offset(far, 0, far))) {
			if (!level.getBlockState(pos).is(MIDDLE)) {
				continue;
			}
			for (Direction facing : Direction.Plane.HORIZONTAL) {
				if (level.getBlockState(pos.relative(facing)).is(LOOKS)) {
					Stage stage = new Stage(pos.above(2).immutable(), facing);
					Vec3 off = player.position().subtract(stage.point(0, 0, 0));
					double ahead = off.x * facing.getStepX() + off.z * facing.getStepZ();
					double right = off.x * facing.getClockWise().getStepX() + off.z * facing.getClockWise().getStepZ();
					if (Math.abs(right) <= NETHER_HALF + 2 && ahead >= CAVE_FROM - 2 && ahead <= NETHER_TO + 2 && off.y >= -2 && off.y <= NETHER_HIGH + 2) {
						return Optional.of(stage);
					}
				}
			}
		}
		return Optional.empty();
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
			if (!state.isAir() && level.getBlockState(pos).is(state.getBlock())) { // what somebody else has put there stays
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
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
