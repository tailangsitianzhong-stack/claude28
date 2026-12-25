package com.delversrealm.dungeon;

import com.delversrealm.dungeon.Course.Stone;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * How a player gets from one stone to the next, by the numbers the game itself moves players with: a sprint from the
 * middle of the last block, a jump with one foot already over the edge, and a little steering in the air.
 *
 * @param path     where the feet are, tick by tick, from the start of the run until they stand on the next stone
 * @param takesOff how many of those ticks are spent on the first stone
 */
record Leap(List<Vec3> path, int takesOff) {
	private static final double GROUND = 0.546;
	private static final double RUNS = 0.13 * 0.98;
	private static final double AIR = 0.91;
	private static final double STEERS = 0.026 * 0.98;
	private static final double JUMPS = 0.42;
	/** Where to stand before the run, and how far a foot may stick out over the edge: both from the middle of the last block. */
	private static final double[] BACK = {0.45, 0.4, 0.35, 0.3, 0.25, 0.2};
	/** From the middle of a pad, so that one does not stand on it yet. */
	private static final double BESIDE_PAD = 1.0;
	private static final double EDGE = 0.72;

	/** The place on a stone, half a block from its edges, that is nearest to another. */
	static Vec3 nearest(Stone on, Vec3 to) {
		return new Vec3(Math.clamp(to.x, on.x() + 0.5, on.x() + on.wx() - 0.5), on.y(), Math.clamp(to.z, on.z() + 0.5, on.z() + on.wz() - 0.5));
	}

	/** An ordinary jump; null if it falls short. */
	static Leap jump(Vec3 edge, Vec3 goal) {
		return fly(edge, goal, JUMPS, null);
	}

	/** Thrown up by a pad in the middle of that block; null if it falls short. */
	static Leap thrown(Vec3 pad, Vec3 goal) {
		return fly(pad, goal, CourseWork.PAD_SPEED, null);
	}

	/** A jump into rising air and out of it at the top; null if it falls short. */
	static Leap lifted(Vec3 edge, Vec3 goal, CourseWork draft) {
		return fly(edge, goal, JUMPS, draft);
	}

	/** Whoever stands in the right place takes the last step before the jump right at the edge. */
	private static Leap fly(Vec3 from, Vec3 goal, double up, CourseWork draft) {
		if (up != JUMPS) {
			return fly(from, goal, up, draft, BESIDE_PAD);
		}
		for (double back : BACK) {
			Leap leap = fly(from, goal, up, draft, back);
			if (leap != null) {
				return leap;
			}
		}
		return null;
	}

	/** How far one still gets without steering until one is down at that height. */
	private static double glides(double v, double y, double rises, double ground) {
		double far = 0.0;
		do {
			far += v;
			v *= AIR;
			y += rises;
			rises = (rises - 0.08) * 0.98;
		} while (y > ground || rises > 0.0);
		return far;
	}

	private static Leap fly(Vec3 from, Vec3 goal, double up, CourseWork draft, double back) {
		Vec3 flat = goal.subtract(from).multiply(1.0, 0.0, 1.0);
		double far = flat.length();
		Vec3 way = flat.normalize();
		List<Vec3> path = new ArrayList<>();
		boolean pad = up != JUMPS;
		double s = -back;
		double v = 0.0;
		path.add(from.add(way.scale(s)));
		while (s + v + RUNS < (pad ? 0.0 : EDGE)) { // the run
			v += RUNS;
			s += v;
			v *= GROUND;
			path.add(from.add(way.scale(s)));
		}
		int takesOff = path.size();
		double y = from.y;
		double rises = pad ? (up - 0.08) * 0.98 : up; // a pad throws at the end of a tick, a jump comes at its start
		v += RUNS + (pad ? 0.0 : 0.2);
		boolean ground = true;
		for (int t = 0; t < 120; t++) {
			if (!ground) {
				double rest = (draft != null && y < goal.y + 1.6 && s < far / 2.0 + 0.6 ? far / 2.0 : far) - s;
				double glide = draft != null ? v / (1.0 - AIR) : glides(v, y, rises, goal.y);
				v += glide < rest ? STEERS : glide > rest + 0.35 ? -0.0196 : 0.0;
			}
			s += v;
			y += rises;
			Vec3 at = new Vec3(from.x + way.x * s, y, from.z + way.z * s);
			if (rises < 0.0 && y <= goal.y && y - rises >= goal.y - 1.0E-6) {
				path.add(new Vec3(at.x, goal.y, at.z));
				return s >= far - 0.72 && s <= far + 0.75 ? new Leap(path, takesOff) : null;
			}
			path.add(at);
			if (y < goal.y - 4.0 && draft == null || y < -5.0) {
				return null;
			}
			v *= ground ? GROUND : AIR;
			ground = false;
			rises = (rises - 0.08) * 0.98;
			if (draft != null && draft.lifts(at)) {
				rises = Math.max(rises, Math.min(rises + CourseWork.DRAFT_LIFTS, CourseWork.DRAFT_FASTEST));
			}
		}
		return null;
	}
}
