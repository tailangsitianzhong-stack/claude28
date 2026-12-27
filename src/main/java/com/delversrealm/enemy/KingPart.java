package com.delversrealm.enemy;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** What reaches into the room of the gaoler king once he has outgrown it. It has no life of its own: whoever hits it hits him. */
public abstract class KingPart extends BossPart {
	/** Null on the client. */
	protected GaolerKing king;

	protected KingPart(EntityType<? extends KingPart> type, Level level, Look look) {
		super(type, level, look);
	}

	@Override
	protected DungeonMonster whole() {
		return king;
	}

	@Override
	protected boolean pass(ServerLevel level, DamageSource source, float damage) {
		return king.throughPart(level, source, damage);
	}

	@Override
	protected String kin() {
		return "abyss_king";
	}
}
