package com.delversrealm.companion;

import java.util.Collection;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

/** Experience the whole party shares: from monsters struck down nearby and from dungeons cleared. */
public final class CompanionExperience {
	/** How close a companion has to be to learn from a fight. */
	public static final double RANGE = 16.0;
	public static final int MONSTER = 5;
	public static final int BOSS = 40;
	/** A monster with at least this much health counts as a boss. */
	public static final float BOSS_HEALTH = 60.0f;
	public static final int DUNGEON = 60;

	private CompanionExperience() {}

	public static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Enemy && entity.level() instanceof ServerLevel level
					&& (source.getEntity() instanceof ServerPlayer || source.getEntity() instanceof CompanionEntity)) {
				int amount = entity.getMaxHealth() >= BOSS_HEALTH ? BOSS : MONSTER;
				for (CompanionEntity companion : near(level, entity)) {
					companion.gainXp(amount);
				}
			}
		});
	}

	/** For every companion who came along with one of those who cleared a dungeon. */
	public static void dungeonCleared(ServerLevel level, Collection<ServerPlayer> players) {
		for (CompanionEntity companion : level.getEntities(ModEntities.COMPANION,
				c -> c.isAlive() && !c.isDowned() && players.stream().anyMatch(c::isOwnedBy))) {
			companion.gainXp(DUNGEON);
		}
	}

	private static java.util.List<CompanionEntity> near(ServerLevel level, LivingEntity entity) {
		return level.getEntitiesOfClass(CompanionEntity.class, entity.getBoundingBox().inflate(RANGE),
				c -> c.isAlive() && !c.isDowned() && c.isTame() && c.distanceToSqr(entity) <= RANGE * RANGE);
	}
}
