package com.chaos.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;

/**
 * A hand on a mouse. It does not follow anything smoothly: it sees that something is elsewhere, throws the mouse there in one go, lands a little
 * beside it, and puts that right; and in between it lies still.
 */
final class Hand {
	private record Stroke(double from, double lasts, double yaw, double pitch, double bow) {
		double done(double t) {
			double part = Math.clamp((t - from) / lasts, 0, 1);
			part = Math.pow(part, 0.82); // off quickly, and carefully at the end
			return part * part * part * (10 - 15 * part + 6 * part * part);
		}
	}

	private final Random random;
	private final List<Stroke> strokes = new ArrayList<>();
	private double yaw;
	private double pitch;
	private double looksAgain;
	private double fidgets = 0.7;

	Hand(long seed, double yaw, double pitch) {
		random = new Random(seed);
		this.yaw = yaw;
		this.pitch = pitch;
	}

	Film.View at(double t, Film.View wants) {
		double endYaw = yaw;
		double endPitch = pitch;
		for (Stroke stroke : strokes) {
			endYaw += stroke.yaw;
			endPitch += stroke.pitch;
		}
		double offYaw = wants.yaw() - endYaw;
		double offPitch = wants.pitch() - endPitch;
		double off = Math.hypot(offYaw * Math.cos(Math.toRadians(endPitch)), offPitch);
		if (t >= looksAgain && off > 1.6) {
			double part = Math.min(1, 125 / off); // that is as far as the arm goes; then the mouse is lifted
			double hits = off > 25 ? 1.03 + 0.05 * random.nextGaussian() : 0.96 + 0.09 * random.nextGaussian();
			double beside = off * 0.035 * random.nextGaussian();
			double lasts = (0.10 + 0.042 * Math.log(1 + off * part / 3) / Math.log(2)) * (0.9 + 0.25 * random.nextDouble());
			strokes.add(new Stroke(t, lasts, offYaw * part * hits + beside * Math.signum(offPitch), offPitch * part * hits + beside, off * part * 0.05 * random.nextGaussian()));
			looksAgain = t + lasts * (part < 1 ? 1.02 : 0.8) + 0.03 + 0.10 * random.nextDouble();
			fidgets = t + 0.5 + random.nextDouble();
		} else if (t >= fidgets) { // nobody holds a mouse quite still for long
			strokes.add(new Stroke(t, 0.12 + 0.2 * random.nextDouble(), 0.9 * random.nextGaussian(), 0.6 * random.nextGaussian(), 0));
			fidgets = t + 0.35 + 0.9 * random.nextDouble();
		}
		double nowYaw = yaw;
		double nowPitch = pitch;
		for (int i = strokes.size() - 1; i >= 0; i--) {
			Stroke stroke = strokes.get(i);
			double done = stroke.done(t);
			nowYaw += stroke.yaw * done;
			nowPitch += stroke.pitch * done + stroke.bow * Math.sin(done * Math.PI);
		}
		while (!strokes.isEmpty() && t > strokes.getFirst().from + strokes.getFirst().lasts) {
			yaw += strokes.getFirst().yaw;
			pitch += strokes.getFirst().pitch;
			strokes.removeFirst();
		}
		// in the steps of a mouse
		return new Film.View(Math.round(nowYaw / 0.09) * 0.09, Mth.clamp(Math.round(nowPitch / 0.09) * 0.09, -89, 89));
	}
}
