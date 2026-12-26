package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.CourseBlock;
import com.delversrealm.block.CrystalGateBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.enemy.Judgment;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

/** Turns a {@link DungeonLayout} into blocks, one room (with the corridor leading to it) at a time. */
public final class DungeonBuilder {
	public static final int DOOR_HEIGHT = 4;
	/** Blocks are placed exactly as given, without neighbour updates or drops. */
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private final LevelAccessor level;
	private final DungeonLayout layout;
	private final BlockPos origin;
	private final Room room;
	private final BlockPos centre;
	private final RandomSource random;

	private DungeonBuilder(LevelAccessor level, DungeonLayout layout, BlockPos origin, Room room) {
		this.level = level;
		this.layout = layout;
		this.origin = origin;
		this.room = room;
		this.centre = origin.offset(room.floor());
		this.random = RandomSource.create(layout.seed * 31 + room.index());
	}

	public static void build(LevelAccessor level, DungeonLayout layout, BlockPos origin, Room room) {
		DungeonBuilder b = new DungeonBuilder(level, layout, origin, room);
		b.shell();
		b.lights();
		b.furnish();
		if (room.parent() >= 0) {
			Room parent = layout.rooms.get(room.parent());
			b.corridor(parent);
			// The way onward opens once the parent's fight is won, or its riddle solved. Sealed last, as the corridor cuts through the wall.
			if (parent.locks()) {
				door(level, origin, parent, room.fromParent(), true);
			}
		}
		DungeonTraps.place(level, layout, origin, room);
	}

	private static ResourceKey<LootTable> loot(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id("chests/" + name));
	}

	private void set(BlockPos pos, BlockState state) {
		level.setBlock(pos, state, FLAGS);
	}

	private void set(BlockPos pos, Block block) {
		set(pos, block.defaultBlockState());
	}

	// ---------------------------------------------------------------- shell

	private void shell() {
		int bottom = room.pit() > 0 ? -room.pit() - 1 : -2;
		for (int x = -room.hx() - 1; x <= room.hx() + 1; x++) {
			for (int z = -room.hz() - 1; z <= room.hz() + 1; z++) {
				boolean inside = room.contains(x, z);
				if (!inside && !touchesInside(x, z)) {
					continue;
				}
				for (int y = bottom; y <= room.height(); y++) {
					BlockPos pos = centre.offset(x, y, z);
					if (!inside) {
						set(pos, y == 0 || y == room.height() - 1 ? layout.theme.accent.get() : layout.theme.wall(random));
					} else if (room.pit() > 0 && y < 0) {
						set(pos, y == bottom ? layout.theme.wall(random).defaultBlockState() : y == bottom + 1 ? layout.theme.pool.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
					} else if (y < 0) {
						set(pos, layout.theme.floor(random));
					} else if (y == room.height()) {
						set(pos, layout.theme.wall(random));
					} else {
						set(pos, Blocks.AIR);
					}
				}
			}
		}
	}

	private boolean touchesInside(int x, int z) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (room.contains(x + dx, z + dz)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Lamps in the walls every few blocks and hanging lamps from the ceiling. */
	private void lights() {
		Block light = layout.theme.light.get();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			Direction along = side.getClockWise();
			int width = room.reach(along);
			for (int offset = 4; offset <= width; offset += 4) {
				for (int sign = -1; sign <= 1; sign += 2) {
					// Walk outwards to the wall, wherever the shape puts it.
					BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
					for (int d = 0; d <= room.reach(side) + 1; d++) {
						int x = side.getStepX() * d + along.getStepX() * offset * sign;
						int z = side.getStepZ() * d + along.getStepZ() * offset * sign;
						if (!room.contains(x, z)) {
							set(p.setWithOffset(centre, x, 2, z).immutable(), light);
							break;
						}
					}
				}
			}
		}
		if (layout.theme == DungeonTheme.PALACE || chancel()) {
			return; // nothing hangs from the ceilings of the palace any more, and nothing in the way of who looks down from the top of the nave
		}
		int spread = room.hx() >= 8 && room.hz() >= 8 ? 5 : 0;
		for (int x = -spread; x <= spread; x += 5) {
			for (int z = -spread; z <= spread; z += 5) {
				if ((x == 0) == (z == 0) && room.contains(x, z)) {
					set(centre.offset(x, room.height() - 1, z), Blocks.IRON_CHAIN);
					set(centre.offset(x, room.height() - 2, z), light);
				}
			}
		}
	}

	// ---------------------------------------------------------------- corridor

	/** Straight from the parent's wall to this room's wall, with stairs when this room lies deeper. */
	private void corridor(Room parent) {
		Direction d = room.fromParent();
		Direction side = d.getClockWise();
		BlockPos start = origin.offset(parent.floor());
		int first = parent.reach(d) + 1;
		int last = DungeonLayout.CELL - room.reach(d) - 1;
		int down = parent.floor().getY() - room.floor().getY();
		for (int t = first; t <= last; t++) {
			int stair = t - first - 1; // 1 .. down on the stairs
			int floor = -Math.clamp(stair, 0, down); // walking height relative to the parent
			boolean onStairs = stair >= 1 && stair <= down;
			BlockPos at = start.relative(d, t).above(floor);
			for (int w = -2; w <= 2; w++) {
				BlockPos column = at.relative(side, w);
				boolean wall = Math.abs(w) == 2;
				boolean endWall = t == first || t == last;
				if (wall && endWall) {
					continue; // the rooms' own walls
				}
				for (int y = -2; y <= DOOR_HEIGHT + 1; y++) {
					Block block = wall || y == DOOR_HEIGHT + 1 ? layout.theme.wall(random)
							: y < 0 ? layout.theme.floor(random) : Blocks.AIR;
					if (endWall && y > DOOR_HEIGHT - 1) {
						break;
					}
					set(column.above(y), block);
				}
				if (onStairs && !wall) {
					set(column, layout.theme.stairs.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d.getOpposite()));
				}
			}
			if ((t - first) % 4 == 2) {
				set(at.above(DOOR_HEIGHT + 1), layout.theme.light.get());
			}
		}
	}

	/** Closes or opens the 3 x 4 doorway in {@code room}'s wall on side {@code side}. */
	public static void door(LevelAccessor level, BlockPos origin, Room room, Direction side, boolean closed) {
		BlockPos centre = origin.offset(room.floor()).relative(side, room.reach(side) + 1);
		for (int w = -1; w <= 1; w++) {
			for (int y = 0; y < DOOR_HEIGHT; y++) {
				level.setBlock(centre.relative(side.getClockWise(), w).above(y),
						(closed ? ModBlocks.DUNGEON_SEAL : Blocks.AIR).defaultBlockState(), FLAGS);
			}
		}
	}

	// ---------------------------------------------------------------- furniture

	private void furnish() {
		dress();
		switch (room.type()) {
			case ENTRANCE -> {
				corners(4, 3);
				gate(level, layout, origin, room);
				pots(3);
			}
			case COMBAT -> {
				feature();
				shallows();
				masts();
				graves();
				pots(1 + random.nextInt(3));
			}
			case TREASURE -> treasure();
			case REST -> rest();
			case COURSE -> course();
			case RIDDLE -> {
				corners(room.hx() - 2, room.height());
				if (layout.riddle(room) == DungeonLayout.Riddle.DOORS) {
					booths();
				}
			}
			case FINAL -> {
				arena();
				if (layout.theme == DungeonTheme.ABYSS) {
					throne();
				} else if (chancel()) {
					pulpit();
				}
			}
		}
	}

	/** What the walls and floors of the dungeons of the Abyssal Kingdom have of their own. */
	private void dress() {
		switch (layout.theme) {
			case GAOL -> cells();
			case CATHEDRAL -> windows();
			case PALACE -> { // what ate the lights has left its traces
				for (int x = -room.hx(); x <= room.hx(); x++) {
					for (int z = -room.hz(); z <= room.hz(); z++) {
						if (room.contains(x, z) && random.nextInt(9) == 0) {
							set(centre.offset(x, -1, z), Blocks.SCULK);
						}
					}
				}
			}
			default -> {}
		}
	}

	/** Where the wall is, that many steps to the side of the middle of that side: the first place outside the room. */
	private BlockPos wall(Direction side, int offset) {
		Direction along = side.getClockWise();
		int d = 0;
		while (room.contains(side.getStepX() * d + along.getStepX() * offset, side.getStepZ() * d + along.getStepZ() * offset)) {
			d++;
		}
		return centre.relative(side, d).relative(along, offset);
	}

	/** Barred niches in the walls, a skull in some of them, and chains that hang from the ceiling. */
	private void cells() {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int width = room.reach(side.getClockWise());
			for (int offset : new int[] {-6, 6}) {
				if (Math.abs(offset) + 1 > width || room.shape() != DungeonLayout.Shape.RECTANGLE) {
					continue; // slanting walls have no place for them
				}
				BlockPos bars = wall(side, offset);
				for (int w = -2; w <= 2; w++) {
					for (int y = -1; y <= 3; y++) {
						BlockPos back = bars.relative(side.getClockWise(), w).relative(side).above(y);
						boolean niche = Math.abs(w) <= 1 && y >= 0 && y <= 2;
						if (niche) {
							BlockState bar = Blocks.IRON_BARS.defaultBlockState();
							BlockState wide = side.getAxis() == Direction.Axis.Z ? bar.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true)
									: bar.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
							set(back.relative(side.getOpposite()), wide);
							set(back, Blocks.AIR);
							set(back.relative(side), layout.theme.wall(random));
						} else {
							set(back, layout.theme.wall(random));
						}
					}
				}
				if (random.nextBoolean()) {
					set(bars.relative(side), Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, random.nextInt(16)));
				}
			}
		}
		for (int i = 0; i < room.hx(); i++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			int length = 1 + random.nextInt(Math.max(1, room.height() - 5));
			for (int y = 0; y < length && isFree(x, z); y++) {
				set(centre.offset(x, room.height() - 1 - y, z), Blocks.IRON_CHAIN);
			}
		}
	}

	/** High windows of coloured glass with a light behind them. */
	private void windows() {
		Block[] colours = {Blocks.RED_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.PURPLE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS};
		int top = room.height() - 2;
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int width = room.reach(side.getClockWise());
			for (int offset = 6; offset + 1 <= width; offset += 4) {
				for (int sign = -1; sign <= 1; sign += 2) {
					Block colour = colours[random.nextInt(colours.length)];
					BlockPos pane = wall(side, offset * sign);
					for (int y = 1; y <= top; y++) {
						set(pane.above(y), colour);
						set(pane.relative(side).above(y), y % 3 == 0 ? layout.theme.light.get() : layout.theme.wall(random));
					}
				}
			}
		}
	}

	/** The house of the three doors across the middle of the room, with a way around it on either side (see {@link FateDoors}). */
	private void booths() {
		for (int right = FateDoors.LEFT; right <= FateDoors.LEFT + 15; right++) {
			for (int f = FateDoors.FRONT; f <= FateDoors.FRONT + 4; f++) {
				boolean between = Math.floorMod(right - FateDoors.LEFT, 5) == 0;
				boolean opening = f == FateDoors.FRONT && (Math.floorMod(right - FateDoors.LEFT, 5) == 2 || Math.floorMod(right - FateDoors.LEFT, 5) == 3);
				boolean inside = !between && f > FateDoors.FRONT && f < FateDoors.FRONT + 4;
				for (int y = 0; y <= 4; y++) {
					if (y == 4 || !inside && !(opening && y < 3)) {
						set(centre.relative(room.fromParent().getClockWise(), right).relative(room.fromParent(), f).above(y),
								between && (y == 0 || y == 4) ? layout.theme.accent.get() : layout.theme.wall(random));
					}
				}
			}
		}
	}

	/** Ledges at both doors, and between them the stones over the chasm. */
	private void course() {
		Course course = Course.of(layout, room);
		for (Course.Stone ledge : List.of(course.entry, course.exit)) {
			for (int x = ledge.x(); x < ledge.x() + ledge.wx(); x++) {
				for (int z = ledge.z(); z < ledge.z() + ledge.wz(); z++) {
					boolean edge = x == ledge.x() || x == ledge.x() + ledge.wx() - 1 || z == ledge.z() || z == ledge.z() + ledge.wz() - 1;
					for (int y = -room.pit(); y < 0; y++) {
						set(centre.offset(x, y, z), y < -1 ? layout.theme.wall(random) : edge ? layout.theme.accent.get() : layout.theme.floor(random));
					}
				}
			}
		}
		List<Course.Stone> way = course.way();
		for (Course.Stone stone : course.stones) {
			boolean passing = course.works.stream().anyMatch(w -> w.isPassing() && way.get(w.at()) == stone);
			for (int x = stone.x(); x < stone.x() + stone.wx(); x++) {
				for (int z = stone.z(); z < stone.z() + stone.wz(); z++) {
					if (passing) { // it hangs in the air, or on a pillar that has fallen down long ago
						set(centre.offset(x, stone.y() - 1, z), ModBlocks.COURSE_STONE.defaultBlockState().setValue(CourseBlock.Stone.LOOK, DungeonTheme.FORGOTTEN.indexOf(layout.theme)));
						for (int y = -room.pit(); layout.theme == DungeonTheme.TOMB && y < -Courses.FALLEN - 3 + random.nextInt(2); y++) {
							set(centre.offset(x, y, z), layout.theme.wall(random));
						}
						continue;
					}
					// In the mist they float; elsewhere they stand on the ground of the chasm.
					int from = layout.theme == DungeonTheme.MIST ? stone.y() - 2 : -room.pit();
					for (int y = from; y < stone.y(); y++) {
						set(centre.offset(x, y, z), y == stone.y() - 1 ? layout.theme.floor(random) : layout.theme.wall(random));
					}
				}
			}
		}
		if (layout.isCheckpoint(room)) {
			for (BlockPos stele : steles(origin, room)) {
				set(stele, ModBlocks.WAYPOINT_STELE);
			}
		}
		for (CourseWork work : course.works) {
			BlockPos place = centre.offset(BlockPos.containing(work.place()));
			if (work.kind() == CourseWork.Kind.PAD) {
				set(place.below(), ModBlocks.BOUNCE_PAD);
			} else if (work.kind() == CourseWork.Kind.DRAFT) {
				for (BlockPos pos : BlockPos.betweenClosed(place.offset(-1, 0, -1), place.offset(1, (int) work.length() - 1, 1))) {
					set(pos.immutable(), ModBlocks.RISING_AIR);
				}
			} else if (work.hasPillar()) {
				AABB pillar = work.pillar().deflate(0.1);
				for (int x = (int) Math.floor(pillar.minX); x <= Math.floor(pillar.maxX); x++) {
					for (int z = (int) Math.floor(pillar.minZ); z <= Math.floor(pillar.maxZ); z++) {
						for (int y = -room.pit(); y < pillar.maxY; y++) {
							set(centre.offset(x, y, z), y == Math.floor(pillar.maxY) ? layout.theme.accent.get() : layout.theme.wall(random));
						}
					}
				}
			}
		}
	}

	/** The two steles that mark the place to come back to, on the ledge to either side of the door. */
	static List<BlockPos> steles(BlockPos origin, Room room) {
		Direction back = room.fromParent().getOpposite();
		BlockPos door = origin.offset(room.floor()).relative(back, room.reach(back));
		return List.of(door.relative(back.getClockWise(), Course.LEDGE_SIDE), door.relative(back.getClockWise(), -Course.LEDGE_SIDE));
	}

	/** The boss's chamber: clear ground with four pillars to hide behind, crystals only along the slanting walls. */
	private void arena() {
		corners(6, chancel() ? 4 : room.height());
		for (int x = -room.hx(); x <= room.hx(); x++) {
			for (int z = -room.hz(); z <= room.hz(); z++) {
				if (!room.contains(x, z)) {
					continue;
				}
				long ring = Math.round(Math.hypot(x, z));
				if (ring == 9 || ring == 3) {
					set(centre.offset(x, -1, z), layout.theme.accent.get());
				} else if (ring <= 1) {
					set(centre.offset(x, -1, z), ring == 0 ? layout.theme.light.get() : layout.theme.crystal.get());
				}
				if (room.hx() - Math.abs(x) + room.hz() - Math.abs(z) == Math.min(room.hx(), room.hz()) / 2) {
					int top = random.nextInt(4);
					for (int y = 0; y < top; y++) {
						set(centre.offset(x, y, z), layout.theme.crystal.get());
					}
					set(centre.offset(x, top, z), layout.theme.cluster.get());
				}
			}
		}
	}

	/** The king's empty throne at the far wall, on a stepped dais with banners. It makes way for the gate home (see {@link #reward}). */
	private void throne() {
		Direction d = gateSide(room);
		Direction side = d.getClockWise();
		BlockState step = layout.theme.stairs.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
		BlockPos back = centre.relative(d, room.reach(d));
		for (int w = -3; w <= 3; w++) {
			set(back.relative(d, -4).relative(side, w), step);
			for (int deep = 0; deep <= 3; deep++) {
				set(back.relative(d, -deep).relative(side, w), Math.abs(w) == 3 ? layout.theme.accent.get() : layout.theme.floor(random));
			}
		}
		BlockPos seat = back.relative(d, -1).above();
		set(seat, layout.theme.stairs.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d));
		for (int w = -1; w <= 1; w++) {
			for (int y = 0; y <= (w == 0 ? 5 : 3); y++) {
				set(seat.relative(d).relative(side, w).above(y), y == (w == 0 ? 5 : 3) ? layout.theme.crystal.get() : layout.theme.accent.get());
			}
		}
		for (int sign = -1; sign <= 1; sign += 2) {
			set(seat.relative(side, sign), layout.theme.accent.get());
			set(back.relative(d, -3).relative(side, 3 * sign).above(), layout.theme.light.get());
			for (int y = 5; y <= 10; y++) { // cloth on the wall beside it
				set(back.relative(d).relative(side, 3 * sign).above(y), Blocks.PURPLE_WOOL);
			}
		}
	}

	/** Whether this is the last chamber of the cathedral, see {@link Chancel}. */
	private boolean chancel() {
		return room.type() == Type.FINAL && layout.theme == DungeonTheme.CATHEDRAL;
	}

	/** Where the archbishop passes judgment from, and above it a round window of all four colours. */
	private void pulpit() {
		Direction d = gateSide(room);
		Direction side = d.getClockWise();
		BlockPos back = centre.relative(d, room.reach(d));
		for (int w = -Chancel.SIDE; w <= Chancel.SIDE; w++) {
			for (int deep = 0; deep < Chancel.DEEP; deep++) {
				for (int y = 0; y < Chancel.UP; y++) {
					boolean edge = Math.abs(w) == Chancel.SIDE;
					boolean pane = deep == Chancel.DEEP - 1 && !edge && y > 0 && y < Chancel.UP - 1;
					set(back.relative(d, -deep).relative(side, w).above(y), pane ? Judgment.Hue.values()[w + 1 + (w > 0 ? 1 : 0)].glass() : y == Chancel.UP - 1 || y == 0 ? layout.theme.accent.get()
							: deep == Chancel.DEEP - 2 && !edge ? layout.theme.light.get() : layout.theme.wall(random));
				}
			}
		}
		BlockPos heart = back.relative(d).above(Chancel.UP + 9);
		for (int w = -4; w <= 4; w++) {
			for (int y = -4; y <= 4; y++) {
				double away = Math.hypot(w, y);
				if (away > 4.4) {
					continue;
				}
				BlockPos pos = heart.relative(side, w).above(y);
				boolean lead = away > 3.4 || away > 0.5 && (w == 0 || y == 0);
				Judgment.Hue hue = Judgment.Hue.values()[(w > 0 ? 1 : 0) + (y < 0 ? 2 : 0)];
				set(pos, away <= 0.5 ? layout.theme.light.get() : lead ? Blocks.GOLD_BLOCK : hue.glass());
				set(pos.relative(d), lead ? layout.theme.wall(random) : layout.theme.light.get());
			}
		}
	}

	private void feature() {
		int px = room.hx() / 2 + 1;
		int pz = room.hz() / 2 + 1;
		switch (room.feature()) {
			case PILLARS -> {
				corners(Math.min(px, pz), room.height());
				spikes(2);
			}
			case COLONNADE -> {
				for (int x = 3; x < room.hx(); x += 3) {
					for (int sx = -1; sx <= 1; sx += 2) {
						for (int sz = -1; sz <= 1; sz += 2) {
							pillar(x * sx, 3 * sz, room.height(), 1);
						}
					}
				}
			}
			case STATUE -> {
				for (int x = -1; x <= 1; x++) {
					for (int z = -1; z <= 1; z++) {
						set(centre.offset(x, 0, z), x == 0 || z == 0 ? layout.theme.accent.get() : layout.theme.wall(random));
					}
				}
				for (int y = 1; y <= 3; y++) {
					set(centre.above(y), layout.theme.crystal.get());
				}
				set(centre.above(4), layout.theme.cluster.get());
				spikes(3);
			}
			case POOLS -> {
				for (int x = 3; x < room.hx() - 1; x++) {
					for (int z = 3; z < room.hz() - 1; z++) {
						for (int sx = -1; sx <= 1; sx += 2) {
							for (int sz = -1; sz <= 1; sz += 2) {
								if (room.contains(x * sx, z * sz)) {
									set(centre.offset(x * sx, -1, z * sz), layout.theme.pool.get());
								}
							}
						}
					}
				}
			}
			case RUBBLE -> {
				for (int i = 0; i < 9; i++) {
					int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
					int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
					int top = 1 + random.nextInt(2);
					for (int y = 0; y < top; y++) {
						if (isFree(x, z)) {
							set(centre.offset(x, y, z), layout.theme.wall(random));
						}
					}
				}
				pillar(px, -pz, room.height(), 1);
				pillar(-px, pz, 2 + random.nextInt(3), 1);
			}
			case CRYSTALS -> spikes(9);
		}
	}

	/** The temple in the sea has leaks: ankle-deep water beside the paths, and corals in the pools. */
	private void shallows() {
		if (layout.theme != DungeonTheme.OCEAN) {
			return;
		}
		BlockState wet = Blocks.DARK_PRISMARINE_SLAB.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				if (random.nextInt(10) < 3) {
					continue;
				}
				int cx = sx * (3 + random.nextInt(Math.max(1, room.hx() - 3)));
				int cz = sz * (3 + random.nextInt(Math.max(1, room.hz() - 3)));
				double radius = 1.6 + random.nextDouble() * 1.6;
				for (int x = cx - 3; x <= cx + 3; x++) {
					for (int z = cz - 3; z <= cz + 3; z++) {
						if (isFree(x, z) && Math.hypot(x - cx, z - cz) <= radius + random.nextDouble() * 0.6 && isPlain(x, z)) {
							set(centre.offset(x, -1, z), wet);
						}
					}
				}
			}
		}
		if (Tide.comesTo(layout, room)) {
			stands();
		}
		Block[] plants = {Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL, Blocks.FIRE_CORAL_FAN, Blocks.TUBE_CORAL_FAN,
				Blocks.SEAGRASS, Blocks.SEAGRASS, Blocks.SEA_PICKLE};
		for (int x = -room.hx(); x <= room.hx(); x++) {
			for (int z = -room.hz(); z <= room.hz(); z++) {
				BlockPos pos = centre.offset(x, -1, z);
				if (level.getBlockState(pos).is(Blocks.WATER) && random.nextInt(5) < 2) {
					set(pos, plants[random.nextInt(plants.length)]); // under water by themselves
				}
			}
		}
	}

	/** The storm temple has masts of copper and crystal that catch the lightning. */
	private void masts() {
		if (layout.theme != DungeonTheme.STORM) {
			return;
		}
		for (int tries = 0, masts = 0; tries < 200 && masts < 4; tries++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			boolean free = true;
			for (int dx = -1; dx <= 1 && free; dx++) {
				for (int dz = -1; dz <= 1 && free; dz++) {
					free = isFree(x + dx, z + dz) && isPlain(x + dx, z + dz);
				}
			}
			if (free) {
				set(centre.offset(x, 0, z), layout.theme.accent.get());
				set(centre.offset(x, 1, z), layout.theme.crystal.get());
				set(centre.offset(x, 2, z), Blocks.WAXED_LIGHTNING_ROD);
				masts++;
			}
		}
	}

	/** The catacombs have graves with skulls and candles on them, and fangs of red crystal that grow between them. */
	private void graves() {
		if (layout.theme != DungeonTheme.BLOOD) {
			return;
		}
		for (int tries = 0, done = 0; tries < 200 && done < 6; tries++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			boolean grave = done % 2 == 0;
			boolean free = true;
			for (int dx = -1; dx <= 1 && free; dx++) {
				for (int dz = -1; dz <= (grave ? 2 : 1) && free; dz++) {
					free = isFree(x + dx, z + dz) && isPlain(x + dx, z + dz);
				}
			}
			if (!free) {
				continue;
			}
			if (grave) {
				set(centre.offset(x, 0, z), Blocks.BONE_BLOCK);
				set(centre.offset(x, 0, z + 1), Blocks.POLISHED_DEEPSLATE_SLAB);
				if (random.nextBoolean()) {
					set(centre.offset(x, 1, z), Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, random.nextInt(16)));
				} else {
					set(centre.offset(x, 1, z), Blocks.RED_CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + random.nextInt(4))
							.setValue(BlockStateProperties.LIT, true));
				}
			} else {
				set(centre.offset(x, 0, z), layout.theme.crystal.get());
				if (random.nextBoolean()) {
					set(centre.offset(x, 1, z), layout.theme.crystal.get());
					set(centre.offset(x, 2, z), layout.theme.cluster.get());
				} else {
					set(centre.offset(x, 1, z), layout.theme.cluster.get());
				}
			}
			done++;
		}
	}

	/** Low platforms that stay dry when the tide comes in. */
	private void stands() {
		for (int tries = 0, stands = 0; tries < 400 && stands < (tries < 60 ? 4 : 2); tries++) {
			int margin = tries < 60 ? 1 : 0; // a way around it, unless the room is full
			int x = random.nextInt(room.hx() * 2) - room.hx();
			int z = random.nextInt(room.hz() * 2) - room.hz();
			boolean free = true;
			for (int dx = -margin; dx <= 1 + margin && free; dx++) {
				for (int dz = -margin; dz <= 1 + margin && free; dz++) {
					free = isFree(x + dx, z + dz) && isPlain(x + dx, z + dz);
				}
			}
			if (free) {
				for (int i = 0; i < 4; i++) {
					set(centre.offset(x + i % 2, 0, z + i / 2), layout.theme.accent.get());
				}
				stands++;
			}
		}
	}

	/** Whether this is bare floor with nothing on it. */
	private boolean isPlain(int x, int z) {
		return level.getBlockState(centre.offset(x, 0, z)).isAir() && level.getBlockState(centre.offset(x, -1, z)).isSolidRender();
	}

	/** Off the two door lines and inside the room. */
	private boolean isFree(int x, int z) {
		return room.contains(x, z) && Math.abs(x) > 1 && Math.abs(z) > 1;
	}

	private void corners(int distance, int height) {
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				pillar(distance * sx, distance * sz, height, 1);
			}
		}
	}

	private void pillar(int x, int z, int height, int lamp) {
		if (!isFree(x, z)) {
			return;
		}
		for (int y = 0; y < height; y++) {
			boolean end = y == 0 || y == height - 1;
			set(centre.offset(x, y, z), end ? layout.theme.accent.get() : y == lamp + 1 ? layout.theme.light.get() : layout.theme.wall(random));
		}
	}

	/** Crystals growing up from the floor. */
	private void spikes(int count) {
		for (int i = 0; i < count; i++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			if (isFree(x, z) && level.getBlockState(centre.offset(x, 0, z)).isAir() && level.getBlockState(centre.offset(x, -1, z)).isSolidRender()) {
				int top = random.nextInt(3);
				for (int y = 0; y < top; y++) {
					set(centre.offset(x, y, z), layout.theme.crystal.get());
				}
				set(centre.offset(x, top, z), layout.theme.cluster.get());
			}
		}
	}

	/** Pots along the walls; they may be smashed for small loot. */
	private void pots(int count) {
		for (int i = 0, tries = 0; i < count && tries < 60; tries++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			BlockPos pos = centre.offset(x, 0, z);
			boolean atWall = !room.contains(x + 1, z) || !room.contains(x - 1, z) || !room.contains(x, z + 1) || !room.contains(x, z - 1);
			if (isFree(x, z) && atWall && level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isSolidRender()) {
				container(pos, Blocks.DECORATED_POT.defaultBlockState(), "dungeon_pot");
				i++;
			}
		}
	}

	private void container(BlockPos pos, BlockState state, String table) {
		container(level, pos, state, table, random.nextLong());
	}

	static void container(LevelAccessor level, BlockPos pos, BlockState state, String table, long seed) {
		level.setBlock(pos, state, FLAGS);
		if (level.getBlockEntity(pos) instanceof RandomizableContainer box) {
			box.setLootTable(loot(table), seed);
		}
	}

	private void treasure() {
		Direction in = room.fromParent();
		BlockPos chest = centre.relative(in, room.reach(in) - 1);
		for (int w = -1; w <= 1; w++) {
			set(chest.relative(in.getClockWise(), w), layout.theme.accent.get());
		}
		container(chest.above(), Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, in.getOpposite()), "dungeon_treasure");
		corners(3, 2);
		pots(2 + random.nextInt(3));
		spikes(4);
	}

	private void rest() {
		set(centre, Blocks.CAMPFIRE);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			// Benches facing the fire, diagonally so the way in stays free.
			BlockPos seat = centre.relative(d, 2).relative(d.getClockWise(), 2);
			set(seat, layout.theme.stairs.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d));
		}
		// Against the wall opposite the door, or where the way does not go on.
		Direction in = Stream.of(room.fromParent(), room.fromParent().getClockWise()).filter(d -> layout.childrenOf(room).stream().noneMatch(r -> r.fromParent() == d)).findFirst().orElseThrow();
		container(centre.relative(in, room.reach(in)), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, in.getOpposite()), "dungeon_supplies");
		spikes(5);
	}

	// ---------------------------------------------------------------- the way out

	/** Side of the entrance or final room its gate stands on: opposite the first room, or opposite the door. */
	private static Direction gateSide(Room room) {
		return room.type() == Type.ENTRANCE ? room.fromParent().getOpposite() : room.fromParent();
	}

	/** Lower opening block of the gate nearest the room's middle line. */
	private static BlockPos gateBase(BlockPos origin, Room room) {
		Direction d = gateSide(room);
		return origin.offset(room.floor()).relative(d, room.reach(d) - 1);
	}

	/** Where someone arriving through the gate is put: three blocks in front of it. */
	public static BlockPos arrival(BlockPos origin, Room room) {
		return gateBase(origin, room).relative(gateSide(room), -3);
	}

	public static float arrivalYaw(Room room) {
		return gateSide(room).getOpposite().toYRot();
	}

	static void gate(LevelAccessor level, DungeonLayout layout, BlockPos origin, Room room) {
		gate(level, gateBase(origin, room), gateSide(room).getClockWise(), layout.theme.accent.get());
	}

	/** An open gate whose frame is made of {@code frame}; {@code along} points from {@code base} to the second opening column. */
	static void gate(LevelAccessor level, BlockPos base, Direction along, Block frame) {
		BlockState portal = ModBlocks.DUNGEON_GATE.defaultBlockState().setValue(CrystalGateBlock.AXIS, along.getAxis());
		for (int w = -1; w <= 2; w++) {
			for (int h = 0; h <= 3; h++) {
				boolean opening = w >= 0 && w <= 1 && h < 3;
				level.setBlock(base.relative(along, w).above(h), opening ? portal : frame.defaultBlockState(), FLAGS);
			}
		}
	}

	/** The reward for the final fight: chests beside a gate home. */
	static void reward(LevelAccessor level, DungeonLayout layout, BlockPos origin, int chests) {
		Room room = layout.last();
		Direction d = gateSide(room);
		if (layout.theme == DungeonTheme.ABYSS || layout.theme == DungeonTheme.CATHEDRAL) { // the throne crumbles, or the pulpit
			BlockPos back = origin.offset(room.floor()).relative(d, room.reach(d));
			for (int w = -3; w <= 3; w++) {
				for (int deep = 0; deep <= 4; deep++) {
					for (int y = 0; y <= 7; y++) {
						level.setBlock(back.relative(d, -deep).relative(d.getClockWise(), w).above(y), Blocks.AIR.defaultBlockState(), FLAGS);
					}
				}
			}
		}
		gate(level, layout, origin, room);
		int[] places = {-3, 4, -4, 5};
		for (int i = 0; i < Math.min(chests, places.length); i++) {
			container(level, gateBase(origin, room).relative(d.getClockWise(), places[i]).relative(d, -1),
					Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d.getOpposite()),
					layout.theme == DungeonTheme.ABYSS ? "abyss_reward" : "dungeon_reward_" + layout.theme.id + (layout.infusion == null ? "" : "_" + layout.infusion.id), layout.seed + i);
		}
	}

	// ---------------------------------------------------------------- removal

	/** Removes everything in the room's grid cell without dropping anything. */
	static void clear(LevelAccessor level, BlockPos origin, Room room) {
		BlockPos c = origin.offset(room.floor());
		int half = DungeonLayout.CELL / 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -half; x <= half; x++) {
			for (int z = -half; z <= half; z++) {
				for (int y = -Math.max(DungeonLayout.MAX_STEP_DOWN + 3, room.pit() + 1); y <= Math.max(room.height(), DungeonLayout.MAX_STEP_DOWN + DOOR_HEIGHT + 1); y++) {
					pos.setWithOffset(c, x, y, z);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
					}
				}
			}
		}
	}
}
