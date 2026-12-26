package com.delversrealm.companion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What companions want from Delvers' Realm. Without that mod every answer is the one given here. */
public interface Realm {
	Realm NONE = new Realm() {};

	/** Whether the player is somewhere companions must not go. */
	default boolean refusesCompanions(ServerPlayer player) {
		return false;
	}

	/** Whether companions leave the ores alone there. */
	default boolean forbidsMining(Level level) {
		return false;
	}

	/** Puts as much of {@code stack} as possible into what the owner carries for that. */
	default void store(Player owner, ItemStack stack) {}

	/** Called every tick of a companion on the server. */
	default void encourage(CompanionEntity companion) {}
}
