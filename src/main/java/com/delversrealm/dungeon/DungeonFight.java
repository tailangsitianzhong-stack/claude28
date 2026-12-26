package com.delversrealm.dungeon;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.enemy.DungeonMonster;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A running fight in one sealed room: waves of monsters until all are beaten or no player is left inside. The last chamber has a {@link BossFight}. */
public class DungeonFight {
	/** Marks every monster that belongs to a fight. */
	public static final String TAG = "delversrealm.dungeon";
	/** What the monsters of one and the same fight have in common. */
	private static final String FIGHT = "delversrealm.fight.";
	static final int MAX_MOBS = 14;
	/** Ticks between two heals of a support monster. */
	private static final int HEAL_EVERY = 60;
	private static final double HEAL_RANGE = 12.0;
	/** How often {@link #tick} is called. */
	static final int INTERVAL = 5;

	final Dungeon dungeon;
	final Room room;
	final ServerLevel level;
	final AABB inside;
	private final int waves;
	/** Held by a guardian, who comes with the last wave. */
	private final boolean guarded;
	final ServerBossEvent bar;
	private final String mark = FIGHT + UUID.randomUUID();
	private int wave;
	private int waveSize;
	/** Ticks until the next wave appears, -1 while one is being fought. */
	int delay = 40;
	private int absent;
	private int rounds;
	/** Null where it does not come. */
	private final Tide tide;

	enum Result { RUNNING, WON, ABANDONED }

	DungeonFight(ServerLevel level, Dungeon dungeon, Room room, List<ServerPlayer> players) {
		this(level, dungeon, room, players, room.depth() <= 2 ? 1 : 2, dungeon.layout().isGuarded(room));
	}

	DungeonFight(ServerLevel level, Dungeon dungeon, Room room, List<ServerPlayer> players, int waves, boolean guarded) {
		this.level = level;
		this.dungeon = dungeon;
		this.room = room;
		this.inside = room.inside(dungeon.origin());
		this.waves = waves;
		this.guarded = guarded;
		this.tide = Tide.comesTo(dungeon.layout(), room) ? new Tide(level, room, dungeon.origin().offset(room.floor())) : null;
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

	List<ServerPlayer> players() {
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && inside.contains(p.position()));
	}

	List<Mob> monsters() {
		return level.getEntitiesOfClass(Mob.class, inside.inflate(3.0), m -> m.isAlive() && m.entityTags().contains(TAG));
	}

	/** Makes {@code helper} one of the monsters that {@code caller} fights together with, if it is in a fight. */
	public static void join(Mob helper, Mob caller) {
		caller.entityTags().stream().filter(tag -> tag.equals(TAG) || tag.startsWith(FIGHT)).toList().forEach(helper::addTag);
	}

	/** Those of an earlier fight, whose chunks were not loaded when it was given up. */
	private void removeStrays() {
		monsters().stream().filter(m -> !m.entityTags().contains(mark)).forEach(Entity::discard);
	}

	Result tick() {
		removeStrays();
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
		if (tide != null) {
			tide.tick(players);
		}
		if (delay >= 0) {
			delay -= INTERVAL;
			if (delay < 0) {
				begin(players);
			}
			return Result.RUNNING;
		}
		List<Mob> monsters = monsters();
		if (++rounds % (HEAL_EVERY / INTERVAL) == 0) {
			monsters.stream().filter(EnemyRole.SUPPORT::isRoleOf).forEach(m -> heal(m, monsters));
		}
		for (Mob mob : monsters) {
			if (mob.getTarget() == null) {
				mob.setTarget(players.get(level.getRandom().nextInt(players.size())));
			}
		}
		return round(players, monsters);
	}

	/** Called every {@link #INTERVAL} ticks while the monsters are there. */
	Result round(List<ServerPlayer> players, List<Mob> monsters) {
		bar.setName(Component.translatable("dungeon.delversrealm.wave", wave, waves, monsters.size()));
		bar.setProgress(Math.clamp((float) monsters.size() / Math.max(1, waveSize), 0.0f, 1.0f));
		if (!monsters.isEmpty()) {
			return Result.RUNNING;
		}
		if (wave >= waves) {
			return Result.WON;
		}
		delay = 40;
		return Result.RUNNING;
	}

	/** A support monster heals the most wounded of the others that it can see. */
	private void heal(Mob healer, List<Mob> monsters) {
		monsters.stream().filter(m -> m != healer && m.getHealth() < m.getMaxHealth() && m.distanceTo(healer) <= HEAL_RANGE && healer.hasLineOfSight(m))
				.min(Comparator.comparingDouble(m -> m.getHealth() / m.getMaxHealth())).ifPresent(hurt -> {
			hurt.heal(4.0f + room.depth());
			healer.swing(InteractionHand.MAIN_HAND);
			Vec3 from = healer.getEyePosition();
			Vec3 way = hurt.getBoundingBox().getCenter().subtract(from);
			for (int i = 0; i <= 8; i++) {
				Vec3 p = from.add(way.scale(i / 8.0));
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			level.playSound(null, healer.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 0.8f, 1.4f);
		});
	}

	/** Ends the fight: no bar, no monsters, nor anything they called themselves. */
	void stop() {
		bar.removeAllPlayers();
		if (tide != null) {
			tide.setDepth(0);
		}
		monsters().forEach(Entity::discard);
		level.getEntitiesOfClass(Mob.class, inside.inflate(3.0), m -> m instanceof Enemy && m.isAlive()).forEach(Entity::discard);
	}

	// ---------------------------------------------------------------- monsters

	int companions() {
		return level.getEntitiesOfClass(CompanionEntity.class, inside, Entity::isAlive).size();
	}

	/** The next wave. */
	void begin(List<ServerPlayer> players) {
		wave++;
		boolean last = guarded && wave == waves;
		summon(players);
		waveSize = monsters().size();
		for (ServerPlayer player : players) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.wave_start", wave, waves).withStyle(ChatFormatting.RED), true);
			level.playSound(null, player.blockPosition(), last ? SoundEvents.WITHER_SPAWN : SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, last ? 0.4f : 0.8f, 0.8f);
		}
	}

	/** Those the wave consists of. */
	void summon(List<ServerPlayer> players) {
		RandomSource random = level.getRandom();
		int count = Math.min(MAX_MOBS, 3 + room.depth() / 2 + (players.size() - 1) * 2 + companions() / 2);
		boolean last = guarded && wave == waves;
		if (last) {
			count = Math.max(2, count / 2);
			spawnGuardian(players);
		}
		// One healer from the second room on, a heavy one from the third, a third of the rest shoots.
		int support = room.depth() >= 2 && random.nextInt(3) > 0 ? 1 : 0;
		int heavy = room.depth() >= 3 && !last ? 1 : 0;
		int ranged = Math.round((count - support - heavy) * 0.35f);
		for (int i = 0; i < count; i++) {
			spawn(i < support ? EnemyRole.SUPPORT : i < support + heavy ? EnemyRole.HEAVY : i < support + heavy + ranged ? EnemyRole.RANGED : EnemyRole.FRONT, players);
		}
	}

	void spawnGuardian(List<ServerPlayer> players) {
		Mob mob = spawn(EnemyRole.GUARDIAN, players);
		if (mob == null) {
			return;
		}
		// A monster made for this keeps its own name and size.
		if (isVanilla(mob)) {
			mob.setCustomName(Component.translatable("dungeon.delversrealm.guardian." + dungeon.layout().theme.id).withStyle(ChatFormatting.RED));
			set(mob, Attributes.SCALE, 1.4);
		}
		mob.setCustomNameVisible(true);
		set(mob, Attributes.MAX_HEALTH, (80.0 + 30.0 * (players.size() - 1)) * dungeon.layout().toughness());
		set(mob, Attributes.KNOCKBACK_RESISTANCE, 0.7);
		scale(mob, Attributes.ATTACK_DAMAGE, 1.4);
		mob.setHealth(mob.getMaxHealth());
	}

	static boolean isVanilla(Mob mob) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft");
	}

	/** One monster for the role, a little stronger the deeper the room lies. */
	Mob spawn(EnemyRole role, List<ServerPlayer> players) {
		EntityType<?> type = role.pick(dungeon.layout().theme, level.getRandom());
		Vec3 spot = spot(type, players, role.distance);
		Mob mob = spot == null ? null : create(type, role, spot);
		if (mob == null) {
			return null;
		}
		DungeonLayout layout = dungeon.layout();
		scale(mob, Attributes.MAX_HEALTH, (1.0 + 0.08 * room.depth()) * layout.toughness());
		scale(mob, Attributes.ATTACK_DAMAGE, (1.0 + 0.06 * room.depth()) * layout.force());
		role.apply(mob);
		add(mob, players);
		return mob;
	}

	/** A monster of this fight that is not in the world yet; null if the type is not a mob. */
	Mob create(EntityType<?> type, EnemyRole role, Vec3 spot) {
		if (!(type.create(level, EntitySpawnReason.TRIGGERED) instanceof Mob mob)) {
			DelversRealm.LOGGER.warn("{} is in {} but is not a mob", BuiltInRegistries.ENTITY_TYPE.getKey(type), role.tag(dungeon.layout().theme).location());
			return null;
		}
		mob.snapTo(spot.x, spot.y, spot.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.TRIGGERED, null);
		mob.addTag(role.entityTag());
		if (mob instanceof DungeonMonster own && dungeon.layout().sunlit) {
			own.setSunlit();
		}
		set(mob, Attributes.FOLLOW_RANGE, 40.0);
		return mob;
	}

	/** Puts it into the world with full health and somebody to attack. */
	void add(Mob mob, List<ServerPlayer> players) {
		mob.setHealth(mob.getMaxHealth());
		// Riders and mounts that came with it belong to the fight too.
		mob.getRootVehicle().getSelfAndPassengers().forEach(e -> {
			e.addTag(TAG);
			e.addTag(mark);
			if (e instanceof Mob m) {
				m.setPersistenceRequired();
			}
		});
		level.addFreshEntityWithPassengers(mob.getRootVehicle());
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + 1.0, mob.getZ(), 20, 0.4, 0.8, 0.4, 0.02);
		mob.setTarget(players.get(level.getRandom().nextInt(players.size())));
	}

	static void set(Mob mob, Holder<Attribute> attribute, double value) {
		var instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(value);
		}
	}

	static void scale(Mob mob, Holder<Attribute> attribute, double factor) {
		var instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.setBaseValue(instance.getBaseValue() * factor);
		}
	}

	/** A free place on the floor, away from the players if possible. */
	Vec3 spot(EntityType<?> type, List<ServerPlayer> players, double distance) {
		RandomSource random = level.getRandom();
		Vec3 fallback = null;
		for (int i = 0; i < 80; i++) {
			Vec3 at = free(type, random.nextInt(room.hx() * 2 + 1) - room.hx(), random.nextInt(room.hz() * 2 + 1) - room.hz());
			if (at == null) {
				continue;
			}
			if (players.stream().allMatch(p -> p.position().distanceTo(at) >= distance)) {
				return at;
			}
			fallback = at;
		}
		// A broad monster has few places to stand: rather than leave it out, look at all of them.
		for (int x = -room.hx(); fallback == null && x <= room.hx(); x++) {
			for (int z = -room.hz(); fallback == null && z <= room.hz(); z++) {
				fallback = free(type, x, z);
			}
		}
		return fallback;
	}

	/** Where a monster of that type can stand at these coordinates of the room, or null. */
	Vec3 free(EntityType<?> type, int x, int z) {
		BlockPos pos = dungeon.origin().offset(room.floor()).offset(x, 0, z);
		Vec3 at = Vec3.atBottomCenterOf(pos);
		return room.contains(x, z) && (level.getBlockState(pos).isAir() || Tide.isTide(level.getBlockState(pos))) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
				&& level.noCollision(type.getSpawnAABB(at.x, at.y, at.z).inflate(0.2, 0.0, 0.2)) ? at : null;
	}
}
