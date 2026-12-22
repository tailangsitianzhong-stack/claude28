package com.delversrealm.dungeon;

/**
 * May be implemented by the entity class of a boss made for the dungeons. Not required: any mob in the tag
 * {@code delversrealm:dungeon/<theme>/boss} works (see docs/ENEMIES.md).
 */
public interface DungeonBoss {
	/** The boss just appeared (phase 1) or fell below two thirds (2) or one third (3) of its health. */
	default void onDungeonPhase(int phase) {}

	/** False when the boss brings its own attacks on the floor, so that the room does not add any. */
	default boolean usesRoomHazards() {
		return true;
	}

	/** False when the boss calls its own helpers. */
	default boolean usesRoomHelpers() {
		return true;
	}
}
