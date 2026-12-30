package com.housecat.client;

/** All of the clips, in their order. */
final class Reel {
	static final Clip[] CLIPS = {Meadow.VIEWS != null ? new Meadow() : Moves.FILE != null ? new Dance() : Cuts.ON ? new Cuts() : new Play()};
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
