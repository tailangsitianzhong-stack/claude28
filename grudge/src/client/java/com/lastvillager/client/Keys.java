package com.lastvillager.client;

/** Goes softly through rows of numbers: when, and what then. Before the first and after the last it stays. */
final class Keys {
	private final double[][] rows;
	private final double[][] slopes;

	Keys(double[]... rows) {
		this.rows = rows;
		int many = rows.length;
		slopes = new double[many][rows[0].length];
		for (int i = 1; i < many - 1; i++) {
			double wide0 = rows[i][0] - rows[i - 1][0];
			double wide1 = rows[i + 1][0] - rows[i][0];
			for (int k = 1; k < rows[0].length; k++) {
				double before = (rows[i][k] - rows[i - 1][k]) / wide0;
				double after = (rows[i + 1][k] - rows[i][k]) / wide1;
				// where it turns back it stands still for a moment, and it never overshoots
				slopes[i][k] = before * after <= 0 ? 0 : (wide0 + wide1) * 3 / ((2 * wide1 + wide0) / before + (wide1 + 2 * wide0) / after);
			}
		}
		for (int k = 1; k < rows[0].length && many > 1; k++) {
			slopes[0][k] = (rows[1][k] - rows[0][k]) / (rows[1][0] - rows[0][0]);
			slopes[many - 1][k] = (rows[many - 1][k] - rows[many - 2][k]) / (rows[many - 1][0] - rows[many - 2][0]);
		}
	}

	/** One number: when, what, when, what... */
	static Keys line(double... points) {
		double[][] rows = new double[points.length / 2][];
		for (int i = 0; i < rows.length; i++) {
			rows[i] = new double[] {points[2 * i], points[2 * i + 1]};
		}
		return new Keys(rows);
	}

	double get(double t) {
		return get(t, 1);
	}

	double get(double t, int k) {
		int last = rows.length - 1;
		if (t <= rows[0][0] || last == 0) {
			return rows[0][k];
		}
		if (t >= rows[last][0]) {
			return rows[last][k];
		}
		int i = 0;
		while (t > rows[i + 1][0]) {
			i++;
		}
		double wide = rows[i + 1][0] - rows[i][0];
		double s = (t - rows[i][0]) / wide;
		double s2 = s * s;
		double s3 = s2 * s;
		return (2 * s3 - 3 * s2 + 1) * rows[i][k] + (s3 - 2 * s2 + s) * wide * slopes[i][k] + (3 * s2 - 2 * s3) * rows[i + 1][k] + (s3 - s2) * wide * slopes[i + 1][k];
	}
}
