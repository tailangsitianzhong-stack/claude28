package com.delversrealm.companion;

/** What a companion is currently ordered to do. */
public enum CompanionMode {
	/** Follow the owner and fight nearby monsters. */
	FOLLOW,
	/** Stay in place (sit) and only defend itself. */
	STAY,
	/** Mine exposed ores nearby with the held tool, delivering loot to the owner; still fights. */
	MINE;

	public CompanionMode next() {
		return values()[(ordinal() + 1) % values().length];
	}

	public static CompanionMode byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : FOLLOW;
	}

	public String translationKey() {
		return "companion.delversrealm.mode." + name().toLowerCase();
	}
}
