package com.lastvillager.client;

/** All of the clips, in their order. */
final class Reel {
	static final Clip[] CLIPS = {
			new Tour(0, 0, 3, 23350, Tour.at(-1352, 101, 2418, -1340, 97, 2414, -1312, 82, 2340, -1312, 82, 2344, 60), Tour.at(-1296, 84.5, 2358, -1300, 83.4, 2355, -1312, 80, 2368, -1312, 80, 2366, 65)),
			new Tour(1, 6, 3, 12700, Tour.at(-1352, 101, 2418, -1340, 97, 2414, -1312, 82, 2340, -1312, 82, 2344, 60), Tour.at(-1296, 84.5, 2358, -1300, 83.4, 2355, -1312, 80, 2368, -1312, 80, 2366, 65),
					Tour.at(-1315, 82.2, 2349, -1313, 82.2, 2345, -1307, 82.5, 2330, -1307, 83, 2325, 65)),
			new Tour(2, 15, 3, 14200, Tour.at(-1249, 93, 2497, -1254, 90, 2500, -1277, 77, 2513, -1277, 78, 2512, 60), Tour.at(-1259, 77.2, 2512.5, -1263, 77, 2512.5, -1273, 78.4, 2512.5, -1273, 78.4, 2512.5, 65))};
	static final float END = CLIPS[CLIPS.length - 1].to;

	private Reel() {}

	/** The one that is on, or the last one. */
	static Clip clip(float t) {
		for (Clip clip : CLIPS) {
			if (t < clip.to) {
				return clip;
			}
		}
		return CLIPS[CLIPS.length - 1];
	}
}
