package com.delversrealm.companion.realm;

import com.delversrealm.ally.Allies;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionExperience;
import com.delversrealm.companion.CompanionItems;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.companion.CompanionTravel;
import com.delversrealm.companion.Realm;
import com.delversrealm.dungeon.Courses;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.item.AbyssCrown;
import com.delversrealm.storage.PortableStorage;
import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Ties companions and Delvers' Realm together. Must not be touched while that mod is not there. */
public final class RealmLink implements Realm, Allies.Party {
	private RealmLink() {}

	public static Realm connect() {
		RealmLink link = new RealmLink();
		Allies.join(link);
		RealmLoot.init();
		return link;
	}

	// ---------------------------------------------------------------- what companions ask

	@Override
	public boolean refusesCompanions(ServerPlayer player) {
		return Courses.isForgotten(player);
	}

	@Override
	public boolean forbidsMining(Level level) {
		return level.dimension() == Dungeons.DUNGEON;
	}

	@Override
	public void store(Player owner, ItemStack stack) {
		PortableStorage.depositIntoAny(owner, stack);
	}

	@Override
	public void encourage(CompanionEntity companion) {
		AbyssCrown.encourage(companion, companion.getOwner());
	}

	// ---------------------------------------------------------------- what the realm asks

	@Override
	public Class<? extends Mob> type() {
		return CompanionEntity.class;
	}

	@Override
	public boolean isDowned(Entity ally) {
		return ((CompanionEntity) ally).isDowned();
	}

	@Override
	public boolean isOwnedBy(Entity ally, Player player) {
		return ((CompanionEntity) ally).isOwnedBy(player);
	}

	@Override
	public boolean follows(Entity ally) {
		return ((CompanionEntity) ally).getMode() != CompanionMode.STAY;
	}

	@Override
	public boolean findsTraps(Entity ally) {
		return ((CompanionEntity) ally).getJob() == CompanionJob.MINER;
	}

	@Override
	public int bring(ServerPlayer player, ServerLevel origin, ServerLevel destination) {
		return CompanionTravel.bring(player, origin, destination);
	}

	@Override
	public void dungeonCleared(ServerLevel level, Collection<ServerPlayer> players) {
		CompanionExperience.dungeonCleared(level, players);
	}

	@Override
	public ItemStack charter() {
		return new ItemStack(CompanionItems.PARTY_CHARTER);
	}
}
