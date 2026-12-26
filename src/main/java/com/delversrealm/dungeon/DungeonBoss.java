package com.delversrealm.dungeon;

import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;

/**
 * May be implemented by the entity class of a boss made for the dungeons. Not required: any mob in the tag
 * {@code delversrealm:dungeon/<theme>/boss} works (see docs/ENEMIES.md).
 */
public interface DungeonBoss {
	/** The boss just appeared (phase 1) or fell below two thirds (2) or one third (3) of its health. */
	default void onDungeonPhase(int phase) {}

	/** The share of its health at which that phase ends. */
	default float phaseEnds(int phase) {
		return 1.0f - phase / 3.0f;
	}

	/** What the players are told when that phase begins. */
	default String phaseText(int phase) {
		return "dungeon.delversrealm.boss.phase" + phase;
	}

	/** False when the boss brings its own attacks on the floor, so that the room does not add any. */
	default boolean usesRoomHazards() {
		return true;
	}

	/** False while an attack of its own is under way that nobody could get away from together with a wave across the whole room. */
	default boolean leavesRoomForWave() {
		return true;
	}

	/** Called again and again: whether such a wave is announced or on its way. */
	default void onWave(boolean coming) {}

	/** Called again and again: true once when crystals that drain life should grow out of the floor of the room. */
	default boolean growsCrystals() {
		return false;
	}

	/** Whether the floor attacks only at the word of the boss, see {@link #raisesFloor}, and not by itself again and again. */
	default boolean commandsFloor() {
		return false;
	}

	/** Called again and again while the floor is calm: true once when it should attack now. */
	default boolean raisesFloor() {
		return false;
	}

	/** What stands in the bar at the top instead of its name and phase while something has to be done, or null. */
	default Component barText() {
		return null;
	}

	/** Then how much time is left for it, from 0 to 1. */
	default float barLeft() {
		return 1.0f;
	}

	/** And the colour of the bar. */
	default BossEvent.BossBarColor barColour() {
		return BossEvent.BossBarColor.WHITE;
	}

	/** False when the boss calls its own helpers. */
	default boolean usesRoomHelpers() {
		return true;
	}
}
