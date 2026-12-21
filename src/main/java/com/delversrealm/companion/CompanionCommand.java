package com.delversrealm.companion;

/** Orders the owner can give from the command wheel. */
public enum CompanionCommand {
	FOLLOW,
	STAY,
	MINE,
	/** Teleport the companion next to the owner. */
	RECALL,
	/** Make the companion hand back the item it is holding. */
	RETURN_ITEM;

	public static CompanionCommand byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : null;
	}

	public String translationKey() {
		return "companion.delversrealm.command." + name().toLowerCase();
	}
}
