package com.delversrealm.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Something that makes the way over a chasm harder, or possible at all (see {@link Course}). Where it is at any moment
 * follows from the time alone: what is drawn, what it hits and the check whether one can get past it ({@link Crossing})
 * all ask the same few methods. Places are in blocks from the centre of the room, heights above its doors.
 *
 * @param at     which stone of {@link Course#way()} it belongs to; for {@link Kind#PENDULUM} and {@link Kind#DRAFT} the one before the gap
 * @param place  the front of a ram's pillar at the height of the stone, the pivot of a pendulum, the middle of a runway's
 *               surface, the foot of a draft
 * @param facing where a ram pushes, a boulder rolls, and the tiles of a bridge are counted to
 * @param yaw    of the way a pendulum swings across, in degrees; it swings to both sides of that
 * @param length how far a ram comes out, a pendulum hangs down, a boulder rolls, a draft reaches up
 * @param width  how wide a ram is, how far a pendulum swings to either side
 * @param cycle  ticks until everything starts again, and by how many it is {@code ahead} of the others
 */
public record CourseWork(Kind kind, int at, Vec3 place, Direction facing, double yaw, double length, double width, int cycle, int ahead) {
	public enum Kind {
		/** Clock tower: a stone that is there and gone in turns with its neighbours, */
		BLINK,
		/** a pillar that pushes whoever stands on the stone beside it, */
		RAM,
		/** a blade that swings through a gap. */
		PENDULUM,
		/** Gallery of the trial: a stone that falls apart soon after it was stepped on and comes back later, */
		CRUMBLE,
		/** spears that shoot out of a pillar over the stone beside it, */
		SPEARS,
		/** a boulder that rolls down one side of a long stone. */
		BOULDER,
		/** Gallery of mirages: a narrow bridge that appears and fades tile by tile, */
		BRIDGE,
		/** a pad that throws one up to a stone out of reach, */
		PAD,
		/** and air that rises in a gap too wide to jump. */
		DRAFT
	}

	/** Every cycle divides this. */
	public static final int ALL_CYCLES = 240;
	/** Of its cycle a stone that comes and goes is there for this part; during the last ticks of that it warns. */
	private static final double THERE = 0.7;
	private static final int FADES = 14;
	/** After how many ticks a stone that was stepped on is gone, and for how long. */
	public static final int CRUMBLES = 30;
	public static final int CRUMBLED = 60;
	/** Ticks between one tile of a bridge and the next. */
	private static final int TILE = 4;

	private static final double HEAD_HEIGHT = 1.8;
	public static final int PILLAR_HEIGHT = 4;
	/** Ticks a ram trembles before it comes out; how long that takes, how long it stays and how long it goes back. */
	private static final int TREMBLES = 14;
	private static final int[] RAM = {4, 6, 14};
	private static final int[] SPEAR = {2, 5, 10};

	public static final double BLADE = 0.8;
	private static final double BLADE_THICK = 0.15;

	public static final double BOULDER_SIZE = 1.0;
	private static final double BOULDER_HITS = 0.85;
	private static final double ROLLS = 0.3;
	private static final int DROPS = 12;
	private static final double CEILING = 11.0;

	/** A draft pulls as wide as this to every side of its middle, and lifts by so much a tick up to that speed. */
	public static final double DRAFT_SIDE = 1.5;
	public static final double DRAFT_LIFTS = 0.13;
	public static final double DRAFT_FASTEST = 0.36;
	/** The speed a pad gives. */
	public static final double PAD_SPEED = 0.92;

	/** What is there of a tile. */
	public static final int SOLID = 0;
	public static final int FADING = 1;
	public static final int GONE = 2;

	private int in(long time) {
		return (int) Math.floorMod(time + ahead, (long) cycle);
	}

	/** What there is of the {@code tile}th tile of a stone that comes and goes by itself. */
	public int phase(int tile, long time) {
		int now = in(time - (kind == Kind.BRIDGE ? (long) tile * TILE : 0L));
		int gone = (int) (cycle * THERE);
		return now >= gone ? GONE : now >= gone - FADES ? FADING : SOLID;
	}

	/** How many tiles from its first end a tile of a bridge lies. */
	public int tile(Course.Stone stone, int x, int z) {
		return switch (facing) {
			case EAST -> x - stone.x();
			case WEST -> stone.x() + stone.wx() - 1 - x;
			case SOUTH -> z - stone.z();
			default -> stone.z() + stone.wz() - 1 - z;
		};
	}

	// ---------------------------------------------------------------- pillars

	private int[] timing() {
		return kind == Kind.SPEARS ? SPEAR : RAM;
	}

	/** At which tick of its cycle a ram starts to come out. */
	private int strikes() {
		int[] t = timing();
		return cycle - t[0] - t[1] - t[2] - 2;
	}

	/** How far out it is, from 0 to 1; a little below while it trembles. */
	public double out(double time) {
		int[] t = timing();
		double now = Mod.floor(time + ahead, cycle) - strikes();
		if (now < -TREMBLES) {
			return 0.0;
		}
		if (now < 0.0) {
			return 0.03 + 0.03 * Math.sin(now * 2.4);
		}
		return now < t[0] ? now / t[0] : now < t[0] + t[1] ? 1.0 : Math.max(0.0, 1.0 - (now - t[0] - t[1]) / t[2]);
	}

	/** Whether it is on its way out, or there: going back it hurts nobody. */
	public boolean strikes(long time) {
		int now = in(time) - strikes();
		return now >= 0 && now < timing()[0] + timing()[1];
	}

	public boolean trembles(long time) {
		int now = in(time) - strikes();
		return now >= -TREMBLES && now < 0;
	}

	/** The first tick on which it comes out. */
	public boolean starts(long time) {
		return in(time) == (kind == Kind.BOULDER ? DROPS : strikes());
	}

	public boolean hasPillar() {
		return kind == Kind.RAM || kind == Kind.SPEARS;
	}

	/** The pillar it comes out of, too high to jump on. */
	public AABB pillar() {
		Vec3 side = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i()).scale(width / 2.0);
		Vec3 back = place.subtract(Vec3.atLowerCornerOf(facing.getUnitVec3i()));
		return new AABB(place.subtract(side), back.add(side).add(0.0, PILLAR_HEIGHT, 0.0)).expandTowards(0.0, -3.0, 0.0);
	}

	/** Everything between the pillar and the head at that moment. */
	private AABB shaft(double time) {
		double far = out(time) * length;
		Vec3 side = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i()).scale(width / 2.0);
		Vec3 end = place.add(Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(far));
		return new AABB(place.subtract(side), end.add(side).add(0.0, HEAD_HEIGHT, 0.0));
	}

	// ---------------------------------------------------------------- pendulum

	/** How far it hangs to one side, in radians. */
	public double angle(double time) {
		return Math.asin(width / length) * Math.sin((time + ahead) * Math.PI * 2.0 / cycle);
	}

	/** To which side it swings: across the way. */
	public Vec3 across() {
		return Vec3.directionFromRotation(0.0f, (float) yaw + 90.0f);
	}

	/** The middle of its blade. */
	public Vec3 blade(double time) {
		double angle = angle(time);
		return place.add(across().scale(Math.sin(angle) * length)).add(0.0, -Math.cos(angle) * length, 0.0);
	}

	// ---------------------------------------------------------------- boulder

	/** To which side of the middle of the runway this one rolls, seen along its way: one after the other. */
	private static double lane(long round) {
		return (round & 1) == 0 ? 0.5 : -0.5;
	}

	/** The middle of the boulder, or null while there is none. */
	public Vec3 boulder(double time) {
		double now = Mod.floor(time + ahead, cycle);
		Vec3 way = Vec3.atLowerCornerOf(facing.getUnitVec3i());
		Vec3 from = place.subtract(way.scale(length / 2.0 - BOULDER_SIZE))
				.add(Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i()).scale(lane((long) Math.floor((time + ahead) / cycle)))).add(0.0, BOULDER_SIZE, 0.0);
		if (now < DROPS) {
			double part = now / DROPS;
			return from.add(0.0, (CEILING - from.y) * (1.0 - part * part), 0.0);
		}
		double rolled = (now - DROPS) * ROLLS;
		if (rolled <= length) {
			return from.add(way.scale(rolled));
		}
		double falls = now - DROPS - length / ROLLS;
		return falls > 16.0 ? null : from.add(way.scale(length + Math.min(falls * 0.12, 1.2))).add(0.0, -0.05 * falls * falls, 0.0);
	}

	/** How far it has turned while rolling, in radians. */
	public double rolled(double time) {
		return Math.max(0.0, Mod.floor(time + ahead, cycle) - DROPS) * ROLLS / BOULDER_SIZE;
	}

	// ---------------------------------------------------------------- what it hits

	/** Where it throws somebody whose hitbox is there, or null if it does not touch them. */
	public Vec3 hits(AABB body, long time) {
		switch (kind) {
			case RAM, SPEARS -> {
				if (strikes(time) && shaft(time).intersects(body)) {
					return Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(kind == Kind.RAM ? 0.95 : 0.35).add(0.0, kind == Kind.RAM ? 0.28 : 0.15, 0.0);
				}
			}
			case PENDULUM -> {
				Vec3 blade = blade(time);
				Vec3 way = Vec3.directionFromRotation(0.0f, (float) yaw);
				Vec3 to = body.getCenter().subtract(blade);
				double half = body.getXsize() / 2.0;
				double beside = Math.max(0.0, Math.abs(to.dot(across())) - half);
				double above = Math.max(0.0, Math.abs(to.y) - body.getYsize() / 2.0);
				if (Math.abs(to.dot(way)) < BLADE_THICK + half && Math.hypot(beside, above) < BLADE) {
					double speed = Math.signum(angle(time + 1) - angle(time - 1));
					return across().scale((speed == 0.0 ? 1.0 : speed) * 0.7).add(0.0, 0.25, 0.0);
				}
			}
			case BOULDER -> {
				Vec3 middle = boulder(time);
				if (middle != null && body.distanceToSqr(middle) < BOULDER_HITS * BOULDER_HITS) {
					return Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(0.8).add(0.0, 0.25, 0.0);
				}
			}
			default -> {
			}
		}
		return null;
	}

	/** Half hearts it takes. */
	public float damage() {
		return switch (kind) {
			case RAM -> 2.0f;
			case SPEARS -> 4.0f;
			case PENDULUM, BOULDER -> 5.0f;
			default -> 0.0f;
		};
	}

	/** Whether it is drawn as something that moves, and not a kind of stone. */
	public boolean moves() {
		return switch (kind) {
			case RAM, SPEARS, PENDULUM, BOULDER, DRAFT -> true;
			default -> false;
		};
	}

	/** Whether its stone does not stay. */
	public boolean isPassing() {
		return kind == Kind.BLINK || kind == Kind.CRUMBLE || kind == Kind.BRIDGE;
	}

	/** Whether it depends on the time whether one gets past it. */
	public boolean isTimed() {
		return kind != Kind.CRUMBLE && kind != Kind.PAD && kind != Kind.DRAFT;
	}

	/** Whether that place is in the rising air. */
	public boolean lifts(Vec3 feet) {
		return kind == Kind.DRAFT && Math.abs(feet.x - place.x) < DRAFT_SIDE + 0.3 && Math.abs(feet.z - place.z) < DRAFT_SIDE + 0.3 && feet.y >= place.y && feet.y < place.y + length;
	}

	private static final class Mod {
		static double floor(double a, double b) {
			double rest = a % b;
			return rest < 0.0 ? rest + b : rest;
		}
	}
}
