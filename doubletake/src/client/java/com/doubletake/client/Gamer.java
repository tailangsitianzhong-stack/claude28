package com.doubletake.client;

import com.doubletake.Terrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody at the keys and the mouse. The script only says what they press and where they want to look; where that takes them is worked out
 * a twentieth of a second at a time by the rules the game has for its players: how they walk, slide, jump, swing and bob.
 */
final class Gamer {
	private static final double WIDE = 0.3;
	private static final double HIGH = 1.8;

	/**
	 * At one moment: where, where to they look and the body stands; how the legs go; how far a blow has come; how far they have come and how
	 * much it rocks; how far the hand lags behind the head; how high the eyes are; how much wider they see; how far the hand is up, 0 to 1.
	 */
	record Now(Vec3 at, float yaw, float pitch, float body, float legs, float brisk, float swing, float walked, float bob, float lagYaw, float lagPitch, float eye, float lens, float hand, int shown, int slot, boolean low) {
		Vec3 eyes() {
			return at.add(0, eye, 0);
		}
	}

	private record Row(Vec3 at, float body, float legs, float brisk, float swing, float walked, float bob, float lagYaw, float lagPitch, float eye, float lens, float hand, int shown, int slot, boolean low, double[] view) {}

	/** A move of the hand on the mouse. */
	private static final class Flick {
		private final double when;
		private final double lasts;
		private final Vec3 at;
		private final Gamer who;
		private double yaw;
		private double pitch;
		/** What the hand does for it: when, how long, how far aside and down, and how early it is at its fastest. */
		private final List<double[]> strokes = new ArrayList<>();
		private boolean plain;
		/** Where to exactly, whoever may be there. */
		private double[] angles;

		private Flick(double when, double lasts, Vec3 at, Gamer who) {
			this.when = when;
			this.lasts = lasts;
			this.at = at;
			this.who = who;
		}
	}

	private final float from;
	private final float to;
	private Vec3 start;
	private boolean sits;
	private final Random random;
	private final List<double[]> goes = new ArrayList<>();
	private final List<double[]> sneaks = new ArrayList<>();
	private final List<double[]> sprints = new ArrayList<>();
	private final List<Double> clicks = new ArrayList<>();
	private final List<Double> jumps = new ArrayList<>();
	private final List<double[]> slots = new ArrayList<>();
	private final List<Flick> flicks = new ArrayList<>();
	private Function<Float, Vec3> follows;
	private double yaw;
	private double pitch;
	/** Everything before that is known. */
	private int known;
	private Row[] rows;

	Gamer(double from, double to, double x, double y, double z, double yaw, double pitch, int seed) {
		this.from = (float) from;
		this.to = (float) to;
		start = new Vec3(x, Terrain.floor(x, z, y), z);
		this.yaw = yaw;
		this.pitch = pitch;
		random = new Random(seed);
	}

	/** On a chair; that high are the feet then, or would be, if they did not stick out in front. */
	Gamer sit(double y) {
		start = new Vec3(start.x, y, start.z);
		sits = true;
		return this;
	}

	private final List<double[]> pushes = new ArrayList<>();

	/** Somebody pushes them: when, and how fast they are then, in blocks a tick. */
	Gamer push(double when, double vx, double vy, double vz) {
		pushes.add(new double[] {when, vx, vy, vz});
		return this;
	}

	private double lift;

	/** They are so much higher than told, on something that is not there; what they look at is where it is. */
	Gamer lift(double lift) {
		this.lift = lift;
		return this;
	}

	/** Looks there from the beginning; how high is told from the ground on. */
	Gamer face(double x, double up, double z) {
		Vec3 eye = start.add(0, 1.62 + lift, 0);
		Vec3 at = new Vec3(x, Terrain.GROUND + up, z);
		yaw = Shot.yaw(eye, at);
		pitch = Shot.pitch(eye, at);
		return this;
	}

	/** Holds the keys from then to then: forward and to the left, 1, 0 or -1. */
	Gamer go(double from, double to, int forward, int left) {
		goes.add(new double[] {from, to, forward, left});
		return this;
	}

	Gamer sprint(double from, double to) {
		sprints.add(new double[] {from, to});
		return this;
	}

	Gamer sneak(double... fromTo) {
		for (int i = 0; i < fromTo.length; i += 2) {
			sneaks.add(new double[] {fromTo[i], fromTo[i + 1]});
		}
		return this;
	}

	Gamer jump(double... when) {
		for (double t : when) {
			jumps.add(t);
		}
		return this;
	}

	/** Hits the button about so many times a second, as evenly as a finger does it. */
	Gamer spam(double from, double to, double often) {
		for (double t = from; t < to; t += (0.8 + 0.4 * random.nextDouble()) / often) {
			clicks.add(t);
		}
		return this;
	}

	private record Run(double when, double x, double z, boolean hops) {}

	private final List<Run> runs = new ArrayList<>();
	private final List<double[]> orbits = new ArrayList<>();

	/** From that time on, or when they are done with the one before, they run there and stay; hopping all the way or not. */
	Gamer run(double when, double x, double z, boolean hops) {
		runs.add(new Run(when, x, z, hops));
		return this;
	}

	/** Follows something with the eyes. */
	Gamer track(double from, double to, Function<Float, Vec3> what) {
		for (double t = from; t < to; t += 0.1) {
			Vec3 at = what.apply((float) (t + 0.18));
			look(t, 0.22, at.x, at.y, at.z);
		}
		return this;
	}

	/** Takes what is in another slot; by sixteen more it is the same slot, but what was in it is gone. */
	Gamer slot(double when, int slot) {
		slots.add(new double[] {when, slot});
		return this;
	}

	/** Moves the mouse until they look there, and it takes that long. */
	Gamer look(double when, double lasts, double x, double y, double z) {
		flicks.add(new Flick(when, lasts, new Vec3(x, y, z), null));
		return this;
	}

	Gamer look(double when, double lasts, Vec3 at) {
		return look(when, lasts, at.x, at.y, at.z);
	}

	/** The same, but by the compass. */
	Gamer turn(double when, double lasts, double yaw, double pitch) {
		Flick one = new Flick(when, lasts, null, null);
		one.angles = new double[] {yaw, pitch};
		flicks.add(one);
		return this;
	}

	/** Goes round and round that place, sideways, that far from it. */
	Gamer round(double from, double to, double x, double z, double wide) {
		orbits.add(new double[] {from, to, x, z, wide});
		return this;
	}

	/** All the time looks at that, as steadily as a hand can do it: for whoever is seen through. */
	Gamer follow(Function<Float, Vec3> what) {
		follows = what;
		return this;
	}

	/** One pull of the mouse and no more, by so many degrees. */
	Gamer drag(double when, double lasts, double yaw, double pitch) {
		Flick one = new Flick(when, lasts, null, null);
		one.yaw = yaw;
		one.pitch = pitch;
		one.plain = true;
		flicks.add(one);
		return this;
	}

	/** The same, until they look there. */
	Gamer drag(double when, double lasts, Vec3 at) {
		Flick one = new Flick(when, lasts, at, null);
		one.plain = true;
		flicks.add(one);
		return this;
	}

	private final List<double[]> stills = new ArrayList<>();

	/** The hand does not move at all. */
	Gamer still(double from, double to) {
		stills.add(new double[] {from, to});
		return this;
	}

	/** At the other one. */
	Gamer look(double when, double lasts, Gamer who) {
		flicks.add(new Flick(when, lasts, null, who));
		return this;
	}

	/** Keeps an eye on the other one, a little late each time. */
	Gamer watch(double from, double to, Gamer who) {
		for (double t = from; t < to; t += 0.28 + 0.3 * random.nextDouble()) {
			look(t, 0.16 + 0.14 * random.nextDouble(), who);
		}
		return this;
	}

	/** At somebody who does not go away. */
	Gamer watch(double from, double to, double x, double y, double z) {
		for (double t = from; t < to; t += 0.3 + 0.35 * random.nextDouble()) {
			look(t, 0.16 + 0.14 * random.nextDouble(), x, y + random.nextGaussian() * 0.06, z + random.nextGaussian() * 0.06);
		}
		return this;
	}

	/** No hand on a mouse is quite still. */
	Gamer fidget(double from, double to) {
		for (double t = from; t < to; t += 0.25 + 0.4 * random.nextDouble()) {
			Flick one = new Flick(t, 0.14 + 0.16 * random.nextDouble(), null, null);
			one.yaw = random.nextGaussian() * 1.1;
			one.pitch = random.nextGaussian() * 0.45;
			flicks.add(one);
		}
		return this;
	}

	private static double soft(double u) {
		u = Mth.clamp(u, 0, 1);
		return u * u * u * (10 + u * (6 * u - 15));
	}

	/** How a hand gets from here to there: off quickly, and slower and slower at the end. */
	private static double pull(double[] stroke, double t) {
		double u = Mth.clamp((t - stroke[0]) / stroke[1], 0, 1);
		return soft(Math.pow(u, stroke[4]));
	}

	/** Anything between -1 and 1, and it goes on softly. */
	private static double loose(double t, int which) {
		int i = Mth.floor(t);
		double u = t - i;
		u = u * u * (3 - 2 * u);
		return Mth.lerp(u, chance(i, which), chance(i + 1, which));
	}

	private static double chance(int i, int which) {
		double x = Math.sin(i * 127.1 + which * 311.7) * 43758.5453;
		return 2 * (x - Math.floor(x)) - 1;
	}

	/** How little the hand rests: most while they walk, not at all when they do not dare to. */
	private double restless(double t) {
		double much = 1;
		for (double[] one : stills) {
			much = Math.min(much, 1 - soft((t - one[0]) / 0.08) * (1 - soft((t - one[1]) / 0.3)));
		}
		return much;
	}

	/** Yaw and pitch. */
	private double[] view(double t) {
		double y = yaw;
		double p = pitch;
		for (int i = 0; i < known; i++) {
			for (double[] one : flicks.get(i).strokes) {
				if (t > one[0]) {
					double far = pull(one, t);
					y += one[2] * far;
					p += one[3] * far;
				}
			}
		}
		double loose = restless(t);
		y += loose * (0.75 * loose(t * 1.7, 1) + 0.22 * loose(t * 5.3, 2));
		p += loose * (0.45 * loose(t * 1.4, 3) + 0.14 * loose(t * 6.1, 4));
		return new double[] {y, Mth.clamp(p, -90, 90)};
	}

	/** Nobody moves a mouse in one go: a big turn needs the mouse lifted and put down again, all of them end beside it, and then comes the rest. */
	private void strokes(Flick one) {
		double t = one.when;
		if (one.plain) {
			one.strokes.add(new double[] {t, one.lasts, one.yaw, one.pitch, 0.8 + 0.25 * random.nextDouble()});
			return;
		}
		double far = Math.hypot(one.yaw, one.pitch);
		if (far < 9) {
			one.strokes.add(new double[] {t, one.lasts, one.yaw, one.pitch, 0.7 + 0.2 * random.nextDouble()});
			return;
		}
		double lasts = one.lasts;
		double yaw = one.yaw;
		double pitch = one.pitch;
		if (far > 105) {
			double part = 0.56 + 0.12 * random.nextDouble();
			double dips = (2.5 + 3 * random.nextDouble()) * (random.nextInt(4) == 0 ? -1 : 1);
			double long_ = lasts * 0.5;
			one.strokes.add(new double[] {t, long_, yaw * part, pitch * part * 0.6 + dips, 0.74});
			t += long_ * (0.93 + 0.12 * random.nextDouble());
			lasts *= 0.42;
			yaw *= 1 - part;
			pitch -= pitch * part * 0.6 + dips;
		} else {
			lasts *= 0.75;
		}
		double hits = (random.nextInt(3) == 0 ? 1.03 : 0.9) + 0.05 * random.nextDouble();
		double up = 0.7 + 0.35 * random.nextDouble();
		one.strokes.add(new double[] {t, lasts, yaw * hits, pitch * up, 0.72 + 0.12 * random.nextDouble()});
		t += lasts * 0.86 + 0.02 + 0.05 * random.nextDouble();
		one.strokes.add(new double[] {t, 0.15 + 0.1 * random.nextDouble(), yaw * (1 - hits), pitch * (1 - up), 0.85});
	}

	/** Decides how far the hand has to go for the moves that begin before that time. */
	private void decide(double t, Vec3 at, Vec3 moves) {
		for (; known < flicks.size() && flicks.get(known).when <= t; known++) {
			Flick one = flicks.get(known);
			Vec3 goal = one.angles != null ? null : one.who == null ? one.at : one.who.at((float) (one.when + one.lasts * 0.5)).eyes().add(0, -0.2, 0);
			if (goal != null || one.angles != null) {
				// where all of the moves before will have ended
				double y = yaw;
				double p = pitch;
				for (int i = 0; i < known; i++) {
					y += flicks.get(i).yaw;
					p += flicks.get(i).pitch;
				}
				Vec3 eye = at.add(moves.scale(one.lasts * 20)).add(0, 1.62 + lift, 0);
				one.yaw = Mth.wrapDegrees((goal == null ? one.angles[0] : Shot.yaw(eye, goal)) - y) + random.nextGaussian() * 0.5;
				one.pitch = (goal == null ? one.angles[1] : Shot.pitch(eye, goal)) - p + random.nextGaussian() * 0.4;
			}
			strokes(one);
		}
	}

	private static boolean on(List<double[]> spans, double t) {
		for (double[] one : spans) {
			if (t >= one[0] && t < one[1]) {
				return true;
			}
		}
		return false;
	}

	private static boolean blocked(double x, double y, double z) {
		for (int i = -1; i <= 1; i += 2) {
			for (int k = -1; k <= 1; k += 2) {
				for (double up = 0.61; up < HIGH + 0.5; up += 0.5) {
					if (Terrain.solid(x + i * WIDE, y + Math.min(up, HIGH - 0.01), z + k * WIDE)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static double floor(double x, double z, double y) {
		double highest = -999;
		for (int i = -1; i <= 1; i += 2) {
			for (int k = -1; k <= 1; k += 2) {
				double floor = Terrain.floor(x + i * WIDE, z + k * WIDE, y);
				if (floor <= y + 0.61) {
					highest = Math.max(highest, floor);
				}
			}
		}
		return highest;
	}

	private void work() {
		flicks.sort(Comparator.comparingDouble(one -> one.when));
		clicks.sort(null);
		jumps.sort(null);
		int many = Math.round((to - from) * 20) + 2;
		Row[] rows = new Row[many];
		double x = start.x;
		double y = start.y;
		double z = start.z;
		double vx = 0;
		double vy = 0;
		double vz = 0;
		boolean ground = true;
		double[] view0 = {yaw, pitch};
		double turnYaw = 0;
		double turnPitch = 0;
		float body = (float) yaw;
		float legs = 0;
		float brisk = 0;
		float walked = 0;
		float bob = 0;
		float lagYaw = (float) yaw;
		float lagPitch = (float) pitch;
		float eye = 1.62f;
		float lens = 1;
		float hand = 1;
		int slot = 0;
		for (double[] one : slots) {
			slot = one[0] <= from ? (int) one[1] : slot;
		}
		int shown = slot;
		int since = 99;
		int swing = 0;
		boolean swings = false;
		int clicked = 0;
		int jumped = 0;
		int ran = 0;
		for (int i = 0; i < many; i++) {
			double t = from + i / 20.0;
			decide(t, new Vec3(x, y, z), new Vec3(vx, 0, vz));
			double[] view = follows == null ? view(t) : view0.clone();
			if (follows != null) {
				// the hand sees where it has to go, and goes there softly
				Vec3 head = new Vec3(x + vx * 2, y + eye(t), z + vz * 2);
				Vec3 goal = follows.apply((float) t + 0.1f);
				turnYaw += (Mth.wrapDegrees(Shot.yaw(head, goal) + 0.9 * Math.sin(t * 2.7) + 0.4 * Math.sin(t * 7.1) - view0[0]) * 0.42 - turnYaw) * 0.7;
				turnPitch += ((Shot.pitch(head, goal) + 0.6 * Math.sin(t * 3.3 + 1) - view0[1]) * 0.42 - turnPitch) * 0.7;
				view0[0] += turnYaw;
				view0[1] += turnPitch;
				view = view0.clone();
			}
			boolean low = on(sneaks, t);
			double forward = 0;
			double quick = 1;
			double left = 0;
			for (double[] one : goes) {
				if (t >= one[0] && t < one[1]) {
					forward += one[2];
					left += one[3];
				}
			}
			for (double[] one : orbits) {
				if (t >= one[0] && t < one[1]) {
					left += 1;
					quick = 1.22;
					forward += Math.hypot(one[2] - x, one[3] - z) > one[4] ? 1 : 0; // the other key now and then, or one gets farther and farther away
				}
			}
			Run run = ran < runs.size() && runs.get(ran).when <= t ? runs.get(ran) : null;
			double rest = run == null ? 0 : Math.hypot(run.x - x, run.z - z);
			boolean sprints = (forward > 0 && on(this.sprints, t) || rest > 1.2) && !low;
			double long_ = Math.max(1, Math.hypot(forward, left));
			double speed = (ground ? sprints ? 0.13 : 0.1 : sprints ? 0.026 : 0.02) * 0.98 * (low ? 0.3 : 1) * quick / long_;
			double sin = Math.sin(Math.toRadians(view[0]));
			double cos = Math.cos(Math.toRadians(view[0]));
			if (run != null && run.hops && rest > 6 && ground && brisk > 0.8f) {
				jumps.add(jumped, t);
			}
			for (; jumped < jumps.size() && jumps.get(jumped) <= t; jumped++) {
				if (ground) {
					vy = 0.42;
					ground = false;
					if (run != null) {
						vx += (run.x - x) / rest * 0.2;
						vz += (run.z - z) / rest * 0.2;
					} else if (sprints) {
						vx -= sin * 0.2;
						vz += cos * 0.2;
					}
				}
			}
			for (double[] one : pushes) {
				if (t >= one[0] - 1e-6 && t < one[0] + 0.05 - 1e-6) {
					vx = one[1];
					vy = one[2];
					vz = one[3];
					ground = false;
				}
			}
			vx += (left * cos - forward * sin) * speed;
			vz += (forward * cos + left * sin) * speed;
			if (run != null) {
				boolean more = ran + 1 < runs.size() && runs.get(ran + 1).when <= t;
				if (more && rest < 0.8) {
					ran++;
				} else if (rest < 0.6 && ground) {
					vx = (run.x - x) * 0.3;
					vz = (run.z - z) * 0.3;
				} else {
					vx += (run.x - x) / rest * speed;
					vz += (run.z - z) / rest * speed;
				}
			}
			double wasX = x;
			double wasZ = z;
			if (blocked(x + vx, y, z)) {
				vx = 0;
			}
			x += vx;
			if (blocked(x, y, z + vz)) {
				vz = 0;
			}
			z += vz;
			double floor = sits ? y : floor(x, z, y);
			boolean stood = ground;
			if (ground && y - floor < 0.61) {
				y = floor;
			} else {
				y += vy;
				vy = (vy - 0.08) * 0.98;
				ground = y <= floor && vy < 0;
				if (ground) {
					y = floor;
					vy = 0;
				}
			}
			double drag = stood ? 0.546 : 0.91;
			vx *= drag;
			vz *= drag;
			double dx = x - wasX;
			double dz = z - wasZ;
			float far = (float) Math.hypot(dx, dz);

			// the blows
			int before = swing;
			for (; clicked < clicks.size() && clicks.get(clicked) <= t; clicked++) {
				if (!swings || swing >= 3 || swing < 0) {
					swing = -1;
					swings = true;
				}
			}
			if (swings) {
				swing++;
				if (swing >= 6) {
					swing = 0;
					swings = false;
				}
			} else {
				swing = 0;
			}

			// the body goes after the way and the head
			float goal = body;
			if (far > 0.05) {
				float way = Shot.yaw(Vec3.ZERO, new Vec3(dx, 0, dz));
				float off = Mth.abs(Mth.wrapDegrees((float) view[0] - way));
				goal = off > 95 && off < 265 ? way - 180 : way;
			}
			if (swings && !sits) {
				goal = (float) view[0];
			}
			body += Mth.wrapDegrees(goal - body) * 0.3f;
			float apart = Mth.wrapDegrees((float) view[0] - body);
			if (Math.abs(apart) > 50) {
				body += apart - Math.signum(apart) * 50;
			}
			brisk += (Math.min(far * 4, 1) - brisk) * 0.4f;
			legs += brisk;
			walked += far * 0.6f;
			bob += ((ground ? Math.min(0.1f, far * 0.546f) : 0) - bob) * 0.4f;
			lagYaw += ((float) view[0] - lagYaw) * 0.5f;
			lagPitch += ((float) view[1] - lagPitch) * 0.5f;
			eye += ((low ? 1.27f : 1.62f) - eye) * 0.5f;
			lens += ((sprints ? 1.15f : 1) - lens) * 0.5f;

			// what is in the hand goes down and the other comes up
			int wants = slot;
			for (double[] one : slots) {
				wants = one[0] <= t ? (int) one[1] : wants;
			}
			since = wants == slot ? since + 1 : 0;
			slot = wants;
			float full = shown != slot ? 0 : (float) Math.pow(Mth.clamp((since + 1) / 16.7f, 0, 1), 3);
			hand += Mth.clamp(full - hand, -0.4f, 0.4f);
			if (hand < 0.1f) {
				shown = slot;
			}
			rows[i] = new Row(new Vec3(x, y, z), body, legs, brisk, swing / 6f + (swing < before ? 1 : 0), walked, bob, lagYaw, lagPitch, eye, lens, hand, shown, slot, low, view);
		}
		this.rows = rows;
	}

	private float eye(double t) {
		return on(sneaks, t) ? 1.27f : 1.62f;
	}

	/** Between two ticks as a mouse does it, not in corners. */
	private static double soft(Row[] rows, int i, double u, int k) {
		double a = rows[Math.max(i - 1, 0)].view[k];
		double b = rows[i].view[k];
		double c = rows[i + 1].view[k];
		double d = rows[Math.min(i + 2, rows.length - 1)].view[k];
		return b + 0.5 * u * (c - a + u * (2 * a - 5 * b + 4 * c - d + u * (3 * (b - c) + d - a)));
	}

	/** Before the first and after the last moment they stay as they are. */
	Now at(float t) {
		if (rows == null) {
			work();
		}
		t = Mth.clamp(t, from, to);
		float ticks = (t - from) * 20;
		int i = Math.min((int) ticks, rows.length - 2);
		float part = Math.min(ticks - i, 1);
		Row a = rows[i];
		Row b = rows[i + 1];
		double[] view = follows == null ? view(t) : new double[] {soft(rows, i, part, 0), soft(rows, i, part, 1)};
		float swing = Mth.lerp(part, a.swing % 1, b.swing) % 1;
		return new Now(a.at.lerp(b.at, part), (float) view[0], (float) view[1], Mth.lerp(part, a.body, b.body), Mth.lerp(part, a.legs, b.legs), Mth.lerp(part, a.brisk, b.brisk), swing,
				Mth.lerp(part, a.walked, b.walked), Mth.lerp(part, a.bob, b.bob), Mth.lerp(part, a.lagYaw, b.lagYaw), Mth.lerp(part, a.lagPitch, b.lagPitch), Mth.lerp(part, a.eye, b.eye),
				Mth.lerp(part, a.lens, b.lens), Mth.lerp(part, a.hand, b.hand), a.shown, a.slot, a.low);
	}
}
