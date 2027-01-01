package com.oilfilm;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;

/**
 * Somebody at mouse and keyboard. The mouse lies still or is thrown: quickly off, a little too far or too short, and put right a moment later; it never
 * sways. The feet have a way of their own: he holds the key for walking and lets go of nothing when he looks about, but adds the one for the left or the
 * right until he is on his way again.
 */
final class Human {
	private record Stroke(double from, double lasts, double late, double yaw, double pitch) {
		static double part(double p) {
			p = Math.pow(Math.clamp(p, 0, 1), 0.72); // off quickly, and carefully at the end
			return p * p * p * (10 - 15 * p + 6 * p * p);
		}

		double yaw(double t) {
			return yaw * part((t - from) / lasts);
		}

		double pitch(double t) { // the wrist is not as quick up and down
			return pitch * part((t - from - late) / lasts);
		}

		boolean over(double t) {
			return t > from + late + lasts;
		}
	}

	private final Random random;
	private final List<Stroke> strokes = new ArrayList<>();
	private double yaw, pitch;
	private double again, patience = 6, nudge = 0.4;
	private double wantsYaw, wantsPitch;
	private double[][] way = {};
	private double along;
	private int side, held;
	/** Which keys are down: forward, and -1 left or 1 right. */
	boolean forward;
	int strafe;
	/** He wants to see something small. */
	boolean closely;

	Human(long seed, double yaw, double pitch) {
		random = new Random(seed);
		this.yaw = wantsYaw = yaw;
		this.pitch = wantsPitch = pitch;
	}

	/** What he wants to see now. */
	void look(double toYaw, double toPitch) {
		wantsYaw = toYaw;
		wantsPitch = toPitch;
	}

	/** Where the mouse has brought him by now. */
	double[] at(double t) {
		double endYaw = yaw, endPitch = pitch;
		for (Stroke s : strokes) {
			endYaw += s.yaw;
			endPitch += s.pitch;
		}
		double offYaw = Mth.wrapDegrees(wantsYaw - endYaw), offPitch = wantsPitch - endPitch, off = Math.hypot(offYaw, offPitch);
		if (t >= again && off > (closely ? Math.min(patience, 1.2) : patience)) {
			double part = Math.min(1, 150 / off); // as far as the mouse goes on its mat
			double hits = off > 60 ? 1.04 + 0.05 * random.nextGaussian() : off > 18 ? 0.98 + 0.06 * random.nextGaussian() : 0.9 + 0.1 * random.nextGaussian();
			double lasts = (0.13 + 0.05 * Math.log(1 + off * part / 4) / Math.log(2)) * (0.9 + 0.3 * random.nextDouble());
			strokes.add(new Stroke(t, lasts, 0.035 * random.nextDouble(), offYaw * part * hits, offPitch * part * (hits + 0.06 * random.nextGaussian())));
			again = t + lasts * (0.75 + 0.2 * random.nextDouble()) + 0.05 + 0.09 * random.nextDouble();
			patience = off > 18 ? 1.6 + 1.5 * random.nextDouble() : 5 + 6 * random.nextDouble(); // after a throw he puts it right; then it is good enough
		} else if (forward && t >= nudge && strokes.isEmpty()) { // who walks does not keep his hand still
			strokes.add(new Stroke(t, 0.16 + 0.16 * random.nextDouble(), 0, 1.5 * random.nextGaussian(), 0.7 * random.nextGaussian()));
			nudge = t + 0.35 + 0.6 * random.nextDouble();
		} else if (!forward && t >= nudge + 1 && strokes.isEmpty()) { // and who stands moves it now and then
			strokes.add(new Stroke(t, 0.14 + 0.1 * random.nextDouble(), 0, 0.5 * random.nextGaussian(), 0.35 * random.nextGaussian()));
			nudge = t + 0.3 + 1.2 * random.nextDouble();
		}
		double nowYaw = yaw, nowPitch = pitch;
		for (Stroke s : strokes) {
			nowYaw += s.yaw(t);
			nowPitch += s.pitch(t);
		}
		while (!strokes.isEmpty() && strokes.getFirst().over(t)) {
			yaw += strokes.getFirst().yaw;
			pitch += strokes.getFirst().pitch;
			strokes.removeFirst();
		}
		return new double[] {nowYaw, Math.clamp(nowPitch, -89, 89)};
	}

	/** Goes there: points of the way in the world, x and z; rounded off by himself. */
	void go(double[]... points) {
		way = points;
		along = 0;
	}

	private static double length(double[][] way) {
		double sum = 0;
		for (int i = 1; i < way.length; i++) {
			sum += Math.hypot(way[i][0] - way[i - 1][0], way[i][1] - way[i - 1][1]);
		}
		return sum;
	}

	private double[] point(double s) {
		for (int i = 1; i < way.length; i++) {
			double l = Math.hypot(way[i][0] - way[i - 1][0], way[i][1] - way[i - 1][1]);
			if (s <= l || i == way.length - 1) {
				double p = Math.clamp(s / Math.max(l, 1e-6), 0, 1);
				return new double[] {way[i - 1][0] + (way[i][0] - way[i - 1][0]) * p, way[i - 1][1] + (way[i][1] - way[i - 1][1]) * p};
			}
			s -= l;
		}
		return way[way.length - 1];
	}

	/** Meters he still has to go. */
	double left() {
		return way.length < 2 ? 0 : length(way) - along;
	}

	/** Which keys he holds in this tick; speed: how far he came in the last one. */
	void keys(double x, double z, double facing, double speed) {
		if (way.length < 2) {
			forward = false;
			strafe = 0;
			return;
		}
		double best = 99;
		for (double s = along; s < along + 0.8; s += 0.05) {
			double[] p = point(s);
			double d = Math.hypot(p[0] - x, p[1] - z);
			if (d < best - 1e-9) {
				best = d;
				along = s;
			}
		}
		double[] end = way[way.length - 1];
		double rest = Math.hypot(end[0] - x, end[1] - z);
		if (left() < 0.8 && rest < speed * 1.25 + 0.03) { // it slides the rest
			way = new double[][] {};
			forward = false;
			strafe = 0;
			return;
		}
		double[] to = point(along + 1.1);
		double rel = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(to[0] - x), to[1] - z)) - facing);
		int wants = Math.abs(rel) < (side == 0 ? 24 : 9) || Math.abs(rel) > 160 ? 0 : rel > 0 ? 1 : -1;
		if (held-- <= 0 && wants != side) {
			side = wants;
			held = 3 + random.nextInt(3);
		}
		forward = Math.abs(rel) < 75;
		strafe = side;
	}
}
