package com.arrowchain.client;

import com.arrowchain.Arena;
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
	float yaw;
	float pitch;

	Actor(String name, Kind kind) {
		this.name = name;
		this.kind = kind;
	}

	/** Is there at that moment, having walked straight from where they were before. */
	Actor at(int t, double right, double up, double ahead) {
		path.put(t, new Vec3(right, up, ahead));
		return this;
	}

	Actor at(int t, double right, double ahead) {
		return at(t, right, 0, ahead);
	}

	/** Stays where they are until then. */
	Actor stays(int t) {
		path.put(t, place(t));
		return this;
	}

	/** Walks there from then on, so many blocks a tick; the moment of arrival. */
	int walks(int t, double right, double ahead, double speed) {
		stays(t);
		Vec3 to = new Vec3(right, 0, ahead);
		int there = t + Math.max(1, (int) Math.round(to.distanceTo(place(t)) / speed));
		path.put(there, to);
		return there;
	}

	Actor looks(int t, Look what) {
		looks.put(t, what);
		return this;
	}

	Actor looks(int t, Actor whom) {
		return looks(t, whom::face);
	}

	Actor looks(int t, double right, double up, double ahead) {
		Vec3 what = new Vec3(right, up, ahead);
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

	Vec3 place(float t) {
		var before = path.floorEntry((int) Math.floor(t));
		var after = path.higherEntry((int) Math.floor(t));
		if (before == null) {
			return after.getValue();
		}
		Vec3 at = after == null ? before.getValue() : before.getValue().lerp(after.getValue(), (t - before.getKey()) / (after.getKey() - before.getKey()));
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
			Vec3 goes = place(t + 1).subtract(place(t));
			if (goes.horizontalDistance() > 0.01) {
				wantsYaw = (float) Math.toDegrees(Math.atan2(goes.x, goes.z));
			}
		} else {
			Vec3 to = look.getValue().at(t).subtract(from);
			wantsYaw = (float) Math.toDegrees(Math.atan2(to.x, to.z));
			wantsPitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
		}
		yaw = atOnce ? wantsYaw : Mth.approachDegrees(yaw, wantsYaw, 32.0f);
		pitch = atOnce ? wantsPitch : Mth.approach(pitch, wantsPitch, 14.0f);
	}

	Vec3 world(Arena.Stage stage, float t) {
		Vec3 at = place(t);
		return stage.point(at.x, at.y, at.z);
	}
}
