package com.doubletake.client;

import com.doubletake.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Where one of the game's creatures goes, worked out a twentieth of a second at a time as the game does it: it walks, it is pushed, it falls. */
final class Way {
	record Now(Vec3 at, float body, float head, float pitch, float legs, float brisk) {}

	private record Row(Vec3 at, float body, float head, float pitch, float legs, float brisk) {}

	private record Goal(double when, double x, double z, double fast) {}

	private final float from;
	private final float to;
	private Vec3 at;
	private float yaw;
	private final List<Goal> goals = new ArrayList<>();
	private final List<double[]> pushes = new ArrayList<>();
	private final List<Object[]> looks = new ArrayList<>();
	private Row[] rows;

	Way(double from, double to, double x, double z, double near, double yaw) {
		this.from = (float) from;
		this.to = (float) to;
		at = new Vec3(x, Terrain.floor(x, z, near), z);
		this.yaw = (float) yaw;
	}

	/** From then on it goes there, so many blocks a second, and stays. */
	Way go(double when, double x, double z, double fast) {
		goals.add(new Goal(when, x, z, fast / 20));
		return this;
	}

	Way push(double when, double vx, double vy, double vz) {
		pushes.add(new double[] {when, vx, vy, vz});
		return this;
	}

	/** From then on it looks at that; how quickly the head turns, in degrees a tick. */
	Way look(double when, double quick, Function<Float, Vec3> what) {
		looks.add(new Object[] {when, quick, what});
		return this;
	}

	Way look(double when, double quick, double x, double y, double z) {
		Vec3 there = new Vec3(x, y, z);
		return look(when, quick, t -> there);
	}

	private boolean faces;

	/** Once it stands, all of it turns to what it looks at, not the head alone. */
	Way faces() {
		faces = true;
		return this;
	}

	@SuppressWarnings("unchecked")
	private void work() {
		int many = Math.round((to - from) * 20) + 2;
		rows = new Row[many];
		Vec3 now = at;
		double vx = 0;
		double vy = 0;
		double vz = 0;
		boolean ground = true;
		float body = yaw;
		float head = yaw;
		float pitch = 0;
		float legs = 0;
		float brisk = 0;
		for (int i = 0; i < many; i++) {
			double t = from + i / 20.0;
			for (double[] one : pushes) {
				if (t >= one[0] - 1e-6 && t < one[0] + 0.05 - 1e-6) {
					vx = one[1];
					vy = one[2];
					vz = one[3];
					ground = false;
				}
			}
			Goal goal = null;
			for (Goal one : goals) {
				goal = one.when <= t ? one : goal;
			}
			double walkX = 0;
			double walkZ = 0;
			if (goal != null && ground) {
				double rest = Math.hypot(goal.x - now.x, goal.z - now.z);
				if (rest > 0.05) {
					double step = Math.min(goal.fast, rest * 0.35);
					walkX = (goal.x - now.x) / rest * step;
					walkZ = (goal.z - now.z) / rest * step;
					vx += (walkX - vx) * 0.35;
					vz += (walkZ - vz) * 0.35;
				}
			}
			double x = now.x + vx;
			double z = now.z + vz;
			double y = now.y;
			double floor = Terrain.floor(x, z, y);
			if (ground && Math.abs(y - floor) < 1.05) {
				y += Mth.clamp(floor - y, -0.5, 0.42);
			} else {
				ground = false;
				y += vy;
				vy = (vy - 0.08) * 0.98;
				if (y <= floor && vy < 0) {
					y = floor;
					vy = 0;
					ground = true;
				}
			}
			double drag = ground ? 0.546 : 0.91;
			if (ground && walkX == 0 && walkZ == 0 || !ground) {
				vx *= drag;
				vz *= drag;
			}
			float far = (float) Math.hypot(x - now.x, z - now.z);
			brisk += (Math.min(far * 4, 1) - brisk) * 0.4f;
			legs += brisk;
			Object[] look = null;
			for (Object[] one : looks) {
				look = (double) one[0] <= t ? one : look;
			}
			float wants = Math.hypot(walkX, walkZ) > 0.01 ? Shot.yaw(Vec3.ZERO, new Vec3(walkX, 0, walkZ)) : body;
			if (Math.hypot(walkX, walkZ) > (faces ? 0.05 : 0.01)) {
				body += Mth.clamp(Mth.wrapDegrees(wants - body), -14, 14);
			}
			float headWants = body;
			float pitchWants = 0;
			float quick = 10;
			if (look != null) {
				Vec3 eye = new Vec3(x, y + 1.62, z);
				Vec3 what = ((Function<Float, Vec3>) look[2]).apply((float) t);
				headWants = Shot.yaw(eye, what);
				pitchWants = Mth.clamp(Shot.pitch(eye, what), -40, 40);
				quick = (float) (double) look[1];
			}
			head += Mth.clamp(Mth.wrapDegrees(headWants - head) * 0.5f, -quick, quick);
			pitch += Mth.clamp((pitchWants - pitch) * 0.5f, -quick, quick);
			// the head does not go farther around than it can, then the body follows
			float apart = Mth.wrapDegrees(head - body);
			if (faces && far < 0.05) {
				body += Mth.clamp(apart * 0.3f, -8, 8);
				apart = Mth.wrapDegrees(head - body);
			}
			if (Math.abs(apart) > 50) {
				body += apart - Math.signum(apart) * 50;
			}
			now = new Vec3(x, y, z);
			rows[i] = new Row(now, body, head, pitch, legs, brisk);
		}
	}

	Now at(float t) {
		if (rows == null) {
			work();
		}
		float ticks = (Mth.clamp(t, from, to) - from) * 20;
		int i = Math.min((int) ticks, rows.length - 2);
		float u = Math.min(ticks - i, 1);
		Row a = rows[i];
		Row b = rows[i + 1];
		return new Now(a.at.lerp(b.at, u), Mth.rotLerp(u, a.body, b.body), Mth.rotLerp(u, a.head, b.head), Mth.lerp(u, a.pitch, b.pitch), Mth.lerp(u, a.legs, b.legs), Mth.lerp(u, a.brisk, b.brisk));
	}
}
