package com.topfive.client;

/** All of the clips, in their order. */
final class Reel {
	static final float END = 1506 / Cards.FPS;
	static final Clip[] CLIPS = {new Attack(), new Fly(), new Walk(), new Trial(3, 918, 1112, 406, Bones.OLD),
			new Trial(4, 1161, 1322, 714, Bones.WHITE), new Trial(5, 1410, 1506, 460, Bones.BLACK)};

	private Reel() {}

	/** The one that is on. */
	static Clip clip(float t) {
		for (Clip clip : CLIPS) {
			if (t >= clip.from && t < clip.to) {
				return clip;
			}
		}
		return null;
	}

	/** The one that is on, or comes next: behind the cards it is already there. */
	static Clip next(float t) {
		for (Clip clip : CLIPS) {
			if (t < clip.to) {
				return clip;
			}
		}
		return CLIPS[CLIPS.length - 1];
	}
}
