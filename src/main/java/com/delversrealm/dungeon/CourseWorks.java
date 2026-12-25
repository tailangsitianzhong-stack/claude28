package com.delversrealm.dungeon;

import com.delversrealm.block.CourseBlock;
import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.CourseWork.Kind;
import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.CogMoth;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.TombScarab;
import com.delversrealm.item.ArmorEffects;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Keeps the works of the courses going where there are players: stones that come and go, and what strikes whoever is in its way. */
final class CourseWorks {
	private record Key(int dungeon, int room) {}

	/** One room near players. Nothing of it is saved: it starts again whenever somebody comes. */
	private static final class Live {
		final BlockPos centre;
		final Course course;
		final List<Entity> shown = new ArrayList<>();
		/** When a stone that crumbles was stepped on, by its number in the way. */
		final Map<Integer, Long> stepped = new HashMap<>();
		boolean lit;
		long seen;

		Live(BlockPos centre, Course course) {
			this.centre = centre;
			this.course = course;
		}
	}

	private static final Map<Key, Live> LIVE = new HashMap<>();
	/** When a player was struck last: a work strikes once, not every tick. */
	private static final Map<UUID, Long> STRUCK = new HashMap<>();
	private static final int STRIKES_AGAIN = 12;

	private CourseWorks() {}

	static void forget() {
		LIVE.clear();
		STRUCK.clear();
	}

	/** Called every tick for each room next to which, or in which, there are players. */
	static void tick(ServerLevel level, Dungeon dungeon, Room room, boolean lit) {
		if (room.type() != Type.COURSE) {
			return;
		}
		BlockPos centre = dungeon.origin().offset(room.floor());
		long time = level.getGameTime();
		Live live = LIVE.computeIfAbsent(new Key(dungeon.id, room.index()), k -> new Live(centre, Course.of(dungeon.layout(), room)));
		live.seen = time;
		live.lit |= lit;
		show(level, dungeon, room, live);
		List<ServerPlayer> players = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && room.inside(dungeon.origin()).inflate(0.0, room.pit(), 0.0).contains(p.position()));
		pests(level, dungeon, room, live, players);
		List<Stone> way = live.course.way();
		for (CourseWork work : live.course.works) {
			switch (work.kind()) {
				case BLINK, BRIDGE -> comeAndGo(level, live, way.get(work.at()), work, time);
				case CRUMBLE -> crumble(level, live, way.get(work.at()), work.at(), time, players);
				case PAD, DRAFT -> {
				}
				default -> {
					sounds(level, live, work, time);
					players.forEach(p -> strike(level, live, work, time, p));
				}
			}
		}
	}

	/**
	 * Over the harder chasms something waits, once: moths in the clock tower, beetles on the stones of the trial corridor,
	 * strayfires in the mist.
	 * Whoever has brought them down is rid of them.
	 */
	private static void pests(ServerLevel level, Dungeon dungeon, Room room, Live live, List<ServerPlayer> players) {
		DungeonLayout layout = dungeon.layout();
		if (players.isEmpty() || dungeon.cleared(room.index())) {
			return;
		}
		dungeon.setState(room.index(), Dungeon.CLEARED);
		DungeonData.get(level.getServer()).setDirty();
		if (layout.theme == DungeonTheme.TOMB) {
			scarabs(level, dungeon, live, layout.tier(room) - 1);
			return;
		}
		AABB home = room.inside(dungeon.origin());
		for (int i = 1; i < layout.tier(room); i++) {
			CogMoth moth = (layout.theme == DungeonTheme.MIST ? ModEnemies.STRAYFIRE : ModEnemies.COG_MOTH).create(level, EntitySpawnReason.TRIGGERED);
			moth.snapTo(home.getCenter().x + i * 3.0 - 4.5, home.maxY - 5.0, home.getCenter().z, 0.0f, 0.0f);
			moth.setHome(home);
			release(level, dungeon, moth);
		}
	}

	/** On the widest stones without a work of their own; where those run out, side by side on the ledge one is heading for. */
	private static void scarabs(ServerLevel level, Dungeon dungeon, Live live, int count) {
		List<Stone> way = live.course.way();
		List<Stone> free = new ArrayList<>();
		for (int i = 1; i < way.size() - 1; i++) {
			int at = i;
			if (live.course.works.stream().noneMatch(w -> w.at() == at)) {
				free.add(way.get(i));
			}
		}
		free.sort(Comparator.comparingInt((Stone s) -> s.wx() * s.wz()).reversed());
		for (int k = 0; k < count; k++) {
			Stone stone = k < free.size() ? free.get(k) : live.course.exit;
			// how far along the stone, the same both ways
			double share = k < free.size() ? 0.5 : (k - free.size() + 1.0) / (count - free.size() + 1.0);
			TombScarab scarab = ModEnemies.TOMB_SCARAB.create(level, EntitySpawnReason.TRIGGERED);
			BlockPos corner = live.centre.offset(stone.x(), stone.y(), stone.z());
			scarab.snapTo(corner.getX() + stone.wx() * (stone.wx() >= stone.wz() ? share : 0.5), corner.getY(),
					corner.getZ() + stone.wz() * (stone.wx() >= stone.wz() ? 0.5 : share), 0.0f, 0.0f);
			scarab.setHome(new AABB(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + stone.wx(), corner.getY() + 1, corner.getZ() + stone.wz()));
			release(level, dungeon, scarab);
		}
	}

	private static void release(ServerLevel level, Dungeon dungeon, Mob mob) {
		DungeonFight.scale(mob, Attributes.ATTACK_DAMAGE, dungeon.layout().force());
		if (mob instanceof DungeonMonster own && dungeon.layout().sunlit) {
			own.setSunlit();
		}
		mob.setPersistenceRequired();
		mob.addTag(DungeonFight.TAG);
		level.addFreshEntity(mob);
	}

	/** Takes away what belongs to rooms that nobody is near any more. */
	static void tidy(ServerLevel level) {
		long time = level.getGameTime();
		LIVE.values().removeIf(live -> {
			if (time - live.seen < 20) {
				return false;
			}
			live.shown.forEach(Entity::discard);
			live.stepped.keySet().forEach(at -> set(level, live, live.course.way().get(at), CourseWork.SOLID));
			return true;
		});
		STRUCK.values().removeIf(at -> time - at > 100);
	}

	private static void show(ServerLevel level, Dungeon dungeon, Room room, Live live) {
		if (live.shown.isEmpty() || live.shown.stream().anyMatch(Entity::isRemoved)) {
			live.shown.forEach(Entity::discard);
			live.shown.clear();
			for (CourseWork work : live.course.works) {
				if (work.moves()) {
					live.shown.add(CourseDevice.put(level, live.centre, work, dungeon.layout().theme.accent.get().defaultBlockState()));
				}
			}
			if (dungeon.layout().isCheckpoint(room)) {
				for (BlockPos pos : DungeonBuilder.steles(dungeon.origin(), room)) {
					live.shown.add(WaypointStele.put(level, pos, room.fromParent(), live.lit));
				}
			}
		}
		for (Entity e : live.shown) {
			if (e instanceof WaypointStele stele && stele.isLit() != live.lit) {
				stele.setLit(live.lit);
			}
		}
	}

	// ---------------------------------------------------------------- stones

	private static BlockPos pos(Live live, int x, int z, int y) {
		return live.centre.offset(x, y - 1, z);
	}

	private static boolean set(ServerLevel level, BlockPos pos, int phase) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.COURSE_STONE) || state.getValue(CourseBlock.Stone.PHASE) == phase) {
			return false;
		}
		level.setBlock(pos, state.setValue(CourseBlock.Stone.PHASE, phase), Block.UPDATE_CLIENTS);
		return true;
	}

	private static boolean set(ServerLevel level, Live live, Stone stone, int phase) {
		boolean changed = false;
		for (int x = stone.x(); x < stone.x() + stone.wx(); x++) {
			for (int z = stone.z(); z < stone.z() + stone.wz(); z++) {
				changed |= set(level, pos(live, x, z, stone.y()), phase);
			}
		}
		return changed;
	}

	private static void comeAndGo(ServerLevel level, Live live, Stone stone, CourseWork work, long time) {
		boolean bridge = work.kind() == Kind.BRIDGE;
		for (int x = stone.x(); x < stone.x() + stone.wx(); x++) {
			for (int z = stone.z(); z < stone.z() + stone.wz(); z++) {
				int tile = bridge ? work.tile(stone, x, z) : 0;
				int phase = work.phase(tile, time);
				BlockPos pos = pos(live, x, z, stone.y());
				if (set(level, pos, phase) && (bridge ? tile % 3 == 0 : x == stone.x() && z == stone.z())) {
					if (phase == CourseWork.SOLID) {
						sound(level, pos.getCenter(), bridge ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.PISTON_EXTEND, 0.5f, bridge ? 1.2f : 1.7f);
					} else if (phase == CourseWork.FADING) {
						sound(level, pos.getCenter(), bridge ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.COPPER_BULB_TURN_OFF, 0.5f, 1.3f);
					}
				}
			}
		}
	}

	/** The whole stone goes when somebody has stood on it for a while, and comes back when nobody is where it was. */
	private static void crumble(ServerLevel level, Live live, Stone stone, int at, long time, List<ServerPlayer> players) {
		AABB top = new AABB(stone.x(), stone.y(), stone.z(), stone.x() + stone.wx(), stone.y() + 0.2, stone.z() + stone.wz()).move(live.centre);
		Long since = live.stepped.get(at);
		if (since == null) {
			set(level, live, stone, CourseWork.SOLID);
			if (players.stream().anyMatch(p -> p.onGround() && p.getBoundingBox().move(0.0, -0.05, 0.0).intersects(top) && p.getY() < top.maxY)) {
				live.stepped.put(at, time);
				set(level, live, stone, CourseWork.FADING);
				sound(level, top.getCenter(), SoundEvents.DECORATED_POT_SHATTER, 0.8f, 0.7f);
			}
			return;
		}
		long passed = time - since;
		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.COURSE_STONE.defaultBlockState().setValue(CourseBlock.Stone.LOOK, 1));
		Vec3 middle = top.getCenter();
		if (passed < CourseWork.CRUMBLES) {
			if (passed % 4 == 0) {
				level.sendParticles(dust, middle.x, stone.y() + live.centre.getY() - 1.0, middle.z, 4, stone.wx() * 0.3, 0.1, stone.wz() * 0.3, 0.0);
			}
		} else if (passed < CourseWork.CRUMBLES + CourseWork.CRUMBLED) {
			if (set(level, live, stone, CourseWork.GONE)) {
				level.sendParticles(dust, middle.x, middle.y - 0.6, middle.z, 30 * stone.wx() * stone.wz(), stone.wx() * 0.25, 0.25, stone.wz() * 0.25, 0.05);
				sound(level, middle, SoundEvents.STONE_BREAK, 1.0f, 0.6f);
			}
		} else if (players.stream().noneMatch(p -> p.getBoundingBox().intersects(top.expandTowards(0.0, -1.2, 0.0)))) {
			live.stepped.remove(at);
			set(level, live, stone, CourseWork.SOLID);
			sound(level, middle, SoundEvents.STONE_PLACE, 0.8f, 0.8f);
		}
	}

	// ---------------------------------------------------------------- what strikes

	private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
	}

	private static Vec3 world(Live live, Vec3 place) {
		return place.add(live.centre.getX(), live.centre.getY(), live.centre.getZ());
	}

	private static void sounds(ServerLevel level, Live live, CourseWork work, long time) {
		switch (work.kind()) {
			case RAM, SPEARS -> {
				Vec3 at = world(live, work.place()).add(0.0, 1.0, 0.0);
				if (work.trembles(time) && !work.trembles(time - 1)) {
					sound(level, at, SoundEvents.TRIPWIRE_CLICK_ON, 0.8f, 0.6f);
				}
				if (work.starts(time)) {
					sound(level, at, work.kind() == Kind.RAM ? SoundEvents.PISTON_EXTEND : SoundEvents.TRIDENT_THROW.value(), 1.0f, work.kind() == Kind.RAM ? 0.5f : 1.3f);
				}
			}
			case PENDULUM -> {
				if (Math.signum(work.angle(time)) != Math.signum(work.angle(time - 1))) {
					sound(level, world(live, work.blade(time)), SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 0.5f);
				}
			}
			default -> {
				Vec3 at = work.boulder(time);
				if (at != null && work.starts(time)) {
					sound(level, world(live, at), SoundEvents.ANVIL_LAND, 0.5f, 0.5f);
				} else if (at != null && time % 5 == 0 && at.y > work.place().y) {
					sound(level, world(live, at), SoundEvents.STONE_STEP, 1.0f, 0.5f);
				}
			}
		}
	}

	private static void strike(ServerLevel level, Live live, CourseWork work, long time, ServerPlayer player) {
		if (player.getAbilities().instabuild) {
			return;
		}
		Vec3 push = work.hits(player.getBoundingBox().move(-live.centre.getX(), -live.centre.getY(), -live.centre.getZ()), time);
		if (push == null || time - STRUCK.getOrDefault(player.getUUID(), -100L) < STRIKES_AGAIN) {
			return;
		}
		STRUCK.put(player.getUUID(), time);
		DungeonTrapBlock.strike(level, player, DungeonTrapBlock.trapDamage(level), work.damage() * ArmorEffects.trapShare(player));
		player.setDeltaMovement(push);
		player.hurtMarked = true;
		sound(level, player.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.8f);
	}
}
