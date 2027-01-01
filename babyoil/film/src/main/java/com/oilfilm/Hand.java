package com.oilfilm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.util.Mth;

/** A hand on the mouse. Everything it does somebody has done once: FILM_MOVES has the throws and the trembling of real players (see moves.py). */
final class Hand {
	/** along: parts of the whole way; beside: how far off the straight line. One for each tick. */
	private record Throw(double angle, double[] along, double[] beside) {
	}

	private final Random random;
	private final List<Throw> throwsOf = new ArrayList<>();
	private final List<double[]> quiet = new ArrayList<>(), runs = new ArrayList<>();
	private double fromYaw, fromPitch, since, offYaw, offPitch;
	private Throw now = new Throw(1, new double[] {1}, new double[] {0});
	/** Where he wants to look, yaw and pitch; asked anew all the time. */
	private Supplier<double[]> goal;
	private double[] trembles;
	private double trembleSince, trembleMuch;

	Hand(long seed, Supplier<double[]> goal) {
		random = new Random(seed);
		this.goal = goal;
		try {
			for (String line : Files.readAllLines(Path.of(Main.word("FILM_MOVES", "moves.txt")))) {
				double[] v = Arrays.stream(line.substring(2).split(" ")).mapToDouble(Double::parseDouble).toArray();
				switch (line.charAt(0)) {
					case 'T' -> {
						int n = (int) v[1];
						throwsOf.add(new Throw(v[0], Arrays.copyOfRange(v, 2, 2 + n), Arrays.copyOfRange(v, 2 + n, 2 + 2 * n)));
					}
					case 'Q' -> quiet.add(v);
					default -> runs.add(v);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		trembles = new double[2];
	}

	/** From now on he looks there. most: in so many ticks it has to be done. */
	void look(double t, int most, Supplier<double[]> where) {
		double[] at = at(t), tremble = tremble(t), to = where.get();
		fromYaw = at[0];
		fromPitch = at[1];
		offYaw -= tremble[0]; // he sees where he is, and throws from there
		offPitch -= tremble[1];
		since = t;
		goal = where;
		double angle = Math.hypot(Mth.wrapDegrees(to[0] - fromYaw), to[1] - fromPitch);
		List<Throw> fit = throwsOf.stream().filter(h -> h.along.length <= most && h.angle > angle * 0.6 && h.angle < angle * 1.6).toList();
		if (fit.isEmpty()) {
			fit = throwsOf.stream().filter(h -> h.along.length <= most).toList();
		}
		now = fit.get(random.nextInt(fit.size()));
	}

	/** What the hand does besides, from now on. */
	void stands(double t, double much) {
		other(t, quiet, much);
	}

	void runs(double t, double much) {
		other(t, runs, much);
	}

	private void other(double t, List<double[]> from, double much) {
		double[] before = tremble(t);
		offYaw = before[0];
		offPitch = before[1];
		trembles = from.get(random.nextInt(from.size()));
		trembleSince = t;
		trembleMuch = much;
	}

	boolean arrived(double t) {
		return (t - since) * 20 >= now.along.length - 1;
	}

	private double[] tremble(double t) {
		int n = trembles.length / 2;
		double i = (t - trembleSince) * 20;
		return new double[] {offYaw + trembleMuch * value(trembles, 0, n, i), offPitch + trembleMuch * value(trembles, n, n, i)};
	}

	double[] at(double t) {
		double i = (t - since) * 20 - 1; // the first one is where it is after a tick
		int n = now.along.length;
		double along = i < 0 ? now.along[0] * (i + 1) : value(now.along, 0, n, i), beside = i < 0 ? now.beside[0] * (i + 1) : value(now.beside, 0, n, i);
		double[] to = goal.get(), tremble = tremble(t);
		double yaw = Mth.wrapDegrees(to[0] - fromYaw), pitch = to[1] - fromPitch;
		return new double[] {fromYaw + yaw * along - pitch * beside * Math.signum(yaw) + tremble[0], Math.clamp(fromPitch + pitch * along + Math.abs(yaw) * beside + tremble[1], -89, 89)};
	}

	/** Between two ticks: a smooth line through all of them. */
	private static double value(double[] of, int from, int n, double i) {
		int k = (int) Math.floor(i);
		double p = i - k, a = of[from + Math.clamp(k - 1, 0, n - 1)], b = of[from + Math.clamp(k, 0, n - 1)], c = of[from + Math.clamp(k + 1, 0, n - 1)], d = of[from + Math.clamp(k + 2, 0, n - 1)];
		return b + 0.5 * p * (c - a + p * (2 * a - 5 * b + 4 * c - d + p * (3 * (b - c) + d - a)));
	}
}
