package com.lastvillager.client;

import com.lastvillager.Terrain;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody on their way, worked out a twentieth of a second at a time by the rules the game itself has for it: how one falls and jumps,
 * how legs keep up with the way, how the body follows the head. Where to is the script's.
 */
final class Track {
	/** At one moment. Angles in degrees; swing is how far a blow has come, 0 to 1. */
	record Now(Vec3 at, float yaw, float headYaw, float pitch, float legs, float brisk, float swing, float age) {}

	private record Row(Vec3 at, float yaw, float headYaw, float pitch, float legs, float brisk) {}

	final float from;
	final float to;
	private final int east;
	private final List<double[]> way = new ArrayList<>();
	private final List<double[]> jumps = new ArrayList<>();
	private final List<Float> swings = new ArrayList<>();
	private final List<double[]> blocks = new ArrayList<>();
	private final double startY;
	private float startYaw = Float.NaN;
	private Function<Float, Vec3> look;
	private float swingTicks = 6;
	private Row[] rows;

	/** So far to the east of where the land is in {@link Terrain}, starting on the ground next to that height. */
	Track(float from, float to, int east, double x, double nearY, double z) {
		this.from = from;
		this.to = to;
		this.east = east;
		startY = nearY;
		way.add(new double[] {from, x, z});
	}

	/** Is there at that time, softly from where they were before. */
	Track go(double when, double x, double z) {
		way.add(new double[] {when, x, z});
		return this;
	}

	/** Stays there from when they came until then. */
	Track stay(double until) {
		double[] last = way.get(way.size() - 1);
		return go(until, last[1], last[2]);
	}

	Track jump(double... when) {
		for (double t : when) {
			jumps.add(new double[] {t, 0.42});
		}
		return this;
	}

	/** Thrown up a little by a blow. */
	Track thrown(double when, double up) {
		jumps.add(new double[] {when, up});
		return this;
	}

	Track swing(double... when) {
		for (double t : when) {
			swings.add((float) t);
		}
		return this;
	}

	/** Where they look; otherwise it is where they go. */
	Track look(Function<Float, Vec3> look) {
		this.look = look;
		return this;
	}

	Track facing(float yaw) {
		startYaw = yaw;
		return this;
	}

	/** A block is there from that time on, and one can stand on it. */
	Track block(double when, int x, int y, int z) {
		blocks.add(new double[] {when, x, y, z});
		return this;
	}

	private double floor(double x, double z, double y, float t) {
		double floor = Terrain.floor(x, z, y);
		for (double[] block : blocks) {
			if (t >= block[0] && Mth.floor(x) == block[1] && Mth.floor(z) == block[3] && block[2] + 1 > floor && block[2] + 1 <= y + 0.6) {
				floor = block[2] + 1;
			}
		}
		return floor;
	}

	private void work() {
		Keys keys = new Keys(way.toArray(double[][]::new));
		int many = Math.max(2, Math.round((to - from) * 20) + 2);
		rows = new Row[many];
		double x = way.get(0)[1];
		double z = way.get(0)[2];
		double y = floor(x, z, startY, from);
		double up = 0;
		boolean ground = true;
		float yaw = startYaw;
		if (Float.isNaN(yaw)) {
			yaw = 0;
			for (double t = from; t < to; t += 0.05) {
				double dx = keys.get(t, 1) - x;
				double dz = keys.get(t, 2) - z;
				if (dx * dx + dz * dz > 0.01) {
					yaw = Shot.yaw(Vec3.ZERO, new Vec3(dx, 0, dz));
					break;
				}
			}
		}
		float headYaw = yaw;
		float pitch = 0;
		float legs = 0;
		float brisk = 0;
		int jumped = 0;
		jumps.sort((a, b) -> Double.compare(a[0], b[0]));
		for (int i = 0; i < many; i++) {
			float t = from + i / 20f;
			double nx = keys.get(t, 1);
			double nz = keys.get(t, 2);
			double dx = nx - x;
			double dz = nz - z;
			double far = Math.sqrt(dx * dx + dz * dz);
			// up a step, as everybody in the game does it
			if (ground && far > 0.02) {
				double ahead = floor(nx + dx / far * 0.45, nz + dz / far * 0.45, y + 0.5, t);
				if (ahead > y + 0.6 && ahead < y + 1.3) {
					up = 0.42;
					ground = false;
				}
			}
			while (jumped < jumps.size() && jumps.get(jumped)[0] <= t + 0.001) {
				up = jumps.get(jumped++)[1];
				ground = false;
			}
			double floor = floor(nx, nz, y + 0.1, t);
			if (!ground) {
				y += up;
				up = (up - 0.08) * 0.98;
				if (y <= floor && up <= 0) {
					y = floor;
					up = 0;
					ground = true;
				} else if (y < floor && floor - y < 1.01) {
					y = Math.max(y, floor); // against the edge of a step
				}
			} else if (y > floor + 0.6) {
				ground = false;
				y -= 0.08;
				up = -0.155;
			} else {
				y = floor;
			}
			x = nx;
			z = nz;
			brisk += (Math.min(far * 4, 1) - brisk) * 0.4f;
			legs += brisk;
			float goes = far > 0.02 ? Shot.yaw(Vec3.ZERO, new Vec3(dx, 0, dz)) : yaw;
			Vec3 to = look == null ? null : look.apply(t);
			float wants = to == null ? goes : Shot.yaw(new Vec3(x, y, z), to);
			float high = to == null ? 0 : Mth.clamp(Shot.pitch(new Vec3(x, y + 1.6, z), to), -89, 89);
			headYaw = Mth.wrapDegrees(headYaw + Mth.wrapDegrees(wants - headYaw) * 0.55f);
			pitch += (high - pitch) * 0.5f;
			float body = yaw;
			if (far > 0.05) {
				float off = Math.abs(Mth.wrapDegrees(headYaw - goes));
				body = off > 95 ? goes - 180 : goes;
			}
			if (blow(t) > 0) {
				body = headYaw;
			}
			yaw += Mth.wrapDegrees(body - yaw) * 0.3f;
			float apart = Mth.wrapDegrees(headYaw - yaw);
			if (Math.abs(apart) > 50) {
				yaw += apart - Math.signum(apart) * 50;
			}
			rows[i] = new Row(new Vec3(x, y, z), yaw, headYaw, pitch, legs, brisk);
		}
	}

	private float blow(float t) {
		for (float swing : swings) {
			float part = (t - swing) * 20 / swingTicks;
			if (part >= 0 && part < 1) {
				return Math.max(part, 0.001f);
			}
		}
		return 0;
	}

	/** Null before and after. */
	Now at(float t) {
		if (t < from || t >= to) {
			return null;
		}
		if (rows == null) {
			work();
		}
		float ticks = (t - from) * 20;
		int i = Math.min((int) ticks, rows.length - 2);
		float part = Math.min(ticks - i, 1);
		Row a = rows[i];
		Row b = rows[i + 1];
		return new Now(a.at.lerp(b.at, part).add(east, 0, 0), Mth.rotLerp(part, a.yaw, b.yaw), Mth.rotLerp(part, a.headYaw, b.headYaw), Mth.lerp(part, a.pitch, b.pitch), Mth.lerp(part, a.legs, b.legs),
				Mth.lerp(part, a.brisk, b.brisk), blow(t), ticks);
	}

	/** As the game has players do it. */
	static Pose player(Now now, boolean holds) {
		Vec3 at = now.at;
		Pose pose = Pose.at(at.x, at.y, at.z, now.yaw);
		float deg = Mth.RAD_TO_DEG;
		double swing = Mth.cos(now.legs * 0.6662f);
		double right = swing * now.brisk * deg;
		double left = -swing * now.brisk * deg;
		if (holds) {
			right = right * 0.5 + 18;
		}
		double bobZ = (Mth.cos(now.age * 0.09f) * 0.05 + 0.05) * deg;
		double bobX = Mth.sin(now.age * 0.067f) * 0.05 * deg;
		double legRight = -swing * 1.4 * now.brisk * deg;
		double headLeft = -Mth.wrapDegrees(now.headYaw - now.yaw);
		double turn = 0;
		double out = bobZ;
		double rightTurn = 0;
		if (now.swing > 0) {
			double body = Mth.sin(Mth.sqrt(now.swing) * Mth.TWO_PI) * 0.2;
			turn = -body * deg;
			float hit = 1 - (1 - now.swing) * (1 - now.swing) * (1 - now.swing) * (1 - now.swing);
			right += (Mth.sin(hit * Mth.PI) * 1.2 + Mth.sin(now.swing * Mth.PI) * -(now.pitch * Mth.DEG_TO_RAD - 0.7) * 0.75) * deg;
			rightTurn = body * 2 * deg;
			out += Mth.sin(now.swing * Mth.PI) * -0.4 * deg;
			left -= body * deg;
		}
		return pose.chest(0, turn, 0).head(-now.pitch, headLeft - turn, 0).right(right - bobX, out, rightTurn, 0).left(left + bobX, bobZ, 0, 0).legs(legRight, 0, 0, -legRight, 0, 0);
	}

	/** As the game has villagers do it. */
	static Pose villager(Now now) {
		Vec3 at = now.at;
		double leg = -Mth.cos(now.legs * 0.6662f) * 1.4 * now.brisk * 0.5 * Mth.RAD_TO_DEG;
		return Pose.at(at.x, at.y, at.z, now.yaw).head(-now.pitch, -Mth.wrapDegrees(now.headYaw - now.yaw), 0).legs(leg, 0, 0, -leg, 0, 0).folded();
	}
}
