package com.delversrealm.dungeon;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A running fight in one sealed room: waves of monsters until all are beaten or no player is left inside. */
public final class DungeonFight {
	/** Marks every monster that belongs to a fight. */
	public static final String TAG = "delversrealm.dungeon";
	private static final int MAX_MOBS = 14;
	/** How often {@link #tick} is called. */
	static final int INTERVAL = 5;

	final Dungeon dungeon;
	final Room room;
	private final ServerLevel level;
	private final AABB inside;
	private final int waves;
	private final ServerBossEvent bar;
	private int wave;
	private int waveSize;
	/** Ticks until the next wave appears, -1 while one is being fought. */
	private int delay = 40;
	private int absent;

	enum Result { RUNNING, WON, ABANDONED }

	DungeonFight(ServerLevel level, Dungeon dungeon, Room room, List<ServerPlayer> players) {
		this.level = level;
		this.dungeon = dungeon;
		this.room = room;
		this.inside = room.inside(dungeon.origin());
		this.waves = room.type() == Type.FINAL ? 3 : room.depth() <= 2 ? 1 : 2;
		this.bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("dungeon.delversrealm.sealed"),
				BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
		bar.setProgress(1.0f);
		pullInside(players);
		for (ServerPlayer player : players) {
			level.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.6f);
		}
	}

	/** Players standing in the doorway and companions left behind are brought in before the room is sealed. */
	private void pullInside(List<ServerPlayer> players) {
		BlockPos centre = dungeon.origin().offset(room.floor());
		Vec3 doorstep = Vec3.atBottomCenterOf(centre.relative(room.fromParent(), 1 - room.reach(room.fromParent())));
		for (Entity e : level.getEntities((Entity) null, inside.inflate(24.0), e -> !e.isSpectator() && !inside.contains(e.position()))) {
			boolean follows = e instanceof CompanionEntity c && c.getMode() != CompanionMode.STAY && players.stream().anyMatch(c::isOwnedBy);
			boolean inDoorway = e instanceof ServerPlayer && inside.inflate(2.0, 0.0, 2.0).intersects(e.getBoundingBox());
			if (follows || inDoorway) {
				e.stopRiding();
				e.teleportTo(doorstep.x, doorstep.y, doorstep.z);
			}
		}
	}

	private List<ServerPlayer> players() {
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && inside.contains(p.position()));
	}

	private List<Mob> monsters() {
		return level.getEntitiesOfClass(Mob.class, inside.inflate(3.0), m -> m.isAlive() && m.entityTags().contains(TAG));
	}

	Result tick() {
		List<ServerPlayer> players = players();
		for (ServerPlayer shown : List.copyOf(bar.getPlayers())) {
			if (!players.contains(shown)) {
				bar.removePlayer(shown);
			}
		}
		players.forEach(bar::addPlayer);
		if (players.isEmpty()) {
			absent += INTERVAL;
			return absent >= 40 ? Result.ABANDONED : Result.RUNNING;
		}
		absent = 0;
		if (delay >= 0) {
			delay -= INTERVAL;
			if (delay < 0) {
				spawnWave(players);
			}
			return Result.RUNNING;
		}
		List<Mob> monsters = monsters();
		bar.setName(Component.translatable("dungeon.delversrealm.wave", wave, waves, monsters.size()));
		bar.setProgress(Math.clamp((float) monsters.size() / Math.max(1, waveSize), 0.0f, 1.0f));
		if (!monsters.isEmpty()) {
			for (Mob mob : monsters) {
				if (mob.getTarget() == null) {
					mob.setTarget(players.get(level.getRandom().nextInt(players.size())));
				}
			}
			return Result.RUNNING;
		}
		if (wave >= waves) {
			return Result.WON;
		}
		delay = 40;
		return Result.RUNNING;
	}

	/** Ends the fight: no bar, no monsters. */
	void stop() {
		bar.removeAllPlayers();
		monsters().forEach(Entity::discard);
	}

	// ---------------------------------------------------------------- monsters

	private record Kind(EntityType<? extends Mob> type, int weight, int minDepth) {}

	private static List<Kind> kinds(DungeonTheme theme) {
		return switch (theme) {
			case RUINS -> List.of(new Kind(EntityType.ZOMBIE, 5, 0), new Kind(EntityType.SKELETON, 4, 0), new Kind(EntityType.SPIDER, 3, 0),
					new Kind(EntityType.BOGGED, 2, 2), new Kind(EntityType.VINDICATOR, 1, 4));
			case CRYSTAL -> List.of(new Kind(EntityType.ZOMBIE, 4, 0), new Kind(EntityType.STRAY, 4, 0), new Kind(EntityType.CAVE_SPIDER, 3, 0),
					new Kind(EntityType.WITCH, 1, 3));
			case EMBER -> List.of(new Kind(EntityType.HUSK, 5, 0), new Kind(EntityType.SKELETON, 3, 0), new Kind(EntityType.BLAZE, 2, 2),
					new Kind(EntityType.WITHER_SKELETON, 2, 3));
		};
	}

	private static EntityType<? extends Mob> guardian(DungeonTheme theme) {
		return switch (theme) {
			case RUINS -> EntityType.VINDICATOR;
			case CRYSTAL -> EntityType.STRAY;
			case EMBER -> EntityType.WITHER_SKELETON;
		};
	}

	private void spawnWave(List<ServerPlayer> players) {
		wave++;
		RandomSource random = level.getRandom();
		int companions = level.getEntitiesOfClass(CompanionEntity.class, inside, Entity::isAlive).size();
		int count = Math.min(MAX_MOBS, 3 + room.depth() / 2 + (players.size() - 1) * 2 + companions / 2);
		List<Kind> kinds = kinds(dungeon.layout().theme).stream().filter(k -> k.minDepth() <= room.depth()).toList();
		int total = kinds.stream().mapToInt(Kind::weight).sum();
		boolean last = room.type() == Type.FINAL && wave == waves;
		if (last) {
			count = Math.max(2, count / 2);
			spawnGuardian(players);
		}
		for (int i = 0; i < count; i++) {
			int pick = random.nextInt(total);
			for (Kind kind : kinds) {
				pick -= kind.weight();
				if (pick < 0) {
					spawn(kind.type(), players);
					break;
				}
			}
		}
		waveSize = monsters().size();
		for (ServerPlayer player : players) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.wave_start", wave, waves).withStyle(ChatFormatting.RED), true);
			level.playSound(null, player.blockPosition(), last ? SoundEvents.WITHER_SPAWN : SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, last ? 0.4f : 0.8f, 0.8f);
		}
	}

	private void spawnGuardian(List<ServerPlayer> players) {
		Mob mob = spawn(guardian(dungeon.layout().theme), players);
		if (mob == null) {
			return;
		}
		mob.setCustomName(Component.translatable("dungeon.delversrealm.guardian." + dungeon.layout().theme.id).withStyle(ChatFormatting.RED));
		mob.setCustomNameVisible(true);
		set(mob, Attributes.SCALE, 1.4);
		set(mob, Attributes.MAX_HEALTH, 80.0 + 30.0 * (players.size() - 1));
		set(mob, Attributes.KNOCKBACK_RESISTANCE, 0.7);
		scale(mob, Attributes.ATTACK_DAMAGE, 1.4);
		mob.setHealth(mob.getMaxHealth());
	}

	private Mob spawn(EntityType<? extends Mob> type, List<ServerPlayer> players) {
		Vec3 spot = spot(type, players);
		Mob mob = type.create(level, EntitySpawnReason.TRIGGERED);
		if (spot == null || mob == null) {
			return null;
		}
		mob.snapTo(spot.x, spot.y, spot.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.TRIGGERED, null);
		scale(mob, Attributes.MAX_HEALTH, 1.0 + 0.08 * room.depth());
		scale(mob, Attributes.ATTACK_DAMAGE, 1.0 + 0.06 * room.depth());
		set(mob, Attributes.FOLLOW_RANGE, 40.0);
		mob.setHealth(mob.getMaxHealth());
		// Riders and mounts that came with it belong to the fight too.
		mob.getRootVehicle().getSelfAndPassengers().forEach(e -> {
			e.addTag(TAG);
			if (e instanceof Mob m) {
				m.setPersistenceRequired();
			}
		});
		level.addFreshEntityWithPassengers(mob.getRootVehicle());
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 1.0, spot.z, 20, 0.4, 0.8, 0.4, 0.02);
		mob.setTarget(players.get(level.getRandom().nextInt(players.size())));
		return mob;
	}

	private static void set(Mob mob, Holder<Attribute> attribute, double value) {
		var instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	private static void scale(Mob mob, Holder<Attribute> attribute, double factor) {
		var instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(instance.getBaseValue() * factor);
		}
	}

	/** A free place on the floor, away from the players if possible. */
	private Vec3 spot(EntityType<?> type, List<ServerPlayer> players) {
		BlockPos centre = dungeon.origin().offset(room.floor());
		RandomSource random = level.getRandom();
		Vec3 fallback = null;
		for (int i = 0; i < 80; i++) {
			int x = random.nextInt(room.hx() * 2 + 1) - room.hx();
			int z = random.nextInt(room.hz() * 2 + 1) - room.hz();
			BlockPos pos = centre.offset(x, 0, z);
			Vec3 at = Vec3.atBottomCenterOf(pos);
			if (!room.contains(x, z) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
					|| !level.noCollision(type.getSpawnAABB(at.x, at.y, at.z).inflate(0.2, 0.0, 0.2))) {
				continue;
			}
			if (players.stream().allMatch(p -> p.position().distanceTo(at) >= 6.0)) {
				return at;
			}
			fallback = at;
		}
		return fallback;
	}
}
