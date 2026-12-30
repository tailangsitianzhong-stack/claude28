package com.eyecontact.client;

/** All of the clips, in their order. */
final class Reel {
	static final Clip[] CLIPS = {new Other.Alex(0), new Other.Noor(1), new Other.Efe(2), new Other.Kai(3), new Other.Zuri(4), new Bro(5 * Other.LASTS)};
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
