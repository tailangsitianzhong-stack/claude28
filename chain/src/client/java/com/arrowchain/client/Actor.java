package com.arrowchain.client;

import com.arrowchain.Arena;
import com.arrowchain.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** One of those who play in the scene: where they are at each moment, and what they look at. All places are the stage's: right, up, ahead. */
final class Actor {
	enum Kind {
		SKELETON, WITHER_SKELETON, WITHER, PLAYER
	}

	/** Where to look at some moment; null: the way they walk. */
	interface Look {
		Vec3 at(float t);
	}

	record Span(int from, int to) {
		boolean has(float t) {
			return t >= from && t < to;
		}
	}

	final String name;
	final Kind kind;
	LivingEntity body;
	private final TreeMap<Integer, Vec3> path = new TreeMap<>();
	private final TreeMap<Integer, Look> looks = new TreeMap<>();
	private final TreeMap<Integer, Integer> draws = new TreeMap<>();
	private final List<Span> away = new ArrayList<>();
	private final List<Span> fights = new ArrayList<>();
	private final List<Span> ducks = new ArrayList<>();
	/** When they hop, and how high. */
	private final TreeMap<Integer, Float> hops = new TreeMap<>();
	/** From when to when their eyes are round, and their arms up. */
	final List<Span> wide = new ArrayList<>();
	final List<Span> panics = new ArrayList<>();
	/** Over how many ticks before and after a corner is rounded. */
	private static final int ROUND = 4;
	/** How quickly they turn; not all of them the same. */
	private final float quick;
	float yaw;
	float pitch;

	Actor(String name, Kind kind) {
		this.name = name;
		this.kind = kind;
		quick = kind == Kind.WITHER ? 9.0f : 24.0f + Math.floorMod(name.hashCode(), 5) * 3.0f;
	}

	/** Is there at that moment, having walked straight from where they were before; how high is the ground's business. */
	Actor at(int t, double right, double ahead) {
		return put(t, new Vec3(right, 0, ahead));
	}

	/** The same in the nether, counted from its portal. */
	Actor there(int t, double right, double ahead) {
		return put(t, hell(right, ahead));
	}

	Actor put(int t, Vec3 where) {
		path.put(t, where);
		return this;
	}

	static Vec3 hell(double right, double ahead) {
		return new Vec3(right, Terrain.ABOVE, Terrain.GATE + ahead);
	}

	/** Goes on until then with what they were about to do, and no longer. */
	Actor stays(int t) {
		put(t, raw(t));
		path.tailMap(t, false).clear();
		return this;
	}

	/** Walks there from then on, so many blocks a tick; the moment of arrival. */
	int walks(int t, Vec3 to, double speed) {
		stays(t);
		int there = t + Math.max(1, (int) Math.round(to.subtract(raw(t)).horizontalDistance() / speed));
		path.put(there, to);
		return there;
	}

	/** Strolls from place to place from then until then, now and then stopping to look about; which way is chance, but always the same. */
	Actor strolls(int from, int to, long chance, double wide) {
		java.util.Random random = new java.util.Random(chance);
		Vec3 home = raw(from);
		int t = from;
		while (t < to) {
			int pause = t + 8 + random.nextInt(18);
			double turn = random.nextDouble() * Math.PI * 2;
			Vec3 sees = raw(t).add(Math.sin(turn) * 6, random.nextDouble() * 3, Math.cos(turn) * 6);
			looks(t + 2, x -> sees);
			for (int tries = 0; tries < 12; tries++) {
				double way = random.nextDouble() * Math.PI * 2;
				Vec3 goes = home.add(Math.sin(way) * wide * random.nextDouble(), 0, Math.cos(way) * wide * random.nextDouble());
				if (walkable(raw(t), goes)) {
					forward(pause);
					t = walks(pause, goes, 0.10 + random.nextDouble() * 0.05);
					break;
				}
				t = pause;
			}
		}
		path.tailMap(to, true).clear();
		return this;
	}

	/** Whether the ground between is no steeper than a step at a time. */
	static boolean walkable(Vec3 from, Vec3 to) {
		int steps = Math.max(1, (int) (from.subtract(to).horizontalDistance() * 3));
		double before = Terrain.floor(from.x, from.z, from.y);
		for (int i = 1; i <= steps; i++) {
			Vec3 at = from.lerp(to, i / (double) steps);
			double now = Terrain.ground(at.x, at.z, before);
			for (double[] side : new double[][] {{0, 0}, {0.45, 0}, {-0.45, 0}, {0, 0.45}, {0, -0.45}}) { // nor a wall so close that they stick in it
				if (!(Math.abs(Terrain.ground(at.x + side[0], at.z + side[1], before) - before) <= 1)) {
					return false;
				}
			}
			before = now;
		}
		return true;
	}

	Actor looks(int t, Look what) {
		looks.put(t, what);
		return this;
	}

	Actor looks(int t, Actor whom) {
		return looks(t, whom::face);
	}

	Actor looks(int t, Vec3 what) {
		return looks(t, x -> what);
	}

	/** The way they go. */
	Actor forward(int t) {
		return looks(t, (Look) null);
	}

	/** Has the bow drawn from then until then. */
	Actor draws(int from, int to) {
		draws.put(from, to);
		return this;
	}

	Actor away(int from, int to) {
		away.add(new Span(from, to));
		return this;
	}

	Actor ducks(int from, int to) {
		ducks.add(new Span(from, to));
		return this;
	}

	/** With the sword raised. */
	Actor fights(int from, int to) {
		fights.add(new Span(from, to));
		return this;
	}

	boolean fights(float t) {
		return fights.stream().anyMatch(span -> span.has(t));
	}

	Actor hops(int t) {
		return hops(t, 1.1f);
	}

	Actor hops(int t, float high) {
		hops.put(t, high);
		return this;
	}

	boolean drawn(float t) {
		var last = draws.floorEntry((int) t);
		return last != null && t < last.getValue();
	}

	boolean starts(int t) {
		return draws.containsKey(t);
	}

	boolean away(float t) {
		return away.stream().anyMatch(span -> span.has(t));
	}

	boolean ducked(float t) {
		return ducks.stream().anyMatch(span -> span.has(t));
	}

	/** On the straight lines between the places, without the ground. */
	private Vec3 raw(float t) {
		var before = path.floorEntry((int) Math.floor(t));
		var after = path.higherEntry((int) Math.floor(t));
		if (before == null) {
			return after.getValue();
		}
		if (after == null || leaps(before.getValue(), after.getValue())) {
			return before.getValue();
		}
		return before.getValue().lerp(after.getValue(), (t - before.getKey()) / (after.getKey() - before.getKey()));
	}

	/** From the one piece to the other. */
	private static boolean leaps(Vec3 a, Vec3 b) {
		return Terrain.at(a.y) != Terrain.at(b.y);
	}

	/** The way they really go: round the corners, slower at both ends, and up and down with the ground. */
	Vec3 place(float t) {
		Vec3 middle = raw(t);
		Vec3 sum = Vec3.ZERO;
		int many = 0;
		for (int off = -ROUND; off <= ROUND; off++) {
			Vec3 near = raw(t + off);
			if (!leaps(near, middle)) {
				sum = sum.add(near);
				many++;
			}
		}
		Vec3 at = sum.scale(1.0 / many);
		if (kind == Kind.WITHER) {
			return at.add(0.5 * Mth.sin(t * 0.045f), 0.3 * Mth.sin(t * 0.09f), 0);
		}
		// steps are taken like a slope
		Vec3 goes = raw(t + 1).subtract(raw(t - 1));
		double up = 0;
		if (leaps(raw(t + 1), raw(t - 1)) || goes.horizontalDistance() < 0.02) {
			up = Terrain.floor(at.x, at.z, at.y);
		} else {
			goes = goes.multiply(1, 0, 1).normalize();
			for (int i = -2; i <= 2; i++) {
				up += Terrain.floor(at.x + goes.x * i * 0.25, at.z + goes.z * i * 0.25, at.y) / 5;
			}
		}
		at = new Vec3(at.x, up, at.z);
		for (var hop : hops.entrySet()) {
			float part = (t - hop.getKey()) / (4.0f + 4.5f * hop.getValue());
			if (part > 0 && part < 1) {
				at = at.add(0, 4.0 * hop.getValue() * part * (1 - part), 0);
			}
		}
		return at;
	}

	/** Jumps out too far and settles, and goes back in quickly. */
	float eyes(float t) {
		for (Span span : wide) {
			if (t >= span.from && t < span.to + 5) {
				float since = t - span.from;
				float out = 1.0f + 0.75f * (float) Math.exp(-since * 0.45f) * Mth.cos(since * 1.1f) - 1.75f * (float) Math.exp(-since * 2.2f);
				return Math.max(0.0f, out) * Mth.clamp((span.to + 5 - t) / 5.0f, 0.0f, 1.0f);
			}
		}
		return 0.0f;
	}

	float panic(float t) {
		float most = 0.0f;
		for (Span span : panics) {
			most = Math.max(most, Mth.clamp((t - span.from) / 4.0f, 0.0f, 1.0f) * Mth.clamp((span.to - t) / 6.0f, 0.0f, 1.0f));
		}
		return most;
	}

	/** Where an arrow hits them. */
	Vec3 chest(float t) {
		return place(t).add(0, kind == Kind.WITHER ? 3.0 * Script.BIG : 1.25, 0);
	}

	Vec3 face(float t) {
		return place(t).add(0, kind == Kind.WITHER ? 3.0 * Script.BIG : 1.6, 0);
	}

	/** Turns to where they look, quickly but not at once. */
	void turn(int t, boolean atOnce) {
		var look = looks.floorEntry(t);
		Vec3 from = face(t);
		float wantsYaw = yaw;
		float wantsPitch = 0;
		if (look == null || look.getValue() == null) {
			Vec3 goes = place(t + 2).subtract(place(t));
			if (goes.horizontalDistance() > 0.01) {
				wantsYaw = (float) Math.toDegrees(Math.atan2(goes.x, goes.z));
			}
		} else {
			Vec3 to = look.getValue().at(t).subtract(from);
			wantsYaw = (float) Math.toDegrees(Math.atan2(to.x, to.z));
			wantsPitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		}
		yaw = atOnce ? wantsYaw : Mth.approachDegrees(yaw, wantsYaw, quick);
		pitch = atOnce ? wantsPitch : Mth.approach(pitch, wantsPitch, 14.0f);
	}

	Vec3 world(Arena.Stage stage, float t) {
		Vec3 at = place(t);
		return stage.point(at.x, at.y, at.z);
	}
}
