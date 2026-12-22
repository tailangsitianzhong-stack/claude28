package com.delversrealm.ruins;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** The kinds of great ruins. */
public enum RuinType {
	TOWER, TEMPLE, ARENA, TOMB;

	public Component title() {
		return Component.translatable("ruin.delversrealm." + name().toLowerCase(Locale.ROOT));
	}
}
