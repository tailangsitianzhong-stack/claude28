package com.housecat.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.joml.Vector3f;

/** How somebody moves, sixty times a second, as tools/film/housecat_moves.py has read it from a film. */
final class Moves {
	/** Where that is written down, or null: then there is no dance. */
	static final String FILE = System.getenv("CAT_DANCE");
	static final int FPS = 60;
	private static final int TAIL = 9;

	/** Legs: hip, knee, ankle, where the toes point, the front of the leg, the top of the foot. Arms: shoulder, elbow, wrist, where the fingers point, along the knuckles. The left one first. */
	record Moment(Vector3f hip, Vector3f neck, Vector3f neckDown, Vector3f hipDown, Vector3f chest, Vector3f belly, Vector3f head, Vector3f headUp, Vector3f face, Vector3f[][] legs, Vector3f[][] arms, Vector3f[] tail) {}

	final double pixel;
	final float fov;
	private final Moment[] all;

	Moves() {
		try {
			List<String> lines = Files.readAllLines(Path.of(FILE));
			String[] first = lines.getFirst().split(" ");
			pixel = Double.parseDouble(first[0]);
			fov = Float.parseFloat(first[1]);
			all = lines.stream().skip(1).map(Moves::read).toArray(Moment[]::new);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static Moment read(String line) {
		String[] words = line.split(" ");
		int[] next = {0};
		java.util.function.Supplier<Vector3f> one = () -> new Vector3f(Float.parseFloat(words[next[0]++]), Float.parseFloat(words[next[0]++]), Float.parseFloat(words[next[0]++]));
		java.util.function.IntFunction<Vector3f[]> some = many -> {
			Vector3f[] them = new Vector3f[many];
			for (int i = 0; i < many; i++) {
				them[i] = one.get();
			}
			return them;
		};
		Vector3f[] b = some.apply(9);
		return new Moment(b[0], b[1], b[2], b[3], b[4], b[5], b[6], b[7], b[8], new Vector3f[][] {some.apply(6), some.apply(6)}, new Vector3f[][] {some.apply(5), some.apply(5)}, some.apply(TAIL));
	}

	float lasts() {
		return all.length / (float) FPS;
	}

	Moment at(float t) {
		return all[Math.clamp(Math.round(t * FPS), 0, all.length - 1)];
	}
}
