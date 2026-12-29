package com.chaos.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What a real hand did (see tools/hands.py): where it looked in each picture, and which keys it held in each tick. */
record Track(Map<String, List<double[]>> rows) {
	static Track of(String name) {
		Map<String, List<double[]>> rows = new HashMap<>();
		try (InputStream in = Track.class.getResourceAsStream("/" + name + ".tsv")) {
			for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
				String[] cells = line.split("\t");
				double[] row = new double[cells.length - 1];
				for (int i = 0; i < row.length; i++) {
					row[i] = Double.parseDouble(cells[i + 1]);
				}
				rows.computeIfAbsent(cells[0], k -> new ArrayList<>()).add(row);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		return new Track(rows);
	}

	/** That one, or the last there is. */
	double[] at(String what, int i) {
		List<double[]> all = rows.get(what);
		return all.get(Math.min(i, all.size() - 1));
	}

	int many(String what) {
		return rows.get(what).size();
	}

	/** When they turn for the nth time, in seconds. */
	double turn(int n) {
		return rows.get("turn").get(n)[0] / 20;
	}
}
