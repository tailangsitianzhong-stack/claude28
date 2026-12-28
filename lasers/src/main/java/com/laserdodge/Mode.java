package com.laserdodge;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/** What is played. */
public enum Mode {
	/** Up to the last one of level 10, which can hardly be dodged. */
	GAME,
	/** On and on. */
	ENDLESS,
	/** Only one wave of a kind, to try it. */
	PRACTICE,
	/** The sketch with Steve, seen through the player's eyes, which look twice by themselves. */
	STEVE(true, true),
	/** The same, but the player turns to look on their own. */
	STEVE_SELF(true, false),
	/** From behind, with shots of its own for the double take. */
	STEVE_BACK(false, true),
	STEVE_BACK_SELF(false, false);

	public static final StreamCodec<RegistryFriendlyByteBuf, Mode> CODEC = ByteBufCodecs.idMapper(i -> values()[Mth.clamp(i, 0, values().length - 1)], Mode::ordinal).cast();

	private final boolean sketch;
	private final boolean first;
	private final boolean directed;

	Mode() {
		this.sketch = this.first = this.directed = false;
	}

	Mode(boolean first, boolean directed) {
		this.sketch = true;
		this.first = first;
		this.directed = directed;
	}

	public boolean sketch() {
		return sketch;
	}

	/** Whether it is seen through the player's eyes. */
	public boolean first() {
		return first;
	}

	/** Whether the double take goes by itself. */
	public boolean directed() {
		return directed;
	}

	/** Whether levels are counted. */
	public boolean counts() {
		return this == GAME || this == ENDLESS;
	}
}
