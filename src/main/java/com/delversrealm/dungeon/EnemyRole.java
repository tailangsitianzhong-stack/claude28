package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * What a monster is there for in a dungeon fight. Which monsters fill a role is data, not code: the entity type tags
 * {@code delversrealm:dungeon/<theme>/<role>} (see docs/ENEMIES.md).
 */
public enum EnemyRole {
	/** Runs at the players. */
	FRONT(3.0, EntityType.ZOMBIE),
	/** Appears far away and shoots. */
	RANGED(9.0, EntityType.SKELETON),
	/** Big, slow and hard to move. */
	HEAVY(6.0, EntityType.VINDICATOR),
	/** Heals the others; should be dealt with first. */
	SUPPORT(9.0, EntityType.WITCH),
	/** Holds the room before the boss. */
	GUARDIAN(8.0, EntityType.VINDICATOR),
	/** The master of the dungeon, alone in the last chamber (see {@link BossFight}). */
	BOSS(0.0, EntityType.RAVAGER);

	/** Preferred distance from the players when appearing. */
	public final double distance;
	final EntityType<?> fallback;

	EnemyRole(double distance, EntityType<?> fallback) {
		this.distance = distance;
		this.fallback = fallback;
	}

	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	public TagKey<EntityType<?>> tag(DungeonTheme theme) {
		return TagKey.create(Registries.ENTITY_TYPE, DelversRealm.id("dungeon/" + theme.id + "/" + id()));
	}

	/** A random member of the role's tag, or a vanilla stand-in when the tag is empty. */
	public EntityType<?> pick(DungeonTheme theme, RandomSource random) {
		Optional<Holder<EntityType<?>>> picked = BuiltInRegistries.ENTITY_TYPE.get(tag(theme)).flatMap(set -> set.getRandomElement(random));
		return picked.<EntityType<?>>map(Holder::value).orElse(fallback);
	}

	/** Changes what the role changes. */
	void apply(Mob mob) {
		if (this == HEAVY) {
			DungeonFight.scale(mob, Attributes.MAX_HEALTH, 1.7);
			DungeonFight.scale(mob, Attributes.MOVEMENT_SPEED, 0.85);
			DungeonFight.scale(mob, Attributes.SCALE, 1.15);
			DungeonFight.set(mob, Attributes.KNOCKBACK_RESISTANCE, 0.6);
		}
	}

	public String entityTag() {
		return "delversrealm.role." + id();
	}

	public boolean isRoleOf(Mob mob) {
		return mob.entityTags().contains(entityTag());
	}
}
