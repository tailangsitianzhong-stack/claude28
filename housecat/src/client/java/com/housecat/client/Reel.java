package com.housecat.client;

/** All of the clips, in their order. */
final class Reel {
	static final Clip[] CLIPS = {Moves.FILE == null ? new Play() : new Dance()};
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
