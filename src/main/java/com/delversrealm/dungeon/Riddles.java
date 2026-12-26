package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;

/**
 * The riddle rooms somebody is in or near. What stands in them is there only as long, and is another riddle of the same
 * kind the next time.
 */
public final class Riddles {
	/** From this far outside the room its things can be seen. */
	private static final double SEEN = 6.0;

	private record Key(int dungeon, int room) {}

	private static final Map<Key, RiddleRoom> OPEN = new HashMap<>();

	private Riddles() {}

	/** Called every few ticks for every riddle room; true at the moment it is solved. */
	static boolean tick(ServerLevel level, Dungeon dungeon, Room room) {
		Key key = new Key(dungeon.id, room.index());
		RiddleRoom riddle = OPEN.get(key);
		var near = room.inside(dungeon.origin()).inflate(SEEN, 2.0, SEEN);
		boolean seen = level.players().stream().anyMatch(p -> p.isAlive() && near.contains(p.position()));
		if (riddle == null) {
			if (!seen || dungeon.cleared(room.index())) {
				return false;
			}
			riddle = RiddleRoom.of(level, dungeon, room);
			OPEN.put(key, riddle);
		}
		if (!seen && !riddle.isFighting()) {
			OPEN.remove(key).close();
			return false;
		}
		if (dungeon.cleared(room.index())) {
			return false;
		}
		if (!riddle.isSolved()) { // somebody may have found the answer since the last time
			riddle.tick();
		}
		return riddle.isSolved();
	}

	/** Takes away what stands in the riddle rooms of that dungeon. */
	static void close(Dungeon dungeon) {
		OPEN.entrySet().removeIf(entry -> {
			if (entry.getKey().dungeon != dungeon.id) {
				return false;
			}
			entry.getValue().close();
			return true;
		});
	}

	static void forget() {
		OPEN.clear();
	}

	/** What is to be touched next to solve it, for tests; nothing while the room does not listen. */
	public static List<RiddleProp> solution(Dungeon dungeon, Room room) {
		RiddleRoom riddle = OPEN.get(new Key(dungeon.id, room.index()));
		return riddle == null || !riddle.listens() ? List.of() : riddle.solution();
	}

	/** All that can be touched there. */
	public static List<RiddleProp> props(Dungeon dungeon, Room room) {
		RiddleRoom riddle = OPEN.get(new Key(dungeon.id, room.index()));
		return riddle == null ? List.of() : List.copyOf(riddle.props);
	}

	/** For tests: the good, the bad and the very bad one of the three doors. */
	public static List<RiddleProp> behindDoors(Dungeon dungeon, Room room) {
		FateDoors doors = (FateDoors) OPEN.get(new Key(dungeon.id, room.index()));
		return java.util.Arrays.stream(FateDoors.Fate.values()).map(fate -> doors.props.get(doors.fates().indexOf(fate))).toList();
	}

	/** What is written there, line by line. */
	public static List<String> words(Dungeon dungeon, Room room) {
		RiddleRoom riddle = OPEN.get(new Key(dungeon.id, room.index()));
		return riddle == null ? List.of() : riddle.written().getString().lines().toList();
	}
}
