package com.lastvillager.client;

import java.util.List;

/** One shot after another in one place. */
abstract class Clip {
	/** Of the places in {@link com.lastvillager.Stage#STANDS} the one from which it can be seen. */
	final int stand;
	/** In seconds. */
	final float from;
	final float to;

	Clip(int stand, float from, float to) {
		this.stand = stand;
		this.from = from;
		this.to = to;
	}

	/** What the camera sees; on an upright screen it may be another picture. */
	abstract Shot shot(float t, boolean upright);

	/** What time of the day it is, in ticks: 0 is sunrise, 6000 noon, 12000 sunset, 18000 midnight. */
	abstract long day(float t);

	abstract List<Role> cast();

	/** What goes on besides, a twentieth of a second at a time. */
	void tick(float t) {}
}
