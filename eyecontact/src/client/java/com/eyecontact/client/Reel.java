package com.eyecontact.client;

/** All of the clips, in their order. */
final class Reel {
	/** The song goes that fast: 110 beats a minute, and the first is where it begins. */
	static final float BEAT = 60 / 110f;
	static final Clip[] CLIPS = {new Other.Phones(0), new Other.Frog(1), new Other.Knight(2), new Other.Suit(3), new Other.Hen(4), new Bro(5 * Other.LASTS)};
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
