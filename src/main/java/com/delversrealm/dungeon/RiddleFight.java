package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What comes over those who got a riddle wrong: one wave, and the door is shut until it is beaten. */
class RiddleFight extends DungeonFight {
	enum Size {
		/** For a wrong answer. */
		WARNING,
		/** Behind the bad door. */
		BAD,
		/** Behind the very bad one: a guardian and a heavy one. */
		AWFUL }

	private final Size size;
	private final int tier;
	/** Where they come out, if it matters. */
	@Nullable
	private final Vec3 from;

	RiddleFight(ServerLevel level, Dungeon dungeon, Room room, List<ServerPlayer> players, Size size, int tier, @Nullable Vec3 from) {
		super(level, dungeon, room, players, 1, size == Size.AWFUL);
		this.size = size;
		this.tier = tier;
		this.from = from;
		this.delay = 20;
	}

	@Override
	void summon(List<ServerPlayer> players) {
		int more = (players.size() - 1) * 2 + companions() / 2;
		switch (size) {
			case WARNING -> {
				spawn(EnemyRole.RANGED, players);
				spawn(EnemyRole.FRONT, 1 + tier / 2 + more, players);
			}
			case BAD -> {
				spawn(EnemyRole.RANGED, 1 + tier / 3, players);
				spawn(EnemyRole.SUPPORT, 1, players);
				spawn(EnemyRole.FRONT, 1 + tier + more, players);
			}
			case AWFUL -> {
				spawnGuardian(players);
				spawn(EnemyRole.HEAVY, 1, players);
				spawn(EnemyRole.FRONT, tier - 1 + more, players);
			}
		}
	}

	private void spawn(EnemyRole role, int count, List<ServerPlayer> players) {
		for (int i = 0; i < count; i++) {
			spawn(role, players);
		}
	}

	@Override
	Vec3 spot(EntityType<?> type, List<ServerPlayer> players, double distance) {
		RandomSource random = level.getRandom();
		for (int i = 0; from != null && i < 40; i++) {
			Vec3 at = free(type, (int) Math.floor(from.x) - dungeon.origin().offset(room.floor()).getX() + random.nextInt(7) - 3,
					(int) Math.floor(from.z) - dungeon.origin().offset(room.floor()).getZ() + random.nextInt(7) - 3);
			if (at != null) {
				return at;
			}
		}
		return super.spot(type, players, distance);
	}
}
