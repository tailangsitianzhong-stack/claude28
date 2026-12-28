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
	/** The sketch with Steve; the double take is played by the camera. */
	STEVE,
	/** The same, but the camera stays with the player, who turns to look by themselves. */
	STEVE_SELF;

	public static final StreamCodec<RegistryFriendlyByteBuf, Mode> CODEC = ByteBufCodecs.idMapper(i -> values()[Mth.clamp(i, 0, values().length - 1)], Mode::ordinal).cast();

	public boolean sketch() {
		return this == STEVE || this == STEVE_SELF;
	}

	/** Whether levels are counted. */
	public boolean counts() {
		return this == GAME || this == ENDLESS;
	}
}
