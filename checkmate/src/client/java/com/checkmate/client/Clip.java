package com.checkmate.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/** One shot after another in one place. */
abstract class Clip {
	/** Of the places in {@link com.checkmate.Stage#STANDS} the one from which it can be seen. */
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

	/** Through whose eyes it is seen, or null if through nobody's. */
	Gamer.Now eyes(float t) {
		return null;
	}

	/** What is in their hand. */
	ItemStack holds(float t) {
		return ItemStack.EMPTY;
	}

	/** What else is in their hand, something the game does not know. */
	Hand.Thing thing(float t) {
		return null;
	}

	/** What is on the screen in front of all that. */
	void screen(float t, GuiGraphicsExtractor graphics) {}

	/** What goes on besides, a twentieth of a second at a time. */
	void tick(float t) {}
}
