package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** What the players have to do while a {@link com.delversrealm.enemy.WardedBoss} stands behind its barrier, and how long they have for it. */
abstract class Ordeal {
	final DungeonFight fight;
	final ServerLevel level;
	final Room room;
	/** The middle of the room, on its floor. */
	final BlockPos centre;

	Ordeal(DungeonFight fight) {
		this.fight = fight;
		this.level = fight.level;
		this.room = fight.room;
		this.centre = fight.dungeon.origin().offset(room.floor());
	}

	/** Null for a dungeon whose boss has none. */
	static Ordeal of(DungeonFight fight) {
		return switch (fight.dungeon.layout().theme) {
			case CLOCKTOWER -> new CoreHunt(fight);
			case TOMB -> new TrialHunt(fight);
			case MIST -> new MistHunt(fight);
			default -> null;
		};
	}

	/** In ticks; the sun leaves less time. */
	final int limit() {
		return (fight.dungeon.layout().infusion != null ? 35 : 45) * 20;
	}

	/** @param time 1 for the first barrier, 2 for the second, which asks for more */
	abstract void begin(List<ServerPlayer> players, int time);

	/** Called every few ticks; true when it is done. */
	abstract boolean tick(List<ServerPlayer> players);

	/** What is still to be done, for the bar at the top. */
	abstract Component goal();

	/** The time is over: what was done is lost, and in a moment it begins again. */
	abstract void fail();

	/** Clears everything away: they have done it, or the fight is over. */
	abstract void end();
}
