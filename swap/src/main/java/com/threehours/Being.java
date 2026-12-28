package com.threehours;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/** Somebody the game does not have: wheat on two legs, an ore with a pickaxe, or Steve himself. They only ever are in a player's own game. */
public final class Being extends PathfinderMob {
	public enum Kind {
		WHEAT, ORE, STEVE
	}

	public Kind kind = Kind.WHEAT;

	public Being(EntityType<? extends Being> type, Level level) {
		super(type, level);
	}
}
