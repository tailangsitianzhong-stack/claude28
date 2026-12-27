package com.delversrealm.dungeon;

import com.delversrealm.ally.Allies;
import org.jspecify.annotations.Nullable;
import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonData.Phase;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.SealedKey;
import com.delversrealm.world.ModDimensions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The life of every dungeon: a key used at an altar plans one, it is built room by room in its own empty dimension, the
 * altar's gate opens, fights seal and unseal rooms, and some time after everyone has left it is taken down again.
 */
public final class Dungeons {
	public static final ResourceKey<Level> DUNGEON = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("dungeon"));
	/** Ticks an empty dungeon stays open, so that someone who fell can come back. */
	public static final int KEEP_UNFINISHED = 20 * 60 * 10;
	public static final int KEEP_COMPLETED = 20 * 60 * 2;

	/** Fights are not saved: after a restart the room simply waits for players again. */
	private static final Map<Long, DungeonFight> FIGHTS = new HashMap<>();
	private static int closingWait;

	private Dungeons() {}

	public static void init() {
		DungeonRecord.init();
		Bestiary.init();
		DungeonRun.init();
		DungeonProtection.init();
		Courses.init();
		SealedThrone.init();
		ServerTickEvents.END_SERVER_TICK.register(Dungeons::tick);
		// The monsters of a room do not shoot each other in the back.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof Enemy && source.getEntity() instanceof Enemy
				&& entity.entityTags().contains(DungeonFight.TAG) && source.getEntity().entityTags().contains(DungeonFight.TAG)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FIGHTS.clear();
			Riddles.forget();
			CourseWorks.forget();
			SealedThrone.forget();
			closingWait = 0;
		});
	}

	// ---------------------------------------------------------------- opening

	/** Whether that altar stands in a castle of the Abyssal Kingdom. */
	public static boolean isCastle(ServerLevel level, BlockPos altarBlock) {
		return AbyssAltars.isCastle(level, altarBlock);
	}

	/** Plans a dungeon for the altar platform around {@code altarBlock}. Returns a message key when that is not possible. */
	public static Optional<String> open(ServerLevel level, BlockPos altarBlock) {
		return open(level, altarBlock, (DungeonTheme) null);
	}

	/** As above, for a dungeon of the given theme, or of any if that is null. */
	public static Optional<String> open(ServerLevel level, BlockPos altarBlock, @Nullable DungeonTheme theme) {
		long seed = level.getRandom().nextLong();
		// The seed alone says what a dungeon is like, so draw until one of the wanted theme comes up.
		while (theme != null && DungeonLayout.themeOf(seed) != theme) {
			seed = level.getRandom().nextLong();
		}
		return open(level, altarBlock, seed);
	}

	public static Optional<String> open(ServerLevel level, BlockPos altarBlock, long seed) {
		return open(level, altarBlock, seed, null);
	}

	/** With that sunlit or abyssal key at an altar of its realm: the key says where it has been already. */
	public static Optional<String> openInfused(ServerLevel level, BlockPos altarBlock, ItemStack key) {
		return open(level, altarBlock, level.getRandom().nextLong(), key);
	}

	/** With the Key of the Sealed Throne at the altar of a castle: straight to the gate under the throne, if that key has opened it before. */
	public static Optional<String> openSealed(ServerLevel level, BlockPos altarBlock, ItemStack key) {
		return SealedKey.knowsTheWay(key) ? open(level, altarBlock, level.getRandom().nextLong(), key) : Optional.of("needs_king");
	}

	private static Optional<String> open(ServerLevel level, BlockPos altarBlock, long seed, @Nullable ItemStack special) {
		DungeonData data = DungeonData.get(level.getServer());
		Optional<Altar> altar = data.altarNear(level, altarBlock);
		if (altar.isEmpty() || level.getServer().getLevel(DUNGEON) == null) {
			return Optional.of("dead_altar");
		}
		BlockPos base = altar.get().base().orElseThrow();
		if (data.fromAltar(level.dimension(), base).isPresent()) {
			return Optional.of("already_open");
		}
		boolean castle = AbyssAltars.isCastle(level, base);
		DungeonTheme fixed = level.dimension() == ModDimensions.FORGOTTEN_RUINS ? RuinAltars.theme(level, altar.get())
				: level.dimension() == ModDimensions.ABYSSAL_KINGDOM && !castle ? AbyssAltars.theme(altar.get()) : null;
		if (special != null && fixed != null && InfusedKey.conquered(special).contains(fixed.id)) {
			return Optional.of("already_conquered");
		}
		boolean sealed = castle && special != null && SealedKey.is(special);
		data.create(seed, base, altar.get().facing(), now(level.getServer()), castle, fixed, special != null && !sealed, sealed);
		level.playSound(null, altarBlock, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.0f, 0.7f);
		return Optional.empty();
	}

	private static long now(MinecraftServer server) {
		return server.overworld().getGameTime();
	}

	// ---------------------------------------------------------------- travelling

	/** Where a dungeon gate leads; null when it leads nowhere (any more). */
	public static TeleportTransition destination(ServerLevel from, Entity entity, BlockPos entry) {
		DungeonData data = DungeonData.get(from.getServer());
		if (from.dimension() == DUNGEON) {
			Dungeon here = data.at(entry).orElse(null);
			return here != null && SealedThrone.isGate(from, here, entry) ? SealedThrone.destination(from, here, entity) : exit(from.getServer(), here, entity);
		}
		ServerLevel to = from.getServer().getLevel(DUNGEON);
		Dungeon dungeon = data.altarNear(from, entry).flatMap(a -> data.fromAltar(from.dimension(), a.base().orElseThrow())).orElse(null);
		if (to == null || dungeon == null || dungeon.phase != Phase.OPEN || dungeon.layout().theme.isForgotten() && Allies.is(entity)) {
			return null;
		}
		if (dungeon.layout().theme.isForgotten() && entity instanceof ServerPlayer player) { // whoever has been further comes back there
			Room checkpoint = Courses.last(player, dungeon).orElse(null);
			if (checkpoint != null) {
				return new TeleportTransition(to, Courses.arrival(dungeon, checkpoint), Vec3.ZERO, checkpoint.fromParent().toYRot(), 0.0f, TeleportTransition.PLAY_PORTAL_SOUND);
			}
		}
		Room entrance = dungeon.layout().entrance();
		return new TeleportTransition(to, Vec3.atBottomCenterOf(DungeonBuilder.arrival(dungeon.origin(), entrance)), Vec3.ZERO,
				DungeonBuilder.arrivalYaw(entrance), 0.0f, TeleportTransition.PLAY_PORTAL_SOUND);
	}

	/** Back to the altar the dungeon was opened from, or home if there is no such dungeon. */
	private static TeleportTransition exit(MinecraftServer server, Dungeon dungeon, Entity entity) {
		ServerLevel realm = dungeon == null ? null : server.getLevel(dungeon.realm());
		if (realm != null) {
			return new TeleportTransition(realm, Vec3.atBottomCenterOf(DungeonAltars.arrival(dungeon.altar, dungeon.facing)), Vec3.ZERO,
					dungeon.facing.toYRot(), 0.0f, TeleportTransition.PLAY_PORTAL_SOUND);
		}
		return entity instanceof ServerPlayer player ? player.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING) : null;
	}

	// ---------------------------------------------------------------- ticking

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(DUNGEON);
		ServerLevel caverns = server.getLevel(ModDimensions.CRYSTAL_CAVERNS);
		if (level == null || caverns == null) {
			return;
		}
		int time = server.getTickCount();
		if (time % 20 == 0) {
			DungeonAltars.tick(caverns);
			ServerLevel ruins = server.getLevel(ModDimensions.FORGOTTEN_RUINS);
			if (ruins != null) {
				RuinAltars.tick(ruins);
			}
			ServerLevel kingdom = server.getLevel(ModDimensions.ABYSSAL_KINGDOM);
			if (kingdom != null) {
				AbyssAltars.tick(kingdom);
			}
		}
		Courses.tick(level);
		DungeonData data = DungeonData.get(server);
		if (time % 20 == 10) {
			for (ServerPlayer player : List.copyOf(level.players())) {
				sendAwayIfLost(server, data, player);
			}
		}
		for (Dungeon dungeon : data.dungeons()) {
			ServerLevel realm = server.getLevel(dungeon.realm());
			if (realm == null) {
				continue;
			}
			switch (dungeon.phase) {
				case BUILDING -> {
					if (time % 3 == 0) {
						build(level, realm, data, dungeon);
					}
				}
				case OPEN -> {
					SealedThrone.tick(level, data, dungeon);
					if (time % DungeonFight.INTERVAL == 0) {
						run(server, level, realm, data, dungeon);
					}
				}
				case CLOSING -> close(server, level, data, dungeon);
			}
		}
	}

	/** For players who logged out in a dungeon that is gone by now. */
	private static void sendAwayIfLost(MinecraftServer server, DungeonData data, ServerPlayer player) {
		Dungeon dungeon = data.at(player.blockPosition()).orElse(null);
		if ((dungeon == null || dungeon.phase != Phase.OPEN) && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
			player.teleport(exit(server, dungeon, player));
		}
	}

	private static void build(ServerLevel level, ServerLevel realm, DungeonData data, Dungeon dungeon) {
		DungeonLayout layout = dungeon.layout();
		BlockPos altar = DungeonAltars.altarBlock(dungeon.altar, dungeon.facing);
		if (dungeon.version != DungeonLayout.VERSION) {
			startClosing(realm, data, dungeon);
			return;
		}
		if (dungeon.progress < layout.rooms.size()) {
			DungeonBuilder.build(level, layout, dungeon.origin(), layout.rooms.get(dungeon.progress++));
			realm.sendParticles(ParticleTypes.ENCHANT, altar.getX() + 0.5, altar.getY() + 1.6, altar.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.4);
			realm.playSound(null, altar, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 0.5f + dungeon.progress * 0.08f);
		} else {
			dungeon.phase = Phase.OPEN;
			dungeon.emptySince = now(level.getServer());
			DungeonAltars.setOpen(realm, dungeon.altar, dungeon.facing, true);
			realm.playSound(null, altar, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.4f, 1.4f);
		}
		data.setDirty();
	}

	private static void run(MinecraftServer server, ServerLevel level, ServerLevel realm, DungeonData data, Dungeon dungeon) {
		trackPlayers(server, level, realm, data, dungeon);
		long limit = dungeon.completed ? KEEP_COMPLETED : KEEP_UNFINISHED;
		if (dungeon.version != DungeonLayout.VERSION || dungeon.players.isEmpty() && now(server) - dungeon.emptySince > limit) {
			startClosing(realm, data, dungeon);
			return;
		}
		if (dungeon.players.isEmpty()) {
			// Whoever was in a fight has left; let the fight notice.
			for (Room room : dungeon.layout().rooms) {
				if (FIGHTS.containsKey(key(dungeon, room))) {
					fight(level, data, dungeon, room);
				}
			}
			Riddles.close(dungeon);
			return;
		}
		boolean sweep = server.getTickCount() % 20 == 0;
		for (ServerPlayer player : level.players()) {
			if (dungeon.players.contains(player.getUUID())) {
				DungeonRun.updateBar(player);
				if (sweep && !player.isSpectator()) {
					DungeonTraps.notice(level, player);
				}
			}
		}
		for (Room room : dungeon.layout().rooms) {
			if (room.type() == Type.RIDDLE && Riddles.tick(level, dungeon, room)) {
				solved(level, data, dungeon, room);
			}
			if (!room.isFight() || dungeon.cleared(room.index())) {
				continue;
			}
			if (FIGHTS.containsKey(key(dungeon, room))) {
				fight(level, data, dungeon, room);
				continue;
			}
			AABB inside = room.inside(dungeon.origin());
			if (dungeon.state(room.index()) == Dungeon.FIGHTING) {
				reset(level, data, dungeon, room); // interrupted by a restart
			}
			if (sweep) {
				level.getEntitiesOfClass(Mob.class, inside.inflate(3.0), m -> m.entityTags().contains(DungeonFight.TAG)).forEach(Entity::discard);
			}
			List<ServerPlayer> players = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && inside.inflate(-1.0, 0.0, -1.0).contains(p.position()));
			if (!players.isEmpty()) {
				FIGHTS.put(key(dungeon, room), room.type() == Type.FINAL ? new BossFight(level, dungeon, room, players) : new DungeonFight(level, dungeon, room, players));
				dungeon.setState(room.index(), Dungeon.FIGHTING);
				DungeonBuilder.door(level, dungeon.origin(), room, room.fromParent().getOpposite(), true);
				data.setDirty();
			}
		}
	}

	private static long key(Dungeon dungeon, Room room) {
		return dungeon.id * 1000L + room.index();
	}

	/** Notes who is inside. Players who logged out inside still count, so the dungeon waits for them. */
	private static void trackPlayers(MinecraftServer server, ServerLevel level, ServerLevel realm, DungeonData data, Dungeon dungeon) {
		boolean wasEmpty = dungeon.players.isEmpty();
		boolean changed = false;
		for (ServerPlayer player : level.players()) {
			if (data.at(player.blockPosition()).orElse(null) == dungeon) {
				if (dungeon.players.add(player.getUUID())) {
					DungeonRun.enter(player, dungeon);
					DungeonTraps.forget(player.getUUID());
					changed = true;
				}
			}
		}
		for (UUID id : List.copyOf(dungeon.players)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null && (player.level() != level || data.at(player.blockPosition()).orElse(null) != dungeon)) {
				dungeon.players.remove(id);
				DungeonRun.hideBar(id);
				changed = true;
			}
		}
		if (changed) {
			data.setDirty();
			if (!wasEmpty && dungeon.players.isEmpty()) {
				dungeon.emptySince = now(server);
				// Companions of someone who fell do not stay behind among the monsters.
				for (Mob c : Allies.in(level, ally -> data.at(ally.blockPosition()).orElse(null) == dungeon)) {
					toAltar(realm, dungeon, c);
				}
			}
		}
	}

	/** Companions and lost items go to the altar, and everything else disappears. */
	static void takeOut(MinecraftServer server, Dungeon dungeon, Entity entity) {
		ServerLevel realm = server.getLevel(dungeon.realm());
		if (realm != null && (Allies.is(entity) || entity instanceof ItemEntity)) {
			toAltar(realm, dungeon, entity);
		} else {
			entity.discard();
		}
	}

	private static void toAltar(ServerLevel realm, Dungeon dungeon, Entity entity) {
		if (entity instanceof Mob c) {
			c.stopRiding();
			c.getNavigation().stop();
			c.setTarget(null);
		}
		entity.teleport(new TeleportTransition(realm, Vec3.atBottomCenterOf(DungeonAltars.arrival(dungeon.altar, dungeon.facing)), Vec3.ZERO,
				entity.getYRot(), 0.0f, TeleportTransition.DO_NOTHING));
	}

	// ---------------------------------------------------------------- fights

	private static void fight(ServerLevel level, DungeonData data, Dungeon dungeon, Room room) {
		DungeonFight fight = FIGHTS.get(key(dungeon, room));
		switch (fight.tick()) {
			case RUNNING -> {}
			case ABANDONED -> reset(level, data, dungeon, room);
			case WON -> win(level, data, dungeon, room);
		}
	}

	/** The room waits for players again, with its way in open. */
	private static void reset(ServerLevel level, DungeonData data, Dungeon dungeon, Room room) {
		DungeonFight fight = FIGHTS.remove(key(dungeon, room));
		if (fight != null) {
			fight.stop();
		} else if (room.type() == Type.FINAL) {
			BossHazards.repair(level, dungeon, room);
			Breach.repair(level, dungeon, room);
		} else {
			Tide.drain(level, dungeon, room);
		}
		dungeon.setState(room.index(), Dungeon.WAITING);
		DungeonBuilder.door(level, dungeon.origin(), room, room.fromParent().getOpposite(), false);
		data.setDirty();
	}

	/** The riddle of that room is solved: the ways onward open. */
	private static void solved(ServerLevel level, DungeonData data, Dungeon dungeon, Room room) {
		dungeon.setState(room.index(), Dungeon.CLEARED);
		data.setDirty();
		for (Room child : dungeon.layout().childrenOf(room)) {
			DungeonBuilder.door(level, dungeon.origin(), room, child.fromParent(), false);
		}
		AABB inside = room.inside(dungeon.origin());
		for (ServerPlayer player : level.getPlayers(p -> inside.contains(p.position()))) {
			player.giveExperiencePoints(15 + room.depth() * 5);
			level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.2f);
			player.sendSystemMessage(Component.translatable("riddle.delversrealm.solved").withStyle(ChatFormatting.AQUA), true);
		}
	}

	private static void win(ServerLevel level, DungeonData data, Dungeon dungeon, Room room) {
		FIGHTS.remove(key(dungeon, room)).stop();
		dungeon.setState(room.index(), Dungeon.CLEARED);
		data.setDirty();
		DungeonLayout layout = dungeon.layout();
		BlockPos origin = dungeon.origin();
		DungeonBuilder.door(level, origin, room, room.fromParent().getOpposite(), false);
		for (Room child : layout.childrenOf(room)) {
			DungeonBuilder.door(level, origin, room, child.fromParent(), false);
		}
		boolean last = room.type() == Type.FINAL;
		AABB inside = room.inside(origin);
		List<ServerPlayer> players = level.getPlayers(p -> inside.contains(p.position()));
		if (last) {
			dungeon.completed = true;
			Allies.dungeonCleared(level, players);
			DungeonBuilder.reward(level, layout, origin, Math.max(1, players.size()));
			if (dungeon.castle && !players.isEmpty()) {
				Component names = ComponentUtils.formatList(players, Component.literal(", "), ServerPlayer::getDisplayName);
				level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("dungeon.delversrealm.king_defeated", names).withStyle(ChatFormatting.GOLD), false);
			}
		}
		for (ServerPlayer player : players) {
			player.giveExperiencePoints(last ? dungeon.castle ? 1500 : 300 : 15 + room.depth() * 5);
			level.playSound(null, player.blockPosition(), last ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.0f);
			if (last) {
				if (player.isAlive() && !player.isSpectator()) {
					DungeonRecord.win(player, layout.theme);
					if (layout.infusion != null) {
						InfusedKey.conquer(player, layout.theme);
					}
				}
				String title = dungeon.castle ? "dungeon.delversrealm.castle_completed" : "dungeon.delversrealm.completed";
				ModDimensions.showTitle(player, Component.translatable(title).withStyle(ChatFormatting.GOLD),
						Component.translatable(title + ".subtitle").withStyle(ChatFormatting.YELLOW));
			} else {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.cleared").withStyle(ChatFormatting.AQUA), true);
			}
		}
	}

	// ---------------------------------------------------------------- closing

	public static void startClosing(ServerLevel realm, DungeonData data, Dungeon dungeon) {
		for (Room room : dungeon.layout().rooms) {
			DungeonFight fight = FIGHTS.remove(key(dungeon, room));
			if (fight != null) {
				fight.stop();
			}
		}
		Riddles.close(dungeon);
		dungeon.phase = Phase.CLOSING;
		dungeon.progress = dungeon.layout().rooms.size();
		closingWait = 0;
		DungeonAltars.setOpen(realm, dungeon.altar, dungeon.facing, false);
		realm.playSound(null, dungeon.altar, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0f, 0.8f);
		data.setDirty();
	}

	/** Takes down one room at a time: companions and lost items go to the altar, everything else disappears. */
	private static void close(MinecraftServer server, ServerLevel level, DungeonData data, Dungeon dungeon) {
		if (data.dungeons().stream().filter(d -> d.phase == Phase.CLOSING).findFirst().orElse(null) != dungeon) {
			return; // one dungeon after the other
		}
		if (dungeon.progress <= 0) {
			if (!SealedThrone.clear(level, dungeon)) {
				return;
			}
			data.dungeons.remove(dungeon);
			data.setDirty();
			return;
		}
		Room room = dungeon.layout().rooms.get(dungeon.progress - 1);
		BlockPos centre = dungeon.origin().offset(room.floor());
		int half = DungeonLayout.CELL / 2;
		List<ChunkPos> chunks = ChunkPos.rangeClosed(ChunkPos.containing(centre.offset(-half, 0, -half)), ChunkPos.containing(centre.offset(half, 0, half))).toList();
		if (closingWait == 0) {
			chunks.forEach(c -> level.setChunkForced(c.x(), c.z(), true));
		}
		boolean loaded = chunks.stream().allMatch(c -> level.areEntitiesLoaded(c.pack()));
		if (!loaded && closingWait++ < 200) {
			return;
		}
		if (loaded && closingWait == 0) {
			closingWait = 1; // give entities one tick to arrive
			return;
		}
		AABB area = new AABB(centre).inflate(half + 1, 40.0, half + 1);
		for (Entity e : level.getEntities((Entity) null, area, e -> !(e instanceof ServerPlayer))) {
			takeOut(server, dungeon, e);
		}
		DungeonBuilder.clear(level, dungeon.origin(), room);
		chunks.forEach(c -> level.setChunkForced(c.x(), c.z(), false));
		closingWait = 0;
		dungeon.progress--;
		data.setDirty();
	}
}
