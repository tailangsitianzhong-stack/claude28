package com.fastest.client;

/** The beats of the music, in ticks from its beginning. */
final class Beat {
	private static final float FIRST = 4.2f;
	private static final float LONG = 13.675f;

	private Beat() {}

	static float at(float beat) {
		return FIRST + LONG * beat;
	}
}
