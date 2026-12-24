package com.delversrealm.enemy;

import com.delversrealm.DelversRealm;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * What of its own dungeon's theme a monster is proof against, the boss too. Which monsters that are is data: the entity
 * type tags {@code delversrealm:immune/<name>}. Only the extra effect is lost; the damage of a blow stays.
 */
public enum Immunity {
	/** Mossy ruins: cannot be pulled, held or slowed. */
	BINDING,
	/** Ember fortress: neither fire nor lava. */
	BURNING,
	/** Crystal mausoleum: not knocked back or thrown up. */
	LAUNCH,
	/** Ocean droplet: does not drown, and running water does not carry it off. */
	WATER,
	/** Violet flash: lightning does nothing to it. */
	LIGHTNING;

	private final TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE, DelversRealm.id("immune/" + name().toLowerCase(Locale.ROOT)));

	public boolean covers(Entity entity) {
		return entity.is(tag);
	}
}
