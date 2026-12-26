package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.CourseWork.Kind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The way over the chasm of one {@link DungeonLayout.Type#COURSE} room: a ledge at the door, stones that wind through the
 * room, and a ledge at the next door. Like the plan of the whole dungeon it follows from the seed alone. Every jump can be
 * made both ways by a player who has nothing but their own legs, and no stone is so near to a later one that some could be
 * left out easily. What makes the way harder are the {@link CourseWork}s; {@link Crossing} makes sure that it can be crossed all the same.
 */
public final class Course {
	/** The room reaches from -REACH to REACH around its centre, both ways. */
	public static final int REACH = 11;
	/** How far the ledges reach into the room, and to either side of the door. */
	public static final int LEDGE = 3;
	public static final int LEDGE_SIDE = 3;
	/** Stones lie between so much below and so much above the doors. */
	private static final int LOWEST = -1;
	private static final int HIGHEST = 2;
	/** From a stone to any but its neighbours in the row, in blocks of air. */
	private static final double APART = 3.0;
	/** From a pad, which throws one far, and the same to the exit. */
	private static final double PAD_APART = 4.5;
	private static final double PAD_APART_EXIT = 7.0;
	/** How much higher the stone after a pad is. */
	private static final int THROWN = 3;
	/** The height above the stones in which the blade of a pendulum swings, and how far it does to each side. */
	private static final double BLADE_HEIGHT = 1.3;
	private static final double SWINGS = 3.2;
	private static final double CEILING = 12.0;

	/** Something to stand on: its first corner and size in blocks from the centre of the room, and its walking height above the doors. */
	public record Stone(int x, int z, int wx, int wz, int y) {
		/** Blocks of air between the two, as the crow flies. */
		public double gap(Stone other) {
			int gx = Math.max(0, Math.max(other.x - x - wx, x - other.x - other.wx));
			int gz = Math.max(0, Math.max(other.z - z - wz, z - other.z - other.wz));
			return Math.hypot(gx, gz);
		}

		public boolean contains(int px, int pz) {
			return px >= x && px < x + wx && pz >= z && pz < z + wz;
		}

		public double middleX() {
			return x + wx / 2.0;
		}

		public double middleZ() {
			return z + wz / 2.0;
		}
	}

	/** Where one comes in, and where one gets to. */
	public final Stone entry;
	public final Stone exit;
	/** What lies between them, in the order of the way. */
	public final List<Stone> stones;
	public final List<CourseWork> works;

	private Course(Stone entry, Stone exit, List<Stone> stones, List<CourseWork> works) {
		this.entry = entry;
		this.exit = exit;
		this.stones = List.copyOf(stones);
		this.works = List.copyOf(works);
	}

	/** All of it from door to door. */
	public List<Stone> way() {
		List<Stone> way = new ArrayList<>(stones);
		way.addFirst(entry);
		way.addLast(exit);
		return way;
	}

	/** The widest gap on a way of that difficulty: with a step up or down it is less, whichever way one goes. */
	public static double widest(int tier, int step) {
		double level = tier == 1 ? 2.3 : tier == 2 ? 2.9 : 3.2;
		return step == 0 ? level : level - 0.9;
	}

	// ---------------------------------------------------------------- planning

	private record Key(long seed, DungeonTheme theme, int room, boolean sunlit) {}

	private static final int KEPT = 128;
	private static final Map<Key, Course> PLANNED = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, Course> eldest) {
			return size() > KEPT;
		}
	});

	public static Course of(DungeonLayout layout, Room room) {
		Key key = new Key(layout.seed, layout.theme, room.index(), layout.infusion != null);
		Course known = PLANNED.get(key);
		if (known == null) {
			known = plan(layout, room);
			PLANNED.put(key, known);
		}
		return known;
	}

	/** What waits in a room: one kind of work each at first, and all three of the dungeon in the last. */
	private static List<Kind> kinds(DungeonLayout layout, Room room) {
		Kind[] own = switch (layout.theme) {
			case TOMB -> new Kind[] {Kind.CRUMBLE, Kind.SPEARS, Kind.BOULDER};
			case MIST -> new Kind[] {Kind.BRIDGE, Kind.PAD, Kind.DRAFT};
			default -> new Kind[] {Kind.BLINK, Kind.RAM, Kind.PENDULUM};
		};
		int number = (int) layout.rooms.stream().filter(r -> r.type() == DungeonLayout.Type.COURSE && r.index() < room.index()).count();
		return switch (number) {
			case 0 -> List.of(own[0]);
			case 1 -> List.of(own[1]);
			case 2 -> List.of(own[2]);
			case 3 -> List.of(own[0], own[1]);
			case 4 -> List.of(own[2], own[0]);
			case 5 -> List.of(own[1], own[2]);
			default -> List.of(own);
		};
	}

	/** Ticks until such a work starts again: fewer where the sun shines. */
	private static int cycle(Kind kind, boolean sunlit) {
		return switch (kind) {
			case BLINK -> sunlit ? 60 : 80;
			case RAM -> sunlit ? 60 : 80;
			case SPEARS, PENDULUM -> sunlit ? 48 : 60;
			case BOULDER -> 60; // it takes that long to roll down
			case BRIDGE -> 120; // with less its first tiles are gone before one is over
			default -> CourseWork.ALL_CYCLES;
		};
	}

	private static Course plan(DungeonLayout layout, Room room) {
		Direction in = room.fromParent();
		Direction out = layout.childrenOf(room).getFirst().fromParent();
		int tier = layout.tier(room);
		List<Kind> kinds = kinds(layout, room);
		Random random = new Random(layout.seed * 31L + room.index() * 7919L);
		random.nextInt(); // the first value of similar seeds is similar
		Stone entry = ledge(in.getOpposite());
		Stone exit = ledge(out);
		while (true) {
			List<CourseWork> built = new ArrayList<>();
			List<Stone> stones = plan(random, entry, exit, in, out, tier, layout.infusion != null, kinds, built);
			if (stones == null) {
				continue;
			}
			Course bare = new Course(entry, exit, stones, built.stream().filter(w -> !w.moves() || w.kind() == Kind.DRAFT).toList());
			if (!new Crossing(bare, false, Crossing.spare(tier)).possible() || !new Crossing(bare, true, Crossing.spare(tier)).possible()) {
				continue;
			}
			for (int tries = 0; tries < 12; tries++) {
				List<CourseWork> works = new ArrayList<>(built);
				if (!fit(random, entry, exit, stones, tier, layout.infusion != null, kinds, works)) {
					continue;
				}
				Course course = new Course(entry, exit, stones, works);
				if (new Crossing(course, false, Crossing.spare(tier)).possible() && new Crossing(course, true, Crossing.spare(tier)).possible()) {
					return course;
				}
				if (works.size() == built.size()) {
					break; // it would be the same again
				}
			}
		}
	}

	/** In front of the door in the wall on that side. */
	private static Stone ledge(Direction side) {
		int along = 2 * LEDGE_SIDE + 1;
		return switch (side) {
			case WEST -> new Stone(-REACH, -LEDGE_SIDE, LEDGE, along, 0);
			case EAST -> new Stone(REACH - LEDGE + 1, -LEDGE_SIDE, LEDGE, along, 0);
			case NORTH -> new Stone(-LEDGE_SIDE, -REACH, along, LEDGE, 0);
			default -> new Stone(-LEDGE_SIDE, REACH - LEDGE + 1, along, LEDGE, 0);
		};
	}

	/** One attempt; null when it led nowhere. */
	private static List<Stone> plan(Random random, Stone entry, Stone exit, Direction in, Direction out, int tier, boolean sunlit, List<Kind> kinds, List<CourseWork> works) {
		// Not straight to the other door but by way of corners of the room.
		double[][] by;
		if (in == out) {
			Direction side = random.nextBoolean() ? in.getClockWise() : in.getCounterClockWise();
			by = new double[][] {towards(in, -4, side, 7), towards(in, 4, side, -7)};
		} else {
			by = new double[][] {towards(in, 0, out, -7), towards(in, 7, out, -5)};
		}
		List<Stone> way = new ArrayList<>();
		way.add(entry);
		List<Kind> build = new ArrayList<>(kinds.stream().filter(Course::isBuilt).toList());
		Collections.shuffle(build, random);
		int next = 0;
		while (way.size() < 24) {
			Stone last = way.getLast();
			if (next == by.length && build.isEmpty() && Math.abs(last.y) <= 1 && last.gap(exit) <= widest(tier, last.y)) {
				// None but the last may be near the exit, or those after it could be left out.
				return last.gap(exit) < 1.0 || !jumps(last, exit) || !leaves(way.size() - 1, last, exit, works) || way.stream().anyMatch(s -> s != last && s.gap(exit) < APART) ? null : way.subList(1, way.size());
			}
			double tx = next < by.length ? by[next][0] : exit.middleX();
			double tz = next < by.length ? by[next][1] : exit.middleZ();
			boolean built = false;
			if (!build.isEmpty() && random.nextBoolean()) {
				for (int tries = 0; tries < 60 && !built; tries++) {
					built = build(random, build.getFirst(), way, exit, tx, tz, tier, sunlit, works);
				}
			}
			Stone stone = null;
			if (built) {
				build.removeFirst();
				stone = way.getLast();
			} else {
				for (int tries = 0; tries < 60 && stone == null; tries++) {
					stone = stone(random, way, exit, tx, tz, tier, next == by.length && build.isEmpty(), works);
				}
				if (stone == null) {
					return null;
				}
				way.add(stone);
			}
			if (next < by.length && Math.hypot(stone.middleX() - tx, stone.middleZ() - tz) < 3.5) {
				next++;
			}
		}
		return null;
	}

	private static double[] towards(Direction a, int far, Direction b, int aside) {
		return new double[] {a.getStepX() * far + b.getStepX() * aside + 0.5, a.getStepZ() * far + b.getStepZ() * aside + 0.5};
	}

	/** The next stone on the way to the given spot; null if this one does not fit. */
	private static Stone stone(Random random, List<Stone> way, Stone exit, double tx, double tz, int tier, boolean towardsExit, List<CourseWork> works) {
		Stone last = way.getLast();
		// The harder, the smaller.
		int wx = size(random, tier);
		int wz = size(random, tier);
		int step = random.nextInt(4);
		int y = last.y + (step == 0 ? 1 : step == 1 ? -1 : 0);
		if (last.y > HIGHEST) {
			y = last.y - (step < 3 ? 1 : 0); // down again from where a pad or a draft led
		} else if (y < LOWEST || y > HIGHEST) {
			return null;
		}
		double widest = widest(tier, y - last.y);
		double turn = Math.atan2(tz - last.middleZ(), tx - last.middleX()) + (random.nextDouble() - 0.5) * 1.6;
		double far = (last.wx + last.wz + wx + wz) / 4.0 + 1.0 + random.nextDouble() * 2.5;
		int x = (int) Math.round(last.middleX() + Math.cos(turn) * far - wx / 2.0);
		int z = (int) Math.round(last.middleZ() + Math.sin(turn) * far - wz / 2.0);
		Stone stone = new Stone(x, z, wx, wz, y);
		double gap = stone.gap(last);
		if (gap < (tier == 1 ? 1.0 : 2.0) - (y != last.y ? 1.0 : 0.0) || gap < 1.0 || gap > widest) {
			return null;
		}
		return fits(stone, way, exit, works) && stone.gap(exit) >= (towardsExit ? 1.0 : APART) && jumps(last, stone) ? stone : null;
	}

	/** Whether one can jump from either to the other. */
	private static boolean jumps(Stone a, Stone b) {
		Vec3 from = edge(a, b);
		Vec3 to = edge(b, a);
		return Leap.jump(from, to) != null && Leap.jump(to, from) != null;
	}

	/** The middle of the block of a stone that is nearest to another. */
	private static Vec3 edge(Stone on, Stone to) {
		return Leap.nearest(on, new Vec3(to.middleX(), 0.0, to.middleZ()));
	}

	/** Whether there is a place for that stone after the others. */
	private static boolean fits(Stone stone, List<Stone> way, Stone exit, List<CourseWork> works) {
		// Not at the wall, where there is no room for the head of whoever jumps along it.
		if (stone.x < 1 - REACH || stone.z < 1 - REACH || stone.x + stone.wx > REACH || stone.z + stone.wz > REACH) {
			return false;
		}
		if (!leaves(way.size() - 1, way.getLast(), stone, works)) {
			return false;
		}
		for (int i = 0; i < way.size() - 1; i++) {
			if (stone.gap(way.get(i)) < APART + Math.max(0, Math.abs(way.get(i).y - stone.y) - 1) * 0.5) {
				return false;
			}
		}
		for (CourseWork work : works) {
			if (work.kind() == Kind.PAD && work.at() < way.size() - 1 && stone.gap(way.get(work.at())) < PAD_APART
					|| work.kind() == Kind.DRAFT && work.at() < way.size() - 1 && stone.gap(footprint(work)) < APART) {
				return false;
			}
		}
		return true;
	}

	/** A long stone is left at its other end only. */
	private static boolean leaves(int index, Stone from, Stone to, List<CourseWork> works) {
		CourseWork at = works.stream().filter(w -> w.at() == index && (w.kind() == Kind.BOULDER || w.kind() == Kind.BRIDGE)).findFirst().orElse(null);
		if (at == null) {
			return true;
		}
		Direction on = at.kind() == Kind.BOULDER ? at.facing().getOpposite() : at.facing();
		return beyond(from, to, on) >= 1 && beside(from, to, on) < 1.0;
	}

	/** Blocks of air between the two in that direction. */
	private static int beyond(Stone from, Stone to, Direction on) {
		return switch (on) {
			case EAST -> to.x - from.x - from.wx;
			case WEST -> from.x - to.x - to.wx;
			case SOUTH -> to.z - from.z - from.wz;
			default -> from.z - to.z - to.wz;
		};
	}

	/** Blocks of air between the two to the side of that direction. */
	private static int beside(Stone from, Stone to, Direction on) {
		return on.getAxis() == Direction.Axis.X ? Math.max(0, Math.max(to.z - from.z - from.wz, from.z - to.z - to.wz))
				: Math.max(0, Math.max(to.x - from.x - from.wx, from.x - to.x - to.wx));
	}

	private static Stone footprint(CourseWork draft) {
		return new Stone((int) Math.floor(draft.place().x) - 1, (int) Math.floor(draft.place().z) - 1, 3, 3, 0);
	}

	// ---------------------------------------------------------------- works that need stones of their own

	private static boolean isBuilt(Kind kind) {
		return kind == Kind.BOULDER || kind == Kind.BRIDGE || kind == Kind.PAD || kind == Kind.DRAFT;
	}

	/** One attempt to go on with such a work; nothing has changed if it fails. */
	private static boolean build(Random random, Kind kind, List<Stone> way, Stone exit, double tx, double tz, int tier, boolean sunlit, List<CourseWork> works) {
		Stone last = way.getLast();
		int at = way.size();
		return switch (kind) {
			case BOULDER, BRIDGE -> {
				double dx = tx - last.middleX();
				double dz = tz - last.middleZ();
				boolean alongX = random.nextInt(4) == 0 ? Math.abs(dx) < Math.abs(dz) : Math.abs(dx) > Math.abs(dz);
				Direction on = alongX ? dx > 0.0 ? Direction.EAST : Direction.WEST : dz > 0.0 ? Direction.SOUTH : Direction.NORTH;
				boolean boulder = kind == Kind.BOULDER;
				int length = boulder ? 7 : 5 + tier;
				int wide = boulder ? 3 : 1;
				int gap = tier == 1 ? 1 + random.nextInt(2) : 2;
				int far = switch (on) {
					case EAST -> last.x + last.wx + gap;
					case WEST -> last.x - gap - length;
					case SOUTH -> last.z + last.wz + gap;
					default -> last.z - gap - length;
				};
				int start = alongX ? last.z : last.x;
				int along = start - wide / 2 + random.nextInt(alongX ? last.wz : last.wx);
				Stone stone = alongX ? new Stone(far, along, length, wide, last.y) : new Stone(along, far, wide, length, last.y);
				if (!fits(stone, way, exit, works) || stone.gap(exit) < APART) {
					yield false;
				}
				way.add(stone);
				int cycle = cycle(kind, sunlit);
				works.add(new CourseWork(kind, at, new Vec3(stone.middleX(), stone.y, stone.middleZ()), boulder ? on.getOpposite() : on, 0.0, length, wide, cycle, random.nextInt(cycle)));
				yield true;
			}
			case PAD -> {
				Stone pad = beside(random, last, 2, 2, random.nextInt(tier == 1 ? 2 : 3) == 0 ? 1 : 2, tx, tz, 0);
				if (last.y > 1 || last.gap(pad) < 1.0 || last.gap(pad) > widest(tier, 0) || !fits(pad, way, exit, works) || pad.gap(exit) < PAD_APART_EXIT) {
					yield false;
				}
				int size = tier == 3 ? 1 + random.nextInt(2) : 2;
				Stone up = beside(random, pad, size, size, 2 + random.nextInt(2), tx, tz, THROWN);
				way.add(pad);
				if (!jumps(last, pad) || up.gap(pad) < 2.0 || up.gap(pad) > 3.7 || !fits(up, way, exit, works) || up.gap(exit) < APART + 1.0) {
					way.removeLast();
					yield false;
				}
				Vec3 tile = edge(pad, up);
				tile = new Vec3(Math.floor(tile.x) + 0.5, pad.y, Math.floor(tile.z) + 0.5);
				if (Leap.thrown(tile, edge(up, pad)) == null) {
					way.removeLast();
					yield false;
				}
				way.add(up);
				works.add(new CourseWork(kind, at, tile, Direction.UP, 0.0, 0.0, 0.0, CourseWork.ALL_CYCLES, 0));
				yield true;
			}
			default -> {
				int size = tier == 3 ? 1 + random.nextInt(2) : 2;
				int up = random.nextInt(3);
				Stone stone = beside(random, last, size, size, 5 + random.nextInt(2), tx, tz, up);
				if (at == 1 || stone.y > THROWN || stone.gap(last) < 5.0 || stone.gap(last) > 6.5 || stone.gap(exit) < APART || !fits(stone, way, exit, works)) {
					yield false;
				}
				Vec3 from = edge(last, stone);
				Vec3 to = edge(stone, last);
				Vec3 foot = new Vec3(Math.floor((from.x + to.x) / 2.0) + 0.5, -FOOT, Math.floor((from.z + to.z) / 2.0) + 0.5);
				CourseWork draft = new CourseWork(kind, at - 1, foot, Direction.UP, 0.0, stone.y + 3 + FOOT, 3.0, CourseWork.ALL_CYCLES, 0);
				Stone print = footprint(draft);
				if (Leap.lifted(from, to, draft) == null || Leap.lifted(to, from, draft) == null || print.gap(last) < 1.0 || print.gap(stone) < 1.0 || print.gap(exit) < APART || way.stream().anyMatch(s -> s != last && s.gap(print) < APART)) {
					yield false;
				}
				way.add(stone);
				works.add(draft);
				yield true;
			}
		};
	}

	/** So far below the doors a draft starts. */
	private static final int FOOT = 4;

	/** A stone of that size in about the right direction, with about that much air in between. */
	private static Stone beside(Random random, Stone last, int wx, int wz, int gap, double tx, double tz, int up) {
		double turn = Math.atan2(tz - last.middleZ(), tx - last.middleX()) + (random.nextDouble() - 0.5) * 1.8;
		double far = (last.wx + last.wz + wx + wz) / 4.0 + gap;
		return new Stone((int) Math.round(last.middleX() + Math.cos(turn) * far - wx / 2.0), (int) Math.round(last.middleZ() + Math.sin(turn) * far - wz / 2.0), wx, wz, last.y + up);
	}

	// ---------------------------------------------------------------- works on and between any stones

	/** One attempt to give the stones the works that need none of their own; false if there was no place for one. */
	private static boolean fit(Random random, Stone entry, Stone exit, List<Stone> stones, int tier, boolean sunlit, List<Kind> kinds, List<CourseWork> works) {
		List<Stone> way = new ArrayList<>(stones);
		way.addFirst(entry);
		way.addLast(exit);
		List<Integer> free = new ArrayList<>();
		for (int i = 1; i <= stones.size(); i++) {
			int at = i;
			if (works.stream().noneMatch(w -> w.at() == at)) {
				free.add(i);
			}
		}
		Collections.shuffle(free, random);
		for (Kind kind : kinds) {
			if (isBuilt(kind)) {
				continue;
			}
			switch (kind) {
				case BLINK -> {
					// some in a row, in turns
					int row = tier == 3 ? 3 : 2;
					int from = 1 + random.nextInt(Math.max(1, stones.size() - row + 1));
					int cycle = cycle(kind, sunlit);
					int ahead = random.nextInt(cycle);
					for (int i = from; i < from + row; i++) {
						if (!free.remove((Integer) i)) {
							return false;
						}
						works.add(new CourseWork(kind, i, on(way.get(i)), Direction.UP, 0.0, 0.0, 0.0, cycle, (ahead + (i - from) % 2 * cycle / 2) % cycle));
					}
				}
				case CRUMBLE -> {
					int count = Math.min(tier + 1, free.size() - 1);
					for (int i = 0; i < count; i++) {
						int at = free.removeFirst();
						works.add(new CourseWork(kind, at, on(way.get(at)), Direction.UP, 0.0, 0.0, 0.0, CourseWork.ALL_CYCLES, 0));
					}
				}
				case RAM, SPEARS -> {
					int cycle = cycle(kind, sunlit);
					for (int count = tier == 1 || kinds.size() == 3 ? 1 : 2; count > 0; count--) {
						CourseWork ram = null;
						for (int i = 0; i < free.size() && ram == null; i++) {
							Direction side = Direction.from2DDataValue(random.nextInt(4));
							ram = pillar(kind, way, free.get(i), side, cycle, random.nextInt(cycle));
						}
						if (ram == null) {
							return false;
						}
						free.remove((Integer) ram.at());
						works.add(ram);
					}
				}
				default -> {
					for (int count = tier == 3 && kinds.size() < 3 ? 2 : 1; count > 0; count--) {
						int at = random.nextInt(way.size() - 1);
						Vec3 from = edge(way.get(at), way.get(at + 1));
						Vec3 to = edge(way.get(at + 1), way.get(at));
						Vec3 middle = from.add(to).scale(0.5);
						double height = CEILING - Math.max(from.y, to.y) - BLADE_HEIGHT;
						CourseWork blade = new CourseWork(kind, at, new Vec3(middle.x, CEILING, middle.z), Direction.UP,
								Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)), height, SWINGS, cycle(kind, sunlit), random.nextInt(cycle(kind, sunlit)));
						Vec3 side = blade.across().scale(SWINGS + CourseWork.BLADE);
						if (works.stream().anyMatch(w -> w.kind() == kind && w.at() == at) || way.get(at).gap(way.get(at + 1)) < 1.9 || !inside(middle.add(side)) || !inside(middle.subtract(side))) {
							return false;
						}
						works.add(blade);
					}
				}
			}
		}
		return true;
	}

	private static boolean inside(Vec3 at) {
		return Math.abs(at.x - 0.5) < REACH + 0.4 && Math.abs(at.z - 0.5) < REACH + 0.4;
	}

	private static Vec3 on(Stone stone) {
		return new Vec3(stone.middleX(), stone.y, stone.middleZ());
	}

	/** Whether somebody who jumps to that stone or from it comes that way. */
	private static boolean isPassed(List<Stone> way, int at, Stone foot) {
		for (int other = at - 1; other <= at + 1; other += 2) {
			Vec3 near = edge(way.get(at), way.get(other));
			Vec3 far = edge(way.get(other), way.get(at));
			for (double part = 0.0; part <= 1.0; part += 0.05) {
				double x = near.x + (far.x - near.x) * part;
				double z = near.z + (far.z - near.z) * part;
				if (x > foot.x - 0.35 && x < foot.x + foot.wx + 0.35 && z > foot.z - 0.35 && z < foot.z + foot.wz + 0.35) {
					return true;
				}
			}
		}
		return false;
	}

	/** A pillar on that side of a stone, out of which something comes; null if there is no place for it. */
	private static CourseWork pillar(Kind kind, List<Stone> way, int at, Direction side, int cycle, int ahead) {
		Stone stone = way.get(at);
		boolean alongX = side.getAxis() == Direction.Axis.X;
		double deep = alongX ? stone.wx : stone.wz;
		int wide = alongX ? stone.wz : stone.wx;
		Vec3 front = on(stone).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(deep / 2.0));
		Stone foot = new Stone(alongX ? side == Direction.EAST ? stone.x + stone.wx : stone.x - 1 : stone.x,
				alongX ? stone.z : side == Direction.SOUTH ? stone.z + stone.wz : stone.z - 1, alongX ? 1 : wide, alongX ? wide : 1, stone.y);
		if (foot.x < -REACH || foot.z < -REACH || foot.x + foot.wx > REACH + 1 || foot.z + foot.wz > REACH + 1
				|| way.stream().anyMatch(s -> s != stone && s.gap(foot) < 1.0) || isPassed(way, at, foot)) {
			return null;
		}
		return new CourseWork(kind, at, front, side.getOpposite(), 0.0, deep + 0.1, wide, cycle, ahead);
	}

	private static int size(Random random, int tier) {
		return tier == 1 ? 2 + random.nextInt(2) : tier == 2 ? 1 + random.nextInt(2) : random.nextInt(3) == 0 ? 2 : 1;
	}
}
