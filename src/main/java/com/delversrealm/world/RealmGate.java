package com.delversrealm.world;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.CrystalGateBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.ruins.AbyssSites;
import java.util.Comparator;
import java.util.Optional;
import net.fabricmc.fabric.api.object.builder.v1.world.poi.PoiHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * Opening, finding and building the gates between two realms: a frame of one kind of block around a 2 wide, 3 high opening
 * (corners optional), opened with the matching key. Both realms use the same scale, so a gate leads to the gate nearest
 * to the same coordinates, and one is built there if there is none.
 */
public final class RealmGate {
	/** Overworld and Crystal Caverns. */
	public static final RealmGate CRYSTAL = new RealmGate("crystal_gate", Blocks.AMETHYST_BLOCK, ModBlocks.CRYSTAL_GATE, Level.OVERWORLD, ModDimensions.CRYSTAL_CAVERNS);
	/** Crystal Caverns and Forgotten Ruins. */
	public static final RealmGate FORGOTTEN = new RealmGate("forgotten_gate", Blocks.CHISELED_TUFF_BRICKS, ModBlocks.FORGOTTEN_GATE, ModDimensions.CRYSTAL_CAVERNS, ModDimensions.FORGOTTEN_RUINS);

	/** Forgotten Ruins and Abyssal Kingdom. */
	public static final RealmGate ABYSS = new RealmGate("abyss_gate", Blocks.CHISELED_DEEPSLATE, ModBlocks.ABYSS_GATE, ModDimensions.FORGOTTEN_RUINS, ModDimensions.ABYSSAL_KINGDOM);

	public static final int WIDTH = 2;
	public static final int HEIGHT = 3;
	/** How far (in blocks) from the matching coordinates an existing gate is still used. */
	public static final int SEARCH_RADIUS = 64;
	private static final int BUILD_RADIUS = 16;

	private final Block frame;
	private final Block surface;
	private final ResourceKey<Level> near;
	private final ResourceKey<Level> far;
	private final PoiType poi;

	private RealmGate(String name, Block frame, Block surface, ResourceKey<Level> near, ResourceKey<Level> far) {
		this.frame = frame;
		this.surface = surface;
		this.near = near;
		this.far = far;
		this.poi = PoiHelper.register(DelversRealm.id(name), 0, 1, surface);
	}

	/** {@code corner} is the lower opening block with the smallest coordinate along {@code axis}. */
	public record Gate(BlockPos corner, Direction.Axis axis) {
		Direction along() {
			return Direction.get(Direction.AxisDirection.POSITIVE, axis);
		}

		BlockPos at(int width, int height) {
			return corner.relative(along(), width).above(height);
		}

		/** Bottom centre of the opening. */
		Vec3 exit() {
			return Vec3.atBottomCenterOf(corner).add(along().getStepX() * 0.5, 0.0, along().getStepZ() * 0.5);
		}
	}

	public static void init() {
		// Loading this class registers the points of interest.
	}

	public boolean isFrame(BlockState state) {
		return state.is(frame);
	}

	public boolean canOpenIn(Level level) {
		return level.dimension() == near || level.dimension() == far;
	}

	// ---------------------------------------------------------------- opening

	/** Opens the frame that has {@code inside} in its opening. */
	public boolean open(LevelAccessor level, BlockPos inside) {
		Optional<Gate> found = findFrame(level, inside);
		found.ifPresent(gate -> fill(level, gate));
		return found.isPresent();
	}

	/** Finds a complete, empty frame around {@code inside}. */
	public Optional<Gate> findFrame(BlockGetter level, BlockPos inside) {
		for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
			for (int w = 0; w < WIDTH; w++) {
				for (int h = 0; h < HEIGHT; h++) {
					Gate gate = new Gate(inside.relative(axis, -w).below(h), axis);
					if (isComplete(level, gate)) {
						return Optional.of(gate);
					}
				}
			}
		}
		return Optional.empty();
	}

	private boolean isComplete(BlockGetter level, Gate gate) {
		for (int w = -1; w <= WIDTH; w++) {
			for (int h = -1; h <= HEIGHT; h++) {
				boolean side = w == -1 || w == WIDTH;
				boolean cap = h == -1 || h == HEIGHT;
				BlockState state = level.getBlockState(gate.at(w, h));
				if (side && cap) {
					continue; // corners may be anything
				}
				if (side || cap ? !isFrame(state) : !state.isAir()) {
					return false;
				}
			}
		}
		return true;
	}

	private void fill(LevelAccessor level, Gate gate) {
		BlockState portal = surface.defaultBlockState().setValue(CrystalGateBlock.AXIS, gate.axis());
		for (int w = 0; w < WIDTH; w++) {
			for (int h = 0; h < HEIGHT; h++) {
				level.setBlock(gate.at(w, h), portal, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	// ---------------------------------------------------------------- travelling

	/** Where stepping into the gate at {@code entry} leads; null when the other dimension is missing. */
	public TeleportTransition destination(ServerLevel from, Entity entity, BlockPos entry) {
		ServerLevel to = from.getServer().getLevel(from.dimension() == far ? near : far);
		if (to == null) {
			return null;
		}
		BlockPos target = to.getWorldBorder().clampToBounds(entry.getX(), entry.getY(), entry.getZ());
		Direction.Axis axis = from.getBlockState(entry).getOptionalValue(CrystalGateBlock.AXIS).orElse(Direction.Axis.X);
		Gate gate = findGate(to, target).orElseGet(() -> build(to, target, axis));
		// Face out of the gate.
		float yaw = gate.axis() == Direction.Axis.X ? 0.0f : 90.0f;
		return new TeleportTransition(to, gate.exit(), Vec3.ZERO, yaw, 0.0f,
				TeleportTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(gate.corner())));
	}

	/** The open gate nearest (horizontally) to {@code target}. */
	public Optional<Gate> findGate(ServerLevel level, BlockPos target) {
		PoiManager places = level.getPoiManager();
		places.ensureLoadedAndValid(level, target, SEARCH_RADIUS);
		return places.getInSquare(type -> type.value() == poi, target, SEARCH_RADIUS, PoiManager.Occupancy.ANY)
				.map(PoiRecord::getPos)
				.filter(pos -> level.getBlockState(pos).is(surface))
				.min(Comparator.<BlockPos>comparingDouble(p -> horizontalDistanceSqr(p, target)).thenComparingInt(BlockPos::getY))
				.map(pos -> {
					Direction.Axis axis = level.getBlockState(pos).getValue(CrystalGateBlock.AXIS);
					BlockPos corner = pos;
					while (level.getBlockState(corner.relative(axis, -1)).is(surface)) {
						corner = corner.relative(axis, -1);
					}
					while (level.getBlockState(corner.below()).is(surface)) {
						corner = corner.below();
					}
					return new Gate(corner, axis);
				});
	}

	private double horizontalDistanceSqr(BlockPos a, BlockPos b) {
		return Mth.square((double) a.getX() - b.getX()) + Mth.square((double) a.getZ() - b.getZ());
	}

	// ---------------------------------------------------------------- building the far side

	/** Builds an open gate near {@code arrival}: on flat ground if there is any, else in a small room carved for it. */
	public Gate build(ServerLevel level, BlockPos arrival, Direction.Axis axis) {
		BlockPos target = level.dimension() == ModDimensions.ABYSSAL_KINGDOM ? AbyssSites.beside(level, arrival) : arrival;
		// Heights are only known for chunks that exist: without this the gate would end up at the bottom of the world.
		int reach = BUILD_RADIUS + WIDTH + 1;
		for (int x = target.getX() - reach >> 4; x <= target.getX() + reach >> 4; x++) {
			for (int z = target.getZ() - reach >> 4; z <= target.getZ() + reach >> 4; z++) {
				level.getChunk(x, z);
			}
		}
		boolean caverns = level.dimension() == ModDimensions.CRYSTAL_CAVERNS;
		// Above ground when there is a sky, otherwise somewhere in the middle of the caverns.
		int wantedY = caverns ? Mth.clamp(target.getY(), 40, 120)
				: level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ());
		BlockPos wanted = target.atY(wantedY);
		Gate best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos column : BlockPos.spiralAround(wanted, BUILD_RADIUS, Direction.EAST, Direction.SOUTH)) {
			int top = caverns ? Math.min(150, level.getMaxY() - 8) : level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) + 1;
			int bottom = caverns ? level.getMinY() + 6 : Math.max(level.getMinY() + 6, top - 4);
			for (int y = top; y >= bottom; y--) {
				BlockPos corner = new BlockPos(column.getX(), y, column.getZ());
				double distance = corner.distSqr(wanted);
				if (distance < bestDistance && hasRoom(level, new Gate(corner, axis))) {
					best = new Gate(corner, axis);
					bestDistance = distance;
				}
			}
		}
		if (best == null) {
			best = new Gate(wanted, axis);
			carveRoom(level, best);
		}
		for (int w = -1; w <= WIDTH; w++) {
			for (int h = -1; h <= HEIGHT; h++) {
				if (w == -1 || w == WIDTH || h == -1 || h == HEIGHT) {
					level.setBlock(best.at(w, h), frame.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		fill(level, best);
		return best;
	}

	/** Solid floor and free air for the frame and one step in front of and behind it. */
	private boolean hasRoom(ServerLevel level, Gate gate) {
		Direction side = gate.along().getClockWise();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int depth = -1; depth <= 1; depth++) {
			for (int w = -1; w <= WIDTH; w++) {
				for (int h = -1; h <= HEIGHT; h++) {
					pos.set(gate.at(w, h)).move(side, depth);
					BlockState state = level.getBlockState(pos);
					boolean ok = h < 0 ? state.isFaceSturdy(level, pos, Direction.UP) : state.canBeReplaced() && state.getFluidState().isEmpty();
					if (!ok) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private void carveRoom(ServerLevel level, Gate gate) {
		Direction side = gate.along().getClockWise();
		for (int depth = -2; depth <= 2; depth++) {
			for (int w = -2; w <= WIDTH + 1; w++) {
				for (int h = -1; h <= HEIGHT; h++) {
					level.setBlock(gate.at(w, h).relative(side, depth),
							(h < 0 ? Blocks.SMOOTH_BASALT : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
	}
}
