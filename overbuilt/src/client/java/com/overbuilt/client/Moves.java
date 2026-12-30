package com.overbuilt.client;

/** How the robots stand and go; low is how far they are down, 0 to 1. */
final class Moves {
	private Moves() {}

	private static double wave(double u) {
		return Math.sin(u * Math.PI * 2);
	}

	/** The smallest does it as its builder does. */
	static Rig.Stance first(double t, double low) {
		Rig.Stance now = new Rig.Stance();
		now.y = -0.45 * low;
		now.nods = 24 * low;
		now.z = 0.1 * low;
		double idle = wave(t * 0.6);
		return now.part("head", -18 * low + idle * 2, wave(t * 0.35) * 9, 0).part("legl", -24 * low, 0, 0).part("legr", -24 * low, 0, 0)
				.part("arml", -20 * low + idle * 4, 0, 5 + idle * 2).part("armr", -20 * low - idle * 4, 0, -5 - idle * 2);
	}

	/** On two legs. */
	static Rig.Stance two(double t, double low, double size, double spread) {
		Rig.Stance now = new Rig.Stance();
		double idle = wave(t * 0.4);
		now.y = -size * (0.012 + 0.004 * idle + 0.17 * low);
		now.z = -size * 0.035 * low;
		now.nods = 2 + 13 * low;
		now.feet[0][0] = spread;
		now.feet[1][0] = -spread;
		return now.part("head", -10 * low, wave(t * 0.23) * 10, 0).part("chest", 3 * low, wave(t * 0.2) * 2, 0)
				.part("arml", -14 * low + idle * 2, 0, 7 + 6 * low).part("armr", -14 * low - idle * 2, 0, -7 - 6 * low)
				.part("handl", -18 - 30 * low, 0, 0).part("handr", -18 - 30 * low, 0, 0);
	}

	/** On four legs that stand apart; goes is how many steps it has gone, long how long one is. */
	static Rig.Stance four(double t, double low, double size, double spread, double goes, double step) {
		Rig.Stance now = new Rig.Stance();
		double idle = wave(t * 0.3);
		now.y = -size * (0.2 + 0.006 * idle + 0.16 * low);
		now.nods = wave(goes) * (step > 0 ? 1.2 : 0) + 3 * low;
		now.leans = wave(goes / 2) * (step > 0 ? 1.5 : 0);
		for (int i = 0; i < 4; i++) {
			now.feet[i][0] = i % 2 == 0 ? spread : -spread;
			now.feet[i][2] = i < 2 ? spread * 0.6 : -spread * 0.6;
			// two at a time, across
			double u = goes + (i == 0 || i == 3 ? 0 : 0.5);
			u -= Math.floor(u);
			if (step > 0) {
				double swing = Math.clamp((u - 0.55) / 0.45, 0, 1);
				double soft = swing * swing * (3 - 2 * swing);
				now.feet[i][2] += step * (u < 0.55 ? 0.5 - u / 0.55 : soft - 0.5);
				now.feet[i][1] = step * 0.45 * Math.sin(Math.PI * swing);
			}
		}
		return now.part("head", -2 - 4 * low + idle * 2, wave(t * 0.17) * 8, 0).part("jaw", 2 + 3 * Math.max(0, idle) + 14 * low, 0, 0);
	}
}
