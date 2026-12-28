package com.arrowchain.client;

import com.arrowchain.Arena;
import com.arrowchain.Terrain;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * An arrow on its way from one moment to another. Whoever it hits then has it in them. One that goes through the portal flies on a straight
 * line, and from the portal on all of it is so much higher up.
 */
final class Flight {
	final Actor by;
	final Actor hits;
	final int from;
	final int to;
	/** The camera follows it: no sparks, which would be all there is to see. */
	boolean plain;
	/** Whether what comes out of the one portal has gone into the other. */
	private final boolean through;
	/** For one that hits nobody: where it ends, and what it goes past on its way. */
	private Vec3 end;
	Vec3 past;
	int passes;
	private Vec3 begins;
	private Vec3 ends;
	Props.Shaft body;

	Flight(Actor by, int from, int to, Actor hits, Vec3 end, boolean through) {
		this.by = by;
		this.from = from;
		this.to = to;
		this.hits = hits;
		this.end = end;
		this.through = through;
	}

	/** For one whose end is only known when it is shot. */
	void aim(Vec3 at) {
		end = at;
	}

	private void ready() {
		if (begins != null) {
			return;
		}
		ends = hits != null ? hits.chest(to) : end;
		if (through) {
			ends = ends.add(0, -Terrain.ABOVE, 0);
		}
		Vec3 out = by.place(from).add(0, 1.45, 0);
		Vec3 way = (past != null ? past : ends).subtract(out).multiply(1, 0, 1).normalize();
		begins = out.add(way.scale(0.7));
		if (hits != null) {
			ends = ends.subtract(ends.subtract(past != null ? past : begins).normalize().scale(hits.kind == Actor.Kind.WITHER ? 0.55 : 0.3)); // sticks out
		}
	}

	/** On the straight line, before the portal is reckoned with. */
	Vec3 line(float t) {
		ready();
		float at = Mth.clamp(t, from, to);
		if (past != null) {
			return at < passes ? begins.lerp(past, (at - from) / (passes - from)) : past.lerp(ends, (at - passes) / (to - passes));
		}
		return begins.lerp(ends, (at - from) / (to - from));
	}

	Vec3 way(float t) {
		ready();
		Vec3 a = past == null || t < passes ? begins : past;
		Vec3 b = past != null && t < passes ? past : ends;
		return b.subtract(a).normalize();
	}

	/** What a point of the line is on the stage. */
	Vec3 real(Vec3 line) {
		return through && line.z > Terrain.GATE ? line.add(0, Terrain.ABOVE, 0) : line;
	}

	/** Whether it can fly like that without going through rock. */
	boolean free() {
		for (float t = from; t <= to; t += 0.1f) {
			Vec3 at = real(line(t));
			if (Terrain.rock(at)) {
				return false;
			}
		}
		return true;
	}

	/** Behind the arrow as it flies: first over the shoulder of who has shot it. */
	Shot chase(Arena.Stage stage, float t, float fov) {
		Vec3 at = line(t);
		Vec3 way = way(t);
		Vec3 side = new Vec3(way.z, 0, -way.x);
		float part = Mth.clamp((t - from) / (to - from), 0, 1);
		float near = part * part * (3 - 2 * part);
		Vec3 eye = real(at.subtract(way.scale(Mth.lerp(near, 2.5f, 1.25f))).add(side.scale(Mth.lerp(near, 1.05f, 0.3f))).add(0, Mth.lerp(near, 0.75f, 0.28f), 0));
		Vec3 to = eye.add(at.add(way.scale(5)).subtract(at.subtract(way.scale(1.8)).add(side.scale(0.35)).add(0, 0.3, 0)));
		return Shot.of(world(stage, eye), world(stage, to), fov);
	}

	static Vec3 world(Arena.Stage stage, Vec3 at) {
		return stage.point(at.x, at.y, at.z);
	}
}
