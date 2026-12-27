package com.delversrealm.dungeon;

import com.delversrealm.item.Infusion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The plan of one dungeon, fully determined by its seed: a winding main path from the entrance down to the final
 * chamber, with side rooms (treasure, a resting place, extra fights) branching off. Every room sits in the middle of its
 * own {@link #CELL}-sized grid cell and is joined to its parent by one straight corridor, so nothing can overlap.
 * Change {@link #VERSION} whenever the same seed would give a different plan; open dungeons of older versions collapse.
 */
public final class DungeonLayout {
	public static final int VERSION = 4;
	public static final int CELL = 30;
	/** Walking level of the entrance; everything else is at the same height or deeper. */
	public static final int ENTRANCE_Y = 180;
	public static final int MAX_STEP_DOWN = 4;

	public enum Type { ENTRANCE, COMBAT, TREASURE, REST, FINAL,
		/** No floor but a few stones over a chasm (see {@link Course}); only in the dungeons of the Forgotten Ruins. */
		COURSE,
		/** Something to be found out before the way goes on (see {@link Riddle}); only in the dungeons of the Abyssal Kingdom. */
		RIDDLE }

	/** What there is to be found out. */
	public enum Riddle {
		/** Which of the statues is the true one. */
		TRUE_ONE,
		/** The buttons light up one after the other, and are to be pressed in the same order. */
		ORDER,
		/** One of three doors: something good, something bad or something very bad is behind it. */
		DOORS,
		/** Every button turns its own lamp and those beside it; all have to burn. */
		LAMPS }

	public enum Shape { RECTANGLE, OCTAGON, ROUND }

	/** What stands inside a fighting room. */
	public enum Feature { PILLARS, COLONNADE, STATUE, POOLS, RUBBLE, CRYSTALS }

	/**
	 * @param parent     index of the room this one is entered from, -1 for the entrance
	 * @param fromParent direction walked from the parent into this room; for the entrance, the way to the first room
	 * @param floor      centre of the room at walking height, relative to the dungeon's origin
	 * @param hx         the room reaches from -hx to hx around its centre (hz likewise)
	 * @param depth      number of corridors from the entrance
	 */
	public record Room(int index, int parent, Direction fromParent, BlockPos floor, Type type, Shape shape, Feature feature,
			int hx, int hz, int height, int depth) {
		public boolean isFight() {
			return type == Type.COMBAT || type == Type.FINAL;
		}

		/** Whether the ways onward are sealed until something is done here. */
		public boolean locks() {
			return isFight() || type == Type.RIDDLE;
		}

		/** How far it is from the floor down to the bottom of the chasm; 0 where there is none. */
		public int pit() {
			return type == Type.COURSE ? 12 : 0;
		}

		public int reach(Direction direction) {
			return direction.getAxis() == Direction.Axis.X ? hx : hz;
		}

		/** Whether the column at this offset from the centre is part of the open room. The door lines are always open. */
		public boolean contains(int x, int z) {
			int ax = Math.abs(x);
			int az = Math.abs(z);
			if (ax > hx || az > hz) {
				return false;
			}
			return switch (shape) {
				case RECTANGLE -> true;
				case OCTAGON -> (hx - ax) + (hz - az) >= Math.min(hx, hz) / 2;
				case ROUND -> ax * ax / ((hx + 0.5) * (hx + 0.5)) + az * az / ((hz + 0.5) * (hz + 0.5)) <= 1.0;
			};
		}

		/** The open inside of the room in the world. */
		public AABB inside(BlockPos origin) {
			BlockPos c = origin.offset(floor);
			return new AABB(c.getX() - hx, c.getY() - 2, c.getZ() - hz, c.getX() + hx + 1, c.getY() + height, c.getZ() + hz + 1);
		}
	}

	public final long seed;
	public final DungeonTheme theme;
	public final List<Room> rooms;
	/** What its key was full of, or null: then it is the same dungeon, but harder in every way. */
	public final @Nullable Infusion infusion;

	private DungeonLayout(long seed, DungeonTheme theme, List<Room> rooms) {
		this(seed, theme, rooms, null);
	}

	private DungeonLayout(long seed, DungeonTheme theme, List<Room> rooms, @Nullable Infusion infusion) {
		this.seed = seed;
		this.theme = theme;
		this.infusion = infusion;
		this.rooms = List.copyOf(rooms);
	}

	public Room entrance() {
		return rooms.get(0);
	}

	public Room last() {
		return rooms.stream().filter(r -> r.type() == Type.FINAL).findFirst().orElseThrow();
	}

	public List<Room> childrenOf(Room room) {
		return rooms.stream().filter(r -> r.parent() == room.index()).toList();
	}

	// ---------------------------------------------------------------- planning

	/** The theme of the dungeon that {@link #generate} plans from this seed. */
	public static DungeonTheme themeOf(long seed) {
		return theme(new Random(seed));
	}

	/** The first thing drawn from a dungeon's seed. */
	private static DungeonTheme theme(Random random) {
		random.nextInt(); // the first value of similar seeds is similar
		return DungeonTheme.ORDINARY.get(random.nextInt(DungeonTheme.ORDINARY.size()));
	}

	public static DungeonLayout generate(long seed) {
		Random random = new Random(seed);
		DungeonTheme theme = theme(random);
		while (true) {
			List<Room> rooms = plan(random);
			if (rooms != null) {
				return new DungeonLayout(seed, theme, rooms);
			}
		}
	}

	/** The castle of the Abyssal Kingdom: longer, with a fire halfway and one before the end, and the throne room at the end. */
	public static DungeonLayout castle(long seed) {
		Random random = new Random(seed);
		random.nextInt(); // the first value of similar seeds is similar
		while (true) {
			List<Room> rooms = planCastle(random);
			if (rooms != null) {
				return new DungeonLayout(seed, DungeonTheme.ABYSS, rooms);
			}
		}
	}

	/** The one room before the gate under the throne, for whoever has a key that knows the way there (see {@link SealedThrone}). */
	static DungeonLayout antechamber(long seed) {
		Direction forward = Direction.from2DDataValue(new Random(seed).nextInt(4));
		return new DungeonLayout(seed, DungeonTheme.ABYSS, List.of(new Room(0, -1, forward, new BlockPos(0, ENTRANCE_Y, 0), Type.ENTRANCE, Shape.OCTAGON, Feature.PILLARS, 9, 9, 11, 0)));
	}

	/** Rooms held by a guardian: the one before the boss, and in the castle two more on the way there. */
	public boolean isGuarded(Room room) {
		if (theme.isForgotten()) {
			return room.type() == Type.COMBAT && rooms.stream().noneMatch(r -> r.type() == Type.COMBAT && r.index() > room.index());
		}
		return last().parent() == room.index() || theme == DungeonTheme.ABYSS && room.index() < CASTLE_LENGTH && room.index() % 3 == 2;
	}

	/** The rooms of a dungeon of the Forgotten Ruins, in the order one comes through them; there are no others. */
	private static final Type[] WAY = {Type.ENTRANCE, Type.COURSE, Type.COURSE, Type.COMBAT, Type.COURSE, Type.COURSE, Type.REST, Type.COMBAT,
			Type.COURSE, Type.COURSE, Type.COURSE, Type.FINAL};

	/** A dungeon of the Forgotten Ruins: one way without branches, over chasms, through two fights and past a fire to the master. */
	public static DungeonLayout forgotten(long seed, DungeonTheme theme) {
		return forgotten(seed, theme, false);
	}

	public static DungeonLayout forgotten(long seed, DungeonTheme theme, boolean infused) {
		Random random = new Random(seed);
		random.nextInt(); // the first value of similar seeds is similar
		while (true) {
			List<Room> rooms = planForgotten(random);
			if (rooms != null) {
				return new DungeonLayout(seed, theme, rooms, infused ? Infusion.SUN : null);
			}
		}
	}

	private static List<Room> planForgotten(Random random) {
		List<Room> rooms = new ArrayList<>();
		Set<Long> used = new HashSet<>();
		Direction forward = Direction.from2DDataValue(random.nextInt(4));
		rooms.add(new Room(0, -1, forward, new BlockPos(0, ENTRANCE_Y, 0), Type.ENTRANCE, Shape.OCTAGON, Feature.PILLARS, 7, 7, 7, 0));
		used.add(BlockPos.asLong(0, 0, 0));
		Room at = rooms.get(0);
		for (int i = 1; i < WAY.length; i++) {
			Direction next = i == 1 ? forward : freeDirection(random, at, used);
			if (next == null) {
				return null;
			}
			at = add(random, rooms, used, at, next, WAY[i], 2); // two wide rooms leave little space for stairs
		}
		return rooms;
	}

	/** The rooms on the way through a dungeon of the Abyssal Kingdom. */
	private static final Type[] DEEP_WAY = {Type.ENTRANCE, Type.RIDDLE, Type.COMBAT, Type.RIDDLE, Type.COMBAT, Type.REST, Type.RIDDLE, Type.COMBAT, Type.FINAL};

	/** A dungeon of the Abyssal Kingdom: riddle and fight by turns, treasure beside the way, and a wide chamber at the end. */
	public static DungeonLayout deep(long seed, DungeonTheme theme) {
		return deep(seed, theme, false);
	}

	public static DungeonLayout deep(long seed, DungeonTheme theme, boolean infused) {
		Random random = new Random(seed);
		random.nextInt(); // the first value of similar seeds is similar
		while (true) {
			List<Room> rooms = planDeep(random, theme);
			if (rooms != null) {
				return new DungeonLayout(seed, theme, rooms, infused ? Infusion.ABYSS : null);
			}
		}
	}

	private static List<Room> planDeep(Random random, DungeonTheme theme) {
		List<Room> rooms = new ArrayList<>();
		Set<Long> used = new HashSet<>();
		Direction forward = Direction.from2DDataValue(random.nextInt(4));
		rooms.add(new Room(0, -1, forward, new BlockPos(0, ENTRANCE_Y, 0), Type.ENTRANCE, Shape.OCTAGON, Feature.PILLARS, 7, 7, 7, 0));
		used.add(BlockPos.asLong(0, 0, 0));
		Room at = rooms.get(0);
		for (int i = 1; i < DEEP_WAY.length; i++) {
			Direction next = i == 1 ? forward : freeDirection(random, at, used);
			if (next == null) {
				return null;
			}
			at = DEEP_WAY[i] == Type.FINAL ? addGreat(rooms, used, at, next, theme == DungeonTheme.CATHEDRAL ? Chancel.HEIGHT : 17) : add(random, rooms, used, at, next, DEEP_WAY[i], MAX_STEP_DOWN - 1);
		}
		for (int treasures = 2, tries = 0; treasures > 0; tries++) {
			if (tries > 20) {
				return null;
			}
			int from = random.nextInt(DEEP_WAY.length - 1);
			if (DEEP_WAY[from] == Type.COMBAT && branch(random, rooms, used, from, Type.TREASURE, false)) {
				treasures--;
			}
		}
		// Nothing beside the last chamber: there is a master who breaks its walls and looks in from outside.
		Room last = rooms.get(DEEP_WAY.length - 1);
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (d != last.fromParent().getOpposite() && used.contains(cell(last.floor(), d))) {
				return null;
			}
		}
		return rooms;
	}

	/** How hard the riddle in that room is: 1 for the first, 2 for the second, 3 for the third; one more with an abyssal key. */
	public int riddleTier(Room room) {
		return Math.min(3, 1 + (int) rooms.stream().filter(r -> r.type() == Type.RIDDLE && r.index() < room.index()).count() + (infusion != null ? 1 : 0));
	}

	/** What is to be found out in that room. No riddle comes twice in a dungeon, and the doors are always among them. */
	public Riddle riddle(Room room) {
		List<Room> asking = rooms.stream().filter(r -> r.type() == Type.RIDDLE).toList();
		if (!asking.contains(room)) {
			throw new IllegalArgumentException("no riddle in " + room);
		}
		Random random = new Random(seed * 31 + 17);
		random.nextInt();
		List<Riddle> others = new ArrayList<>(List.of(Riddle.TRUE_ONE, Riddle.ORDER, Riddle.LAMPS));
		Collections.shuffle(others, random);
		List<Riddle> all = new ArrayList<>(others.subList(0, asking.size() - 1));
		all.add(random.nextInt(asking.size()), Riddle.DOORS);
		return all.get(asking.indexOf(room));
	}

	/** How hard the way over a chasm is, from 1 to 3: each fight before it makes it harder, and so does a sunlit key. */
	public int tier(Room course) {
		int fights = (int) rooms.stream().filter(r -> r.type() == Type.COMBAT && r.index() < course.index()).count();
		return Math.min(3, 1 + fights + (infusion != null ? 1 : 0));
	}

	/** How many times as much its monsters can take as those of the first dungeons. */
	public double toughness() {
		return theme.toughness() * (infusion != null ? 1.4 : 1.0);
	}

	/** How many times as hard its monsters hit. */
	public double force() {
		return theme.force() * (infusion != null ? 1.25 : 1.0);
	}

	/** Its name, as on the screen of whoever comes in. */
	public Component title() {
		return infusion == null ? theme.title() : Component.translatable("dungeon.delversrealm." + infusion.id, theme.title()).withStyle(infusion == Infusion.SUN ? ChatFormatting.YELLOW : infusion.colour);
	}

	/** Whether falling anywhere behind it leads back to the start of this room. The one in the middle of three has no such place. */
	public boolean isCheckpoint(Room room) {
		return room.type() == Type.COURSE && !(rooms.get(room.parent()).type() == Type.COURSE && childrenOf(room).stream().allMatch(r -> r.type() == Type.COURSE));
	}

	/** Rooms from the entrance to the throne, both included. */
	public static final int CASTLE_LENGTH = 10;

	private static List<Room> planCastle(Random random) {
		List<Room> rooms = new ArrayList<>();
		Set<Long> used = new HashSet<>();
		Direction forward = Direction.from2DDataValue(random.nextInt(4));
		rooms.add(new Room(0, -1, forward, new BlockPos(0, ENTRANCE_Y, 0), Type.ENTRANCE, Shape.OCTAGON, Feature.PILLARS, 7, 7, 7, 0));
		used.add(BlockPos.asLong(0, 0, 0));
		Room at = rooms.get(0);
		for (int i = 1; i < CASTLE_LENGTH; i++) {
			Direction next = i == 1 ? forward : freeDirection(random, at, used);
			if (next == null) {
				return null;
			}
			if (i == CASTLE_LENGTH - 1) {
				at = addGreat(rooms, used, at, next, 17);
			} else {
				at = add(random, rooms, used, at, next, Type.COMBAT);
			}
		}
		if (!branch(random, rooms, used, 4 + random.nextInt(2), Type.REST, false) || !branch(random, rooms, used, CASTLE_LENGTH - 2, Type.REST, false)) {
			return null;
		}
		for (int treasures = 3, tries = 0; treasures > 0; tries++) {
			if (tries > 20) {
				return null;
			}
			if (branch(random, rooms, used, 1 + random.nextInt(CASTLE_LENGTH - 2), Type.TREASURE, random.nextInt(5) < 2)) {
				treasures--;
			}
		}
		return rooms;
	}

	/** One attempt; null when the path ran into itself or a wanted side room found no space. */
	private static List<Room> plan(Random random) {
		List<Room> rooms = new ArrayList<>();
		Set<Long> used = new HashSet<>();
		int length = 6 + random.nextInt(3);
		Direction forward = Direction.from2DDataValue(random.nextInt(4));
		// The gate stands at the entrance's back wall.
		rooms.add(new Room(0, -1, forward, new BlockPos(0, ENTRANCE_Y, 0), Type.ENTRANCE, Shape.OCTAGON, Feature.PILLARS, 7, 7, 7, 0));
		used.add(BlockPos.asLong(0, 0, 0));
		Room at = rooms.get(0);
		for (int i = 1; i < length; i++) {
			Direction next = i == 1 ? forward : freeDirection(random, at, used);
			if (next == null) {
				return null;
			}
			at = add(random, rooms, used, at, next, i == length - 1 ? Type.FINAL : Type.COMBAT);
		}
		int mainEnd = length - 1;
		// A resting place shortly before the end, then treasure anywhere along the way (sometimes behind another fight).
		if (!branch(random, rooms, used, mainEnd - 1 - random.nextInt(2), Type.REST, false)) {
			return null;
		}
		int treasures = 2 + random.nextInt(2);
		for (int tries = 0; treasures > 0; tries++) {
			if (tries > 20) {
				return null;
			}
			if (branch(random, rooms, used, 1 + random.nextInt(mainEnd - 1), Type.TREASURE, random.nextInt(5) < 2)) {
				treasures--;
			}
		}
		return rooms;
	}

	private static boolean branch(Random random, List<Room> rooms, Set<Long> used, int from, Type type, boolean guarded) {
		Room at = rooms.get(from);
		Direction direction = freeDirection(random, at, used);
		if (direction == null) {
			return false;
		}
		if (guarded) {
			at = add(random, rooms, used, at, direction, Type.COMBAT);
			direction = freeDirection(random, at, used);
			if (direction == null) {
				return true; // a dead-end fight; the caller only counts it as one side room
			}
		}
		add(random, rooms, used, at, direction, type);
		return true;
	}

	private static Direction freeDirection(Random random, Room from, Set<Long> used) {
		List<Direction> free = new ArrayList<>();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (!used.contains(cell(from.floor(), d))) {
				free.add(d);
			}
		}
		return free.isEmpty() ? null : free.get(random.nextInt(free.size()));
	}

	private static long cell(BlockPos floor, Direction d) {
		return BlockPos.asLong(floor.getX() / CELL + d.getStepX(), 0, floor.getZ() / CELL + d.getStepZ());
	}

	/** The last chamber, wider than any other room, which leaves the corridor space for two steps only. */
	private static Room addGreat(List<Room> rooms, Set<Long> used, Room parent, Direction direction, int height) {
		used.add(cell(parent.floor(), direction));
		Room room = new Room(rooms.size(), parent.index(), direction, parent.floor().relative(direction, CELL).below(2), Type.FINAL, Shape.OCTAGON, Feature.PILLARS,
				13, 13, height, parent.depth() + 1);
		rooms.add(room);
		return room;
	}

	private static Room add(Random random, List<Room> rooms, Set<Long> used, Room parent, Direction direction, Type type) {
		return add(random, rooms, used, parent, direction, type, MAX_STEP_DOWN);
	}

	private static Room add(Random random, List<Room> rooms, Set<Long> used, Room parent, Direction direction, Type type, int deepestStep) {
		used.add(cell(parent.floor(), direction));
		BlockPos floor = parent.floor().relative(direction, CELL).below(random.nextInt(deepestStep + 1));
		Shape shape = type == Type.FINAL ? Shape.OCTAGON : type == Type.COURSE || type == Type.RIDDLE ? Shape.RECTANGLE : Shape.values()[random.nextInt(Shape.values().length)];
		int hx;
		int hz;
		int height;
		switch (type) {
			case FINAL -> {
				hx = 11;
				hz = 11;
				height = 14;
			}
			case COMBAT -> {
				hx = 7 + random.nextInt(4);
				hz = 7 + random.nextInt(4);
				height = 6 + random.nextInt(4);
			}
			case COURSE -> {
				hx = Course.REACH;
				hz = Course.REACH;
				height = 12;
			}
			case RIDDLE -> {
				hx = 10;
				hz = 10;
				height = 8;
			}
			default -> {
				hx = 5 + random.nextInt(2);
				hz = 5 + random.nextInt(2);
				height = 5 + random.nextInt(2);
			}
		}
		Feature feature = Feature.values()[random.nextInt(Feature.values().length)];
		Room room = new Room(rooms.size(), parent.index(), direction, floor, type, shape, feature, hx, hz, height, parent.depth() + 1);
		rooms.add(room);
		return room;
	}
}
