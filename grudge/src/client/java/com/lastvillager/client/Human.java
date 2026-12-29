package com.lastvillager.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/** Somebody on a {@link Track} who has knees and elbows, weight and a will of their own: what they do goes through all of the body. */
final class Human {
	/**
	 * What the upper body does, row by row: when, how much of it counts; the chest forward, to the left, over to the right; the right arm
	 * forward, out, turned and the elbow; the left one likewise; the wrist; how far down in the knees; how far the whole of it bows.
	 */
	enum Act {
		/** From the right to the left, at 0 it hits. */
		SLASH(new double[][] {{-0.3, 0, 0, 0, 0, 20, 8, 0, 30, 10, 8, 0, 25, 15, 0, 0}, {-0.13, 1, -3, -46, 6, 88, 74, -30, 72, 38, 14, 0, 62, 20, 0.22, 2}, {-0.03, 1, 10, -8, 0, 88, 40, 0, 24, 20, 26, 0, 50, 70, 0.3, 7},
				{0.05, 1, 16, 34, -5, 74, -24, 20, 12, -22, 34, 0, 48, 84, 0.32, 9}, {0.17, 1, 15, 48, -6, 52, -42, 24, 26, -34, 32, 0, 52, 78, 0.24, 7}, {0.5, 0, 4, 10, 0, 24, 4, 0, 34, 0, 10, 0, 30, 20, 0, 0}}),
		/** Back again from the left. */
		BACK(new double[][] {{-0.24, 0, 4, 10, 0, 50, -20, 10, 40, 0, 20, 0, 40, 40, 0, 0}, {-0.11, 1, 8, 46, -4, 78, -46, 30, 78, -26, 24, 0, 40, 30, 0.2, 5}, {-0.02, 1, 10, 8, 0, 86, 0, 0, 26, 0, 20, 0, 40, 72, 0.26, 6},
				{0.06, 1, 8, -30, 4, 82, 58, -10, 10, 28, 12, 0, 44, 84, 0.24, 4}, {0.17, 1, 5, -42, 5, 66, 82, -16, 18, 36, 10, 0, 50, 74, 0.16, 2}, {0.52, 0, 2, 0, 0, 20, 8, 0, 34, 10, 8, 0, 28, 20, 0, 0}}),
		/** From above. */
		CHOP(new double[][] {{-0.36, 0, 0, 0, 0, 20, 8, 0, 30, 10, 8, 0, 25, 15, 0, 0}, {-0.14, 1, -16, -18, 0, 168, 16, 0, 74, 62, 18, 0, 50, 0, 0.06, -5}, {-0.03, 1, 12, 4, 0, 112, 4, 0, 26, 22, 24, 0, 46, 60, 0.3, 6},
				{0.05, 1, 32, 14, 0, 58, -8, 6, 10, -18, 28, 0, 42, 82, 0.42, 14}, {0.2, 1, 34, 16, 0, 44, -10, 6, 14, -22, 26, 0, 40, 76, 0.4, 14}, {0.55, 0, 6, 0, 0, 22, 6, 0, 34, 6, 10, 0, 28, 20, 0, 0}}),
		/** At somebody far below. */
		DOWN(new double[][] {{-0.28, 0, 30, 0, 0, 40, 10, 0, 40, 20, 14, 0, 40, 30, 0.35, 8}, {-0.12, 1, 14, -30, 6, 128, 38, -10, 84, 44, 22, 0, 52, 20, 0.3, 6}, {-0.02, 1, 42, 4, 0, 84, 10, 0, 20, 10, 40, 0, 40, 78, 0.55, 14},
				{0.07, 1, 52, 20, -4, 50, -14, 10, 8, -14, 48, 0, 36, 96, 0.62, 16}, {0.2, 1, 46, 14, -2, 46, -6, 6, 30, 0, 40, 0, 40, 80, 0.55, 14}, {0.46, 0, 34, 0, 0, 34, 8, 0, 44, 16, 18, 0, 40, 40, 0.4, 10}}),
		/** Flint and steel, both hands before the body. */
		STRIKE(new double[][] {{-0.3, 0, 20, 0, 0, 40, 4, 0, 60, 40, 4, 0, 60, 0, 0.7, 6}, {-0.14, 1, 30, -10, 0, 64, 12, -20, 96, 62, -4, 20, 58, 0, 0.8, 8}, {0, 1, 36, 6, 0, 66, -12, 16, 34, 64, -8, 20, 52, 30, 0.84, 9},
				{0.09, 1, 35, 4, 0, 60, -10, 14, 42, 62, -6, 20, 54, 24, 0.82, 9}, {0.36, 0, 26, 0, 0, 44, 2, 0, 60, 44, 2, 0, 60, 0, 0.7, 7}}),
		/** Puts a block under the feet. */
		PLACE(new double[][] {{-0.2, 0, 10, 0, 0, 30, 8, 0, 50, 10, 20, 0, 30, 0, 0, 0}, {-0.07, 1, 16, -14, 0, 66, 16, 0, 92, 34, 44, 0, 40, 0, 0, 5}, {0.02, 1, 32, 10, 0, 38, 0, 0, 14, -20, 52, 0, 30, 0, 0, 9}, {0.1, 1, 30, 8, 0, 34, 2, 0, 24, -16, 46, 0, 32, 0, 0, 8},
				{0.27, 0, 14, 0, 0, 30, 8, 0, 40, 6, 24, 0, 30, 0, 0, 2}}),
		/** With the pickaxe, over the shoulder into the wall. */
		MINE(new double[][] {{-0.34, 0, 4, 0, 0, 40, 8, 0, 50, 40, 4, 0, 60, 0, 0.1, 0}, {-0.14, 1, -10, -34, 8, 150, 26, 0, 92, 96, -20, 30, 74, 0, 0.12, -4}, {-0.02, 1, 14, 6, 0, 98, 2, 0, 22, 80, -14, 24, 40, 20, 0.3, 6}, {0.05, 1, 18, 14, 0, 84, -4, 0, 20, 70, -14, 24, 44, 24, 0.32, 8},
				{0.13, 1, 14, 8, 0, 88, 0, 0, 34, 74, -12, 24, 50, 16, 0.26, 5}, {0.32, 0, 6, 0, 0, 50, 8, 0, 60, 50, 0, 0, 60, 0, 0.12, 2}}),
		/** The fist against the chest. */
		THUMP(new double[][] {{-0.3, 0, 0, 0, 0, 20, 10, 0, 40, 4, 6, 0, 14, 0, 0, 0}, {-0.12, 1, -4, -20, 0, 62, 52, 20, 98, 0, 8, 0, 14, 0, 0, -2}, {0, 1, 3, 6, 0, 54, -6, 46, 112, -4, 9, 0, 16, 0, 0.05, 1}, {0.3, 1, 2, 4, 0, 52, -4, 46, 112, -4, 9, 0, 16, 0, 0.03, 0}, {0.6, 0, 0, 0, 0, 20, 8, 0, 40, 0, 8, 0, 14, 0, 0, 0}}),
		/** Bends down and takes something from the ground. */
		PICK(new double[][] {{-0.5, 0, 0, 0, 0, 10, 8, 0, 20, 10, 8, 0, 20, 0, 0, 0}, {-0.12, 1, 46, 0, 0, 60, 6, 0, 10, 62, 6, 0, 10, 0, 0.85, 14}, {0.1, 1, 48, 0, 0, 58, 2, 0, 16, 60, 2, 0, 16, 0, 0.88, 14}, {0.6, 0, 6, 0, 0, 40, 6, 0, 80, 44, 6, 0, 80, 0, 0, 0}});

		private final Keys keys;
		private final double from;
		private final double to;

		Act(double[][] rows) {
			keys = new Keys(rows);
			from = rows[0][0];
			to = rows[rows.length - 1][0];
		}
	}

	private record Does(double at, Act act, double slow) {}

	private final Track track;
	private final double seed;
	private final List<Does> acts = new ArrayList<>();
	private final List<double[]> low = new ArrayList<>();
	private boolean armed = true;

	/** Everybody has another seed, or they all look around at the same time. */
	Human(Track track, double seed) {
		this.track = track;
		this.seed = seed;
	}

	Track track() {
		return track;
	}

	/** At that time it hits. */
	Human act(Act act, double at) {
		return act(act, at, 1);
	}

	Human act(Act act, double at, double slow) {
		acts.add(new Does(at, act, slow));
		track.swing(at - 0.12, at + 0.12);
		return this;
	}

	/** Down in the knees by that much from then to then. */
	Human low(double from, double to, double much) {
		low.add(new double[] {from, to, much});
		return this;
	}

	/** With nothing heavy in the hand. */
	Human free() {
		armed = false;
		return this;
	}

	/** Nobody holds still: the eyes jump on to something else every now and then. */
	private double glance(double t, int which) {
		double steps = t * 1.7 + seed * 3.1 + 0.35 * Math.sin(t * 1.3 + seed);
		double i = Math.floor(steps);
		double part = Math.min(1, (steps - i) * 5);
		part = part * part * (3 - 2 * part);
		return Mth.lerp(part, noise(i - 1, which), noise(i, which));
	}

	private double noise(double i, int which) {
		double value = Math.sin(i * 12.9898 + which * 78.233 + seed * 37.7) * 43758.5453;
		return (value - Math.floor(value)) * 2 - 1;
	}

	private static double mix(double much, double from, double to) {
		return from + (to - from) * much;
	}

	Pose pose(float t) {
		Track.Now now = track.at(t);
		if (now == null) {
			return null;
		}
		double run = Math.min(1, now.brisk());
		double sprint = Shot.smooth(0.55f, 1, (float) run);
		// a walk has shorter steps than a run
		double step = now.far() / mix(sprint, 1.5, 2.7) * Mth.TWO_PI + seed;
		double breath = Math.sin(t * 2.6 + seed);
		double shifts = Math.sin(t * 0.9 + seed * 2);
		double still = 1 - Shot.smooth(0, 0.35f, (float) run);

		double[] legs = new double[6];
		double[] arms = new double[8];
		for (int side = 0; side < 2; side++) {
			double s = step + side * Math.PI;
			double swing = Math.sin(s);
			double lifts = Math.max(0, Math.cos(s));
			double w = Math.min(1, run * 1.25);
			legs[side * 3] = w * (mix(sprint, 6, 24) + mix(sprint, 27, 46) * swing) + still * (side == 0 ? 3 : -5 + 2 * shifts);
			legs[side * 3 + 1] = 2 + 3 * still;
			legs[side * 3 + 2] = w * (mix(sprint, 8, 14) + mix(sprint, 38, 84) * lifts * (0.7 - 0.3 * swing) + 14 * Math.max(0, swing)) + still * (side == 0 ? 5 : 3);
			boolean sword = side == 0 && armed;
			double loose = sword ? 0.55 : 1;
			arms[side * 4] = w * loose * (mix(sprint, 0, 8) - mix(sprint, 22, 48) * swing) + (sword ? 16 : 4) + still * 2 * breath;
			arms[side * 4 + 1] = 7 + 4 * sprint + still * (1.5 * breath);
			arms[side * 4 + 3] = mix(w, sword ? 30 : 14, mix(sprint, sword ? 34 : 26, sword ? 52 : 80)) - w * 10 * swing;
		}
		double chestF = 2 + 1.3 * breath * still + 5 * sprint;
		double chestL = w(run) * mix(sprint, 5, 11) * Math.sin(step);
		double chestR = still * 1.2 * shifts;
		double leanF = 9 * sprint + Mth.clamp(now.gains() * 260, -14, 14);
		double leanR = Mth.clamp(now.turn() * 0.9 * run, -13, 13) + still * 1.2 * shifts;
		double wrist = 12;
		double crouch = 0;

		// in the air: off with one knee, down with both legs before the body
		double air = now.air() <= 0 ? 0 : Shot.smooth(0, 3, now.air());
		if (air > 0) {
			double falls = Shot.smooth(0.12f, -0.3f, now.up());
			double[] up = {58, 3, 74, -6, 3, 34};
			double[] down = {26, 6, 30, 12, 6, 22};
			for (int i = 0; i < 6; i++) {
				legs[i] = mix(air, legs[i], mix(falls, up[i], down[i]));
			}
			double[] armsUp = {54, 18, 0, 60, 40, 24, 0, 70};
			double[] armsDown = {40, 40, 0, 40, 30, 52, 0, 34};
			for (int i = 0; i < 8; i++) {
				arms[i] = mix(air, arms[i], mix(falls, armsUp[i], armsDown[i]));
			}
			chestF = mix(air, chestF, mix(falls, 14, 4));
			leanF = mix(air, leanF, 6);
		} else if (now.land() < 12) {
			crouch += 0.62 * now.fell() * Math.exp(-now.land() / 3.2) * Math.min(1, (now.land() + 0.5) / 1.5);
		}
		for (double[] one : low) {
			crouch += one[2] * Shot.smooth((float) one[0], (float) one[0] + 0.09f, t) * (1 - Shot.smooth((float) one[1], (float) one[1] + 0.1f, t));
		}

		double[] chest = {chestF, chestL, chestR};
		for (Does does : acts) {
			double when = (t - does.at) / does.slow;
			if (when < does.act.from || when > does.act.to) {
				continue;
			}
			Keys keys = does.act.keys;
			double much = keys.get(when, 1);
			for (int i = 0; i < 3; i++) {
				chest[i] = mix(much, chest[i], keys.get(when, 2 + i));
			}
			for (int i = 0; i < 8; i++) {
				arms[i] = mix(much, arms[i], keys.get(when, 5 + i));
			}
			wrist = mix(much, wrist, keys.get(when, 13));
			crouch += much * keys.get(when, 14) * (1 - air);
			leanF += much * keys.get(when, 15);
			// a blow is a step as well
			legs[3] += much * still * 16;
			legs[0] -= much * still * 14;
			legs[2] += much * still * 8;
		}
		crouch = Math.min(crouch, 1);
		if (crouch > 0) {
			legs[0] += 62 * crouch;
			legs[3] += 74 * crouch;
			legs[2] += 104 * crouch;
			legs[5] += 102 * crouch;
			chest[0] += 16 * crouch;
			leanF += 6 * crouch;
		}

		double headUp = -now.pitch() + 3.5 * glance(t, 1) + chest[0] + leanF;
		double headLeft = -Mth.wrapDegrees(now.headYaw() - now.yaw()) + 7 * glance(t, 0) - chest[1];
		Pose pose = Pose.at(now.at().x, now.at().y, now.at().z, now.yaw()).lean(leanF, leanR, 0).chest(chest[0], chest[1], chest[2])
				.head(Mth.clamp(headUp, -60, 62), Mth.clamp(headLeft, -78, 78), 3 * glance(t * 0.7, 2) - leanR)
				.right(arms[0], arms[1], arms[2], arms[3]).left(arms[4], arms[5], arms[6], arms[7])
				.legs(legs[0], legs[1], Math.max(0, legs[2]), legs[3], legs[4], Math.max(0, legs[5])).wrist(wrist);
		return now.air() > 0 ? pose : pose.onFloor(now.at().y);
	}

	private static double w(double run) {
		return Math.min(1, run * 1.25);
	}
}
