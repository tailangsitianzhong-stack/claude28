package com.delversrealm.ally;

import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/**
 * Those who fight at the side of the players. They come from another mod (Delvers' Companions), which tells about them
 * here; as long as nobody does, there are none, and every question is answered with no. Nothing else in this mod may
 * know the classes of that one.
 */
public final class Allies {
	/** What this mod has to know about them. Only what {@link #is} is asked about. */
	public interface Party {
		/** What all of them are, and nobody else is. */
		Class<? extends Mob> type();

		/** Knocked out: neither to be fought nor to be healed. */
		boolean isDowned(Entity ally);

		boolean isOwnedBy(Entity ally, Player player);

		/** Whether it goes where its owner goes, and has not been told to wait. */
		boolean follows(Entity ally);

		/** Whether it notices traps, and shows them to its owner. */
		boolean findsTraps(Entity ally);

		/** Takes those who follow the player from one place to the player's. Returns how many came. */
		int bring(ServerPlayer player, ServerLevel origin, ServerLevel destination);

		/** The boss of a dungeon has been beaten by these players. */
		void dungeonCleared(ServerLevel level, Collection<ServerPlayer> players);

		/** What makes room for one more of them; the bosses leave it behind. */
		ItemStack charter();
	}

	private static Party party;

	private Allies() {}

	/** Called once, while the game starts. */
	public static void join(Party party) {
		if (Allies.party != null) {
			throw new IllegalStateException("there is a party already: " + Allies.party);
		}
		Allies.party = party;
	}

	/**
	 * The key of the words to show: {@code key} + ".allies", which the companions' mod brings along, when that mod is there.
	 * Asks the mod loader, as words are chosen for items before anybody has joined.
	 */
	public static String words(String key) {
		return FabricLoader.getInstance().isModLoaded("delverscompanions") ? key + ".allies" : key;
	}

	/** Whether there can be any. */
	public static boolean exist() {
		return party != null;
	}

	/** Only to be asked if they {@link #exist}. */
	public static Class<? extends Mob> type() {
		return party.type();
	}

	public static boolean is(Entity entity) {
		return party != null && party.type().isInstance(entity);
	}

	/** One of them, on its feet. */
	public static boolean isUp(Entity entity) {
		return is(entity) && !party.isDowned(entity);
	}

	public static boolean isOwnedBy(Entity entity, Player player) {
		return is(entity) && party.isOwnedBy(entity, player);
	}

	public static boolean follows(Entity entity) {
		return is(entity) && party.follows(entity);
	}

	public static boolean findsTraps(Entity entity) {
		return is(entity) && party.findsTraps(entity);
	}

	/** All living ones in there. */
	public static List<? extends Mob> in(EntityGetter level, AABB area, Predicate<? super Mob> which) {
		return party == null ? List.of() : level.getEntitiesOfClass(party.type(), area, ally -> ally.isAlive() && which.test(ally));
	}

	/** All living ones in the loaded part of that dimension. */
	public static List<? extends Mob> in(ServerLevel level, Predicate<? super Mob> which) {
		return party == null ? List.of() : level.getEntities(EntityTypeTest.forClass(party.type()), ally -> ally.isAlive() && which.test(ally));
	}

	public static int bring(ServerPlayer player, ServerLevel origin, ServerLevel destination) {
		return party == null ? 0 : party.bring(player, origin, destination);
	}

	public static void dungeonCleared(ServerLevel level, Collection<ServerPlayer> players) {
		if (party != null) {
			party.dungeonCleared(level, players);
		}
	}

	/** Players and their allies: whom monsters are after, and healing is meant for. */
	public static boolean isSide(LivingEntity entity) {
		return entity instanceof Player || is(entity);
	}

	/** What the bosses leave behind for the party; empty if there is no such thing. */
	public static ItemStack charter() {
		return party == null ? ItemStack.EMPTY : party.charter();
	}
}
