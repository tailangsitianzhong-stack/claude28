package com.delversrealm.dungeon;

import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.CourseWork.Kind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whether, and when, somebody can get over a chasm: every jump of a {@link Course} is made by the rules of {@link Leap}
 * at every tick of the time in which all its works repeat. No plan is used that cannot be crossed both ways, with a
 * little time to spare at each jump.
 */
public final class Crossing {
	private static final int ALL = CourseWork.ALL_CYCLES;
	private static final double RUN = 0.28;
	/** After landing it takes that long to see what is next and to turn to it. */
	private static final int REACTS = 6;
	/** On a stone with a boulder one keeps to one side: so far from the middle. Elsewhere there is only one place to be. */
	private static final double[] LANES = {-1.0, 1.0};
	private static final double[] MIDDLE = {0.0};

	/** A way from where one stands on a stone to where one stands on the next, and which stone is underfoot (-1: none). */
	private record Route(List<Vec3> path, List<Integer> on) {}

	private final Course course;
	private final List<Stone> way;
	private final boolean back;
	private final int spare;
	private final List<List<CourseWork>> works = new ArrayList<>();
	private final List<AABB> walls;
	private final boolean timed;
	/** For each stone, lane, lane on the next stone and tick: whether that is a good moment to leave. Null where nothing was found. */
	private final boolean[][][][] leaves;
	private final boolean possible;

	/**
	 * @param back  whether it is crossed from the exit to the entry
	 * @param spare for how many ticks in a row a jump has to be possible, whoever waits for it
	 */
	public Crossing(Course course, boolean back, int spare) {
		this.course = course;
		this.way = course.way();
		this.back = back;
		this.spare = spare;
		for (int i = 0; i < way.size(); i++) {
			int at = i;
			works.add(course.works.stream().filter(w -> w.at() == at).toList());
		}
		this.walls = course.works.stream().filter(CourseWork::hasPillar).map(CourseWork::pillar).toList();
		this.timed = course.works.stream().anyMatch(CourseWork::isTimed);
		this.leaves = new boolean[way.size()][][][];
		this.possible = search();
	}

	/** What is asked of a course of that difficulty. */
	public static int spare(int tier) {
		return tier == 1 ? 10 : tier == 2 ? 8 : 6;
	}

	/** Whether the whole way can be made, with some ticks to spare wherever one waits for the right moment. */
	public boolean possible() {
		return possible;
	}

	/** Which stone comes after that one. */
	public int next(int stone) {
		return back ? stone - 1 : stone + 1;
	}

	public int first() {
		return back ? way.size() - 1 : 0;
	}

	public int last() {
		return back ? 0 : way.size() - 1;
	}

	private CourseWork work(int stone, Kind kind) {
		return works.get(stone).stream().filter(w -> w.kind() == kind).findFirst().orElse(null);
	}

	/** Between that stone and the next. */
	private CourseWork between(int stone, Kind kind) {
		return work(Math.min(stone, next(stone)), kind);
	}

	// ---------------------------------------------------------------- where one stands and goes

	/** The part of a stone one stands on: only the middle of a runway. */
	private Stone ground(int stone) {
		Stone all = way.get(stone);
		if (work(stone, Kind.BOULDER) == null) {
			return all;
		}
		return all.wx() < all.wz() ? new Stone(all.x() + 1, all.z(), 1, all.wz(), all.y()) : new Stone(all.x(), all.z() + 1, all.wx(), 1, all.y());
	}

	/** Where one jumps off that stone towards the next: the middle of the block at its edge. */
	private Vec3 edge(int stone, double lane) {
		CourseWork pad = pad(stone);
		return pad != null ? pad.place() : Leap.nearest(ground(stone), goal(stone, 0.0)).add(aside(stone, lane));
	}

	/** The pad on that stone that one needs to get to the next. */
	private CourseWork pad(int stone) {
		return way.get(next(stone)).y() - way.get(stone).y() < 2 ? null : work(stone, Kind.PAD);
	}

	/** Where one lands coming from that stone. */
	public Vec3 goal(int stone, double lane) {
		Stone from = way.get(stone);
		int next = next(stone);
		Vec3 middle = new Vec3(from.middleX(), 0.0, from.middleZ());
		Stone to = ground(next);
		CourseWork pad = work(next, Kind.PAD);
		if (pad != null) { // not on the pad, which would throw one up again
			Vec3 best = null;
			for (int x = to.x(); x < to.x() + to.wx(); x++) {
				for (int z = to.z(); z < to.z() + to.wz(); z++) {
					Vec3 tile = new Vec3(x + 0.5, to.y(), z + 0.5);
					if (tile.distanceTo(pad.place()) > 0.1 && (best == null || flat(tile, middle) < flat(best, middle))) {
						best = tile;
					}
				}
			}
			return best;
		}
		return Leap.nearest(to, middle).add(aside(next, lane));
	}

	private static double flat(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	private Vec3 aside(int stone, double lane) {
		CourseWork boulder = lane == 0.0 ? null : work(stone, Kind.BOULDER);
		return boulder == null ? Vec3.ZERO : Vec3.atLowerCornerOf(boulder.facing().getClockWise().getUnitVec3i()).scale(lane);
	}

	private Leap leap(int stone, double lane, double landing) {
		Vec3 edge = edge(stone, lane);
		Vec3 goal = goal(stone, landing);
		CourseWork draft = between(stone, Kind.DRAFT);
		return pad(stone) != null ? Leap.thrown(edge, goal) : draft != null ? Leap.lifted(edge, goal, draft) : Leap.jump(edge, goal);
	}

	/** From the start of the run on that stone to the start of the run on the next; null if the jump cannot be made. */
	private Route route(int stone, double lane, double landing) {
		Leap leap = leap(stone, lane, landing);
		if (leap == null || !clear(leap, stone)) {
			return null;
		}
		List<Vec3> path = new ArrayList<>(leap.path());
		List<Integer> on = new ArrayList<>();
		int next = next(stone);
		for (int i = 0; i < path.size(); i++) {
			on.add(i < leap.takesOff() ? stone : i == path.size() - 1 ? next : -1);
		}
		if (next != last()) {
			Vec3 to = stand(next, landing);
			if (to == null) {
				return null;
			}
			for (int i = 0; i < REACTS; i++) {
				path.add(path.getLast());
				on.add(next);
			}
			while (path.getLast().distanceTo(to) > 0.05) {
				Vec3 rest = to.subtract(path.getLast());
				path.add(rest.length() < RUN ? to : path.getLast().add(rest.normalize().scale(RUN)));
				on.add(next);
			}
		}
		return new Route(path, on);
	}

	/** Where one waits on that stone for the moment to go on. */
	public Vec3 stand(int stone, double lane) {
		for (double landing : lanes(next(stone))) {
			Leap leap = leap(stone, lane, landing);
			if (leap != null) {
				return leap.path().getFirst();
			}
		}
		return null;
	}

	/** How far that place is from the middle of the block at the edge. */
	public double back(int stone, double lane) {
		return flat(stand(stone, lane), edge(stone, lane));
	}

	/** Whether nothing solid is in the way of that jump. */
	private boolean clear(Leap leap, int stone) {
		boolean high = Math.abs(way.get(next(stone)).y() - way.get(stone).y()) > 1;
		for (int i = 0; i < leap.path().size(); i++) {
			AABB body = body(leap.path().get(i)).deflate(0.01);
			if (walls.stream().anyMatch(body::intersects)) {
				return false;
			}
			if (high && i >= leap.takesOff() && way.stream().anyMatch(s -> body.intersects(new AABB(s.x(), s.y() - 2, s.z(), s.x() + s.wx(), s.y(), s.z() + s.wz())))) {
				return false;
			}
		}
		return true;
	}

	// ---------------------------------------------------------------- when that is safe

	private static AABB body(Vec3 feet) {
		return new AABB(feet.x - 0.3, feet.y, feet.z - 0.3, feet.x + 0.3, feet.y + 1.8, feet.z + 0.3);
	}

	private boolean safe(Vec3 feet, int on, long time) {
		AABB body = body(feet);
		for (CourseWork work : course.works) {
			if (work.moves() && work.hits(body, time) != null) {
				return false;
			}
		}
		if (on < 0) {
			return true;
		}
		for (CourseWork work : works.get(on)) {
			if (work.kind() == Kind.BLINK && work.phase(0, time) == CourseWork.GONE) {
				return false;
			}
			if (work.kind() == Kind.BRIDGE) {
				Stone stone = way.get(on);
				int x = Math.clamp((int) Math.floor(feet.x), stone.x(), stone.x() + stone.wx() - 1);
				int z = Math.clamp((int) Math.floor(feet.z), stone.z(), stone.z() + stone.wz() - 1);
				if (work.phase(work.tile(stone, x, z), time) == CourseWork.GONE) {
					return false;
				}
			}
		}
		return true;
	}

	private boolean safe(Route route, long time) {
		if (!timed) {
			return true;
		}
		for (int i = 0; i < route.path.size(); i++) {
			if (!safe(route.path.get(i), route.on.get(i), time + i)) {
				return false;
			}
		}
		return true;
	}

	/** The places next to each other on that stone which one can choose from. */
	private double[] lanes(int stone) {
		return work(stone, Kind.BOULDER) != null ? LANES : MIDDLE;
	}

	/** From the end to the start: when somebody who stands on a stone can still get to the end. */
	private boolean search() {
		boolean[][] good = null;
		for (int stone = last(); stone != first();) {
			int next = stone;
			stone = back ? stone + 1 : stone - 1;
			double[] lanes = lanes(stone);
			double[] landings = lanes(next);
			boolean[][] here = new boolean[lanes.length][ALL];
			leaves[stone] = new boolean[lanes.length][landings.length][];
			boolean any = false;
			for (int a = 0; a < lanes.length; a++) {
				boolean[] goes = new boolean[ALL];
				int runs = 0;
				for (int b = 0; b < landings.length; b++) {
					Route route = route(stone, lanes[a], landings[b]);
					if (route == null) {
						return false;
					}
					runs = leap(stone, lanes[a], landings[b]).takesOff();
					boolean[] leaves = inARow(moments(route, good == null ? null : good[b]));
					this.leaves[stone][a][b] = leaves;
					for (int t = 0; t < ALL; t++) {
						goes[t] |= leaves[t];
					}
				}
				// whoever stands there can wait as long as nothing happens to them
				int longest = work(stone, Kind.CRUMBLE) == null ? ALL : CourseWork.CRUMBLES - REACTS - runs - 8;
				Vec3 stands = stand(stone, lanes[a]);
				boolean[] stays = new boolean[ALL];
				for (int t = 0; t < ALL; t++) {
					stays[t] = safe(stands, stone, t);
				}
				for (int t = 0; t < ALL; t++) {
					for (int wait = 0; wait < longest && stays[(t + wait) % ALL] && !here[a][t]; wait++) {
						here[a][t] = goes[(t + wait) % ALL];
					}
					any |= here[a][t];
				}
			}
			if (!any) {
				return false;
			}
			good = here;
		}
		return true;
	}

	/** When one can leave by that route and is all right where it ends. */
	private boolean[] moments(Route route, boolean[] good) {
		boolean[] moments = new boolean[ALL];
		int length = route.path.size() - 1;
		for (int t = 0; t < ALL; t++) {
			moments[t] = (good == null || good[(t + length) % ALL]) && safe(route, t);
		}
		return moments;
	}

	/** Only those that come in a row long enough. */
	private boolean[] inARow(boolean[] moments) {
		boolean[] rows = new boolean[ALL];
		for (int t = 0; t < ALL; t++) {
			int run = 0;
			while (run < spare && moments[(t + run) % ALL]) {
				run++;
			}
			if (run >= spare) {
				for (int i = 0; i < spare; i++) {
					rows[(t + i) % ALL] = true;
				}
			}
		}
		return rows;
	}

	/** To which side of the next stone one should go when leaving that stone at that time, being on that side of it; NaN if one has to wait. */
	public double leave(int stone, double lane, long time) {
		int now = (int) Math.floorMod(time, (long) ALL);
		boolean[][] from = leaves[stone] == null ? new boolean[0][] : leaves[stone][Math.max(0, Arrays.binarySearch(lanes(stone), lane))];
		for (int b = 0; b < from.length; b++) {
			if (from[b][now] && from[b][(now + 2) % ALL]) {
				return lanes(next(stone))[b];
			}
		}
		return Double.NaN;
	}
}
