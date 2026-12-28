package com.fastest.client;

/** Goes through the given points, never back between two that go forth. */
final class Curve {
	private final double[] at;
	private final double[] to;
	private final double[] slope;

	/** When, where, when, where... */
	Curve(double... points) {
		int many = points.length / 2;
		at = new double[many];
		to = new double[many];
		slope = new double[many];
		for (int i = 0; i < many; i++) {
			at[i] = points[2 * i];
			to[i] = points[2 * i + 1];
		}
		for (int i = 0; i < many; i++) {
			if (i == 0 || i == many - 1) {
				int first = i == 0 ? 0 : i - 1;
				slope[i] = (to[first + 1] - to[first]) / (at[first + 1] - at[first]);
			} else {
				double before = (to[i] - to[i - 1]) / (at[i] - at[i - 1]);
				double after = (to[i + 1] - to[i]) / (at[i + 1] - at[i]);
				slope[i] = before * after <= 0 ? 0 : 2 / (1 / before + 1 / after);
			}
		}
	}

	/** Before the first and after the last point it goes on as it did there. */
	double get(double t) {
		int last = at.length - 1;
		if (t <= at[0]) {
			return to[0] + (t - at[0]) * slope[0];
		}
		if (t >= at[last]) {
			return to[last] + (t - at[last]) * slope[last];
		}
		int i = 0;
		while (t > at[i + 1]) {
			i++;
		}
		double wide = at[i + 1] - at[i];
		double s = (t - at[i]) / wide;
		double s2 = s * s;
		double s3 = s2 * s;
		return (2 * s3 - 3 * s2 + 1) * to[i] + (s3 - 2 * s2 + s) * wide * slope[i] + (3 * s2 - 2 * s3) * to[i + 1] + (s3 - s2) * wide * slope[i + 1];
	}
}
