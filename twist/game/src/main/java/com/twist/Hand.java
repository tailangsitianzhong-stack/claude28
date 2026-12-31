package com.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A hand on a mouse. What moves evenly it follows, a little too slowly; what is suddenly elsewhere it is thrown at in one go, lands a little beside
 * it, and puts that right.
 */
final class Hand {
	private record Stroke(double from, double lasts, double yaw, double pitch) {
		double done(double t) {
			double part = Math.pow(Math.clamp((t - from) / lasts, 0, 1), 0.82); // off quickly, and carefully at the end
			return part * part * part * (10 - 15 * part + 6 * part * part);
		}
	}

	private final Random random;
	private final List<Stroke> strokes = new ArrayList<>();
	private double yaw;
	private double pitch;
	private double looksAgain;
	private double before = Double.NaN;
	private double wanted;
	private double drifts;

	Hand(long seed, double yaw, double pitch) {
		random = new Random(seed);
		this.yaw = yaw;
		this.pitch = pitch;
	}

	/** Where they look then, if they want to look there. */
	double[] at(double t, double wantsYaw, double wantsPitch) {
		double lasted = t - before;
		if (lasted > 0 && lasted < 0.5) {
			double moved = net.minecraft.util.Mth.wrapDegrees(wantsYaw - wanted) / lasted;
			drifts += 0.35 * ((Math.abs(moved) < 260 ? moved : 0) - drifts);
			yaw += 0.8 * drifts * lasted;
		}
		before = t;
		wanted = wantsYaw;
		double endYaw = yaw;
		double endPitch = pitch;
		for (Stroke stroke : strokes) {
			endYaw += stroke.yaw;
			endPitch += stroke.pitch;
		}
		double offYaw = net.minecraft.util.Mth.wrapDegrees(wantsYaw - endYaw);
		double offPitch = wantsPitch - endPitch;
		double off = Math.hypot(offYaw, offPitch);
		if (t >= looksAgain && off > 5) {
			double part = Math.min(1, 190 / off);
			double hits = (off > 25 ? 1.02 : 0.97) + 0.05 * random.nextGaussian();
			double lasts = (0.09 + 0.036 * Math.log(1 + off * part / 3) / Math.log(2)) * (0.9 + 0.25 * random.nextDouble());
			strokes.add(new Stroke(t, lasts, offYaw * part * hits, offPitch * part * hits));
			looksAgain = t + lasts * 0.7 + 0.02 + 0.06 * random.nextDouble();
		}
		double nowYaw = yaw;
		double nowPitch = pitch;
		for (Stroke stroke : strokes) {
			nowYaw += stroke.yaw * stroke.done(t);
			nowPitch += stroke.pitch * stroke.done(t);
		}
		while (!strokes.isEmpty() && t > strokes.getFirst().from + strokes.getFirst().lasts) {
			yaw += strokes.getFirst().yaw;
			pitch += strokes.getFirst().pitch;
			strokes.removeFirst();
		}
		return new double[] {nowYaw, Math.clamp(nowPitch, -89, 89)};
	}
}
