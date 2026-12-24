package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Direction;

/**
 * The way over the chasm of one {@link DungeonLayout.Type#COURSE} room: a ledge at the door, stones that wind through the
 * room, and a ledge at the next door. Like the plan of the whole dungeon it follows from the seed alone. Every jump can be
 * made both ways by a player who has nothing but their own legs, and no stone is so near to a later one that some could be left out easily.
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

	private Course(Stone entry, Stone exit, List<Stone> stones) {
		this.entry = entry;
		this.exit = exit;
		this.stones = List.copyOf(stones);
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

	public static Course of(DungeonLayout layout, Room room) {
		Direction in = room.fromParent();
		Direction out = layout.childrenOf(room).getFirst().fromParent();
		int tier = layout.tier(room);
		Random random = new Random(layout.seed * 31L + room.index() * 7919L);
		random.nextInt(); // the first value of similar seeds is similar
		Stone entry = ledge(in.getOpposite());
		Stone exit = ledge(out);
		while (true) {
			List<Stone> stones = plan(random, entry, exit, in, out, tier);
			if (stones != null) {
				return new Course(entry, exit, stones);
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
	private static List<Stone> plan(Random random, Stone entry, Stone exit, Direction in, Direction out, int tier) {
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
		int next = 0;
		while (way.size() < 24) {
			Stone last = way.getLast();
			if (next == by.length && Math.abs(last.y) <= 1 && last.gap(exit) <= widest(tier, last.y)) {
				// None but the last may be near the exit, or those after it could be left out.
				return last.gap(exit) < 1.0 || way.stream().anyMatch(s -> s != last && s.gap(exit) < APART) ? null : way.subList(1, way.size());
			}
			double tx = next < by.length ? by[next][0] : exit.middleX();
			double tz = next < by.length ? by[next][1] : exit.middleZ();
			Stone stone = null;
			for (int tries = 0; tries < 60 && stone == null; tries++) {
				stone = stone(random, way, exit, tx, tz, tier, next == by.length);
			}
			if (stone == null) {
				return null;
			}
			way.add(stone);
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
	private static Stone stone(Random random, List<Stone> way, Stone exit, double tx, double tz, int tier, boolean towardsExit) {
		Stone last = way.getLast();
		// The harder, the smaller.
		int wx = size(random, tier);
		int wz = size(random, tier);
		int step = random.nextInt(4);
		int y = last.y + (step == 0 ? 1 : step == 1 ? -1 : 0);
		if (y < LOWEST || y > HIGHEST) {
			return null;
		}
		double widest = widest(tier, y - last.y);
		double turn = Math.atan2(tz - last.middleZ(), tx - last.middleX()) + (random.nextDouble() - 0.5) * 1.6;
		double far = (last.wx + last.wz + wx + wz) / 4.0 + 1.0 + random.nextDouble() * 2.5;
		int x = (int) Math.round(last.middleX() + Math.cos(turn) * far - wx / 2.0);
		int z = (int) Math.round(last.middleZ() + Math.sin(turn) * far - wz / 2.0);
		Stone stone = new Stone(x, z, wx, wz, y);
		// Not at the wall, where there is no room for the head of whoever jumps along it.
		if (x < 1 - REACH || z < 1 - REACH || x + wx > REACH || z + wz > REACH) {
			return null;
		}
		double gap = stone.gap(last);
		if (gap < (tier == 1 ? 1.0 : 2.0) - (step < 2 ? 1.0 : 0.0) || gap < 1.0 || gap > widest) {
			return null;
		}
		for (Stone other : way) {
			if (other != last && stone.gap(other) < APART) {
				return null;
			}
		}
		return stone.gap(exit) < (towardsExit ? 1.0 : APART) ? null : stone;
	}

	private static int size(Random random, int tier) {
		return tier == 1 ? 2 + random.nextInt(2) : tier == 2 ? 1 + random.nextInt(2) : random.nextInt(3) == 0 ? 2 : 1;
	}
}
