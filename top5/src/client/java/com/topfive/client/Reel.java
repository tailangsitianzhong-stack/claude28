package com.topfive.client;

/** All of the clips, in their order. */
final class Reel {
	static final float END = 1506 / Cards.FPS;
	static final Clip[] CLIPS = {new Attack(), new Fly(), new Walk(), new Dance(), new Dinner(), new Stroll()};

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
