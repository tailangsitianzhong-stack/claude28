package com.threehours.client;

import com.threehours.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Somebody of the scene: where they are, what they look at and how they are turned at any moment. */
final class Actor {
	/** Degrees forward and to the side, around a point so high above the feet. */
	record Tilt(float forward, float side, float high) {}

	private record Span(float from, float to) {
		private boolean has(float t) {
			return t >= from && t < to;
		}
	}

	private record Flies(float from, float to, Function<Float, Vec3> way) {}

	final String name;
	final LivingEntity body;
	Identifier skin;
	/** Without the head, as the camera is in it. */
	Function<Float, Boolean> headless = t -> false;
	Function<Float, Tilt> tilt;
	/** How far both arms are up. */
	Function<Float, Float> arms;
	/** Something on four legs that sits like somebody on two. */
	boolean upright;
	/** How far a step reaches, for its sound. */
	double steps = 1.4;
	/** How far the head goes up and down. */
	float nods = 60;
	/** All of one piece: turns as a whole, and hops where others walk. */
	boolean whole;
	private final TreeMap<Integer, Vec3> path = new TreeMap<>();
	private final List<Flies> flies = new ArrayList<>();
	private final List<Span> away = new ArrayList<>();
	private final TreeMap<Integer, Float> hops = new TreeMap<>();
	private final TreeMap<Integer, Function<Float, Vec3>> looks = new TreeMap<>();
	private float yaw;
	private float bodyYaw;
	private float pitch;

	Actor(String name, LivingEntity body, double x, double z) {
		this.name = name;
		this.body = body;
		path.put(0, new Vec3(x, 67, z));
	}

	Actor skin(Identifier skin) {
		this.skin = skin;
		return this;
	}

	/** Goes from one place to the next at that speed, from then on; the moment of arrival. x, z... */
	int walks(int from, double speed, double... places) {
		Vec3 at = raw(from);
		path.tailMap(from, true).clear();
		path.put(from, at);
		double t = from;
		for (int i = 0; i < places.length; i += 2) {
			Vec3 to = new Vec3(places[i], 67, places[i + 1]);
			t += Math.max(1, to.subtract(at).horizontalDistance() / speed);
			path.put((int) Math.round(t), to);
			at = to;
		}
		return (int) Math.round(t);
	}

	/** Anywhere, not on the ground. */
	Actor flies(float from, float to, Function<Float, Vec3> way) {
		flies.add(new Flies(from, to, way));
		return this;
	}

	Actor away(float from, float to) {
		away.add(new Span(from, to));
		return this;
	}

	Actor hops(int t, float high) {
		hops.put(t, high);
		return this;
	}

	/** From then on at that; null for the way they go. */
	Actor looks(int t, Function<Float, Vec3> at) {
		looks.put(t, at);
		return this;
	}

	Actor looks(int t, Actor who) {
		return looks(t, x -> who.face(x));
	}

	Actor looks(int t, Vec3 at) {
		return looks(t, x -> at);
	}

	boolean away(float t) {
		return away.stream().anyMatch(span -> span.has(t));
	}

	private Vec3 raw(float t) {
		Map.Entry<Integer, Vec3> before = path.floorEntry(Mth.floor(t));
		Map.Entry<Integer, Vec3> after = path.higherEntry(Mth.floor(t));
		if (before == null) {
			return after.getValue();
		}
		return after == null ? before.getValue() : before.getValue().lerp(after.getValue(), (t - before.getKey()) / (after.getKey() - before.getKey()));
	}

	Vec3 place(float t) {
		for (Flies way : flies.reversed()) { // what is said last counts
			if (t >= way.from && t < way.to) {
				return way.way.apply(t);
			}
		}
		Vec3 at = Vec3.ZERO;
		for (int off = -4; off <= 4; off++) {
			at = at.add(raw(t + off).scale(1 / 9.0));
		}
		// steps are taken like a slope
		double up = 0;
		Vec3 goes = raw(t + 1).subtract(raw(t - 1));
		goes = goes.horizontalDistance() < 0.02 ? Vec3.ZERO : goes.normalize();
		for (int i = -2; i <= 2; i++) {
			up += Terrain.floor(at.x + goes.x * i * 0.3, at.z + goes.z * i * 0.3, 67) / 5;
		}
		for (var hop : hops.entrySet()) {
			float part = (t - hop.getKey()) / (4.0f + 4.5f * hop.getValue());
			if (part > 0 && part < 1) {
				up += 4.0 * hop.getValue() * part * (1 - part);
			}
		}
		if (whole && goes != Vec3.ZERO) {
			up += 0.2 * Math.abs(Mth.sin(t * 0.55f));
		}
		return new Vec3(at.x, up, at.z);
	}

	Vec3 face(float t) {
		return place(t).add(0, body.getBbHeight() * 0.88, 0);
	}

	/** Before its own tick, so that its legs go as far as it does. */
	void moves(int t) {
		body.setPos(place(t));
		body.setDeltaMovement(Vec3.ZERO);
	}

	/** After it. The head goes first, quickly and then slower, and the body after it or with the feet. */
	void turns(int t, boolean atOnce) {
		var look = looks.floorEntry(t);
		Vec3 goes = place(t + 2).subtract(place(t - 1));
		boolean going = goes.horizontalDistance() > 0.05;
		float way = going ? Shot.yaw(Vec3.ZERO, goes) : bodyYaw;
		float wants = way;
		float high = 0;
		if (look != null && look.getValue() != null) {
			Vec3 to = look.getValue().apply((float) t);
			wants = Shot.yaw(face(t), to);
			high = Mth.clamp(Shot.pitch(face(t), to), -nods, nods);
		}
		if (atOnce) {
			yaw = wants;
			bodyYaw = going ? way : wants;
			pitch = high;
		} else {
			yaw += Mth.clamp(Mth.wrapDegrees(wants - yaw) * 0.38f, -40, 40);
			pitch += (high - pitch) * 0.35f;
			float off = Mth.wrapDegrees((going ? way : yaw) - bodyYaw);
			if (going || Math.abs(off) > 40 || Math.abs(off) > 6 && body.tickCount % 60 < 12) {
				bodyYaw += Mth.clamp(off * 0.3f, -30, 30);
			}
			bodyYaw = whole ? yaw : yaw - Mth.clamp(Mth.wrapDegrees(yaw - bodyYaw), -75, 75);
		}
		float before = atOnce ? yaw : body.yHeadRotO;
		body.setYHeadRot(before + Mth.wrapDegrees(yaw - before));
		before = atOnce ? bodyYaw : body.yBodyRotO;
		body.setYBodyRot(before + Mth.wrapDegrees(bodyYaw - before));
		body.setYRot(body.yBodyRot);
		body.setXRot(pitch);
		if (atOnce) {
			body.setOldPosAndRot();
			body.yHeadRotO = body.yHeadRot;
			body.yBodyRotO = body.yBodyRot;
		}
	}
}
