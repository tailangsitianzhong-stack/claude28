package com.delversrealm.radar;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ore radar: spawns glowing block-display markers on nearby ores (outline visible through walls)
 * and removes them after {@link #DURATION_TICKS}.
 */
public final class OreRadar {
	public static final int DURATION_TICKS = 200;
	public static final int MAX_MARKERS = 80;
	public static final String TAG = "delversrealm_radar";
	private static final String SCAN_TAG_PREFIX = "dr_scan_";

	private record Scan(ServerLevel level, int expiresAtTick) {}

	/** Scans that currently own markers, by scan id. Markers of unknown ids (e.g. left over after a crash) are removed. */
	private static final Map<Long, Scan> ACTIVE = new ConcurrentHashMap<>();
	private static final List<Entity> STALE = new ArrayList<>();
	private static long nextId = System.currentTimeMillis();

	private OreRadar() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(OreRadar::onTick);
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Display.BlockDisplay && entity.entityTags().contains(TAG) && !isActive(entity)) {
				synchronized (STALE) {
					STALE.add(entity); // discarded on the next tick, not inside the load callback
				}
			}
		});
	}

	private static boolean isActive(Entity entity) {
		for (String tag : entity.entityTags()) {
			if (tag.startsWith(SCAN_TAG_PREFIX)) {
				try {
					return ACTIVE.containsKey(Long.parseLong(tag.substring(SCAN_TAG_PREFIX.length())));
				} catch (NumberFormatException ignored) {
					return false;
				}
			}
		}
		return false;
	}

	private static void onTick(MinecraftServer server) {
		synchronized (STALE) {
			for (Entity e : STALE) {
				e.discard();
			}
			STALE.clear();
		}
		int now = server.getTickCount();
		Iterator<Map.Entry<Long, Scan>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			if (now >= entry.getValue().expiresAtTick()) {
				removeMarkers(server, entry.getValue().level(), entry.getKey());
				it.remove();
			}
		}
	}

	/** Spawns markers on ores within {@code radius} blocks of the player. Returns the number of markers. */
	public static int scan(ServerPlayer player, int radius) {
		ServerLevel level = player.level();
		BlockPos center = player.blockPosition();
		List<BlockPos> ores = new ArrayList<>();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -radius; x <= radius; x++) {
			for (int y = -radius; y <= radius; y++) {
				for (int z = -radius; z <= radius; z++) {
					pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
					if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
						continue;
					}
					if (level.getBlockState(pos).is(ConventionalBlockTags.ORES)) {
						ores.add(pos.immutable());
					}
				}
			}
		}
		ores.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
		if (ores.size() > MAX_MARKERS) {
			ores = ores.subList(0, MAX_MARKERS);
		}
		if (ores.isEmpty()) {
			return 0;
		}

		MinecraftServer server = level.getServer();
		long id = nextId++;
		ACTIVE.put(id, new Scan(level, server.getTickCount() + DURATION_TICKS));
		CommandSourceStack source = source(server, level);
		for (BlockPos ore : ores) {
			BlockState state = level.getBlockState(ore);
			String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
			server.getCommands().performPrefixedCommand(source, "summon minecraft:block_display "
					+ ore.getX() + " " + ore.getY() + " " + ore.getZ()
					+ " {block_state:{Name:\"" + blockId + "\"},Glowing:1b,brightness:{sky:15,block:15},glow_color_override:" + glowColor(blockId)
					+ ",Tags:[\"" + TAG + "\",\"" + SCAN_TAG_PREFIX + id + "\"],transformation:{left_rotation:[0f,0f,0f,1f],"
					+ "right_rotation:[0f,0f,0f,1f],scale:[1.002f,1.002f,1.002f],translation:[-0.001f,-0.001f,-0.001f]}}");
		}
		level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
		return ores.size();
	}

	private static void removeMarkers(MinecraftServer server, ServerLevel level, long id) {
		server.getCommands().performPrefixedCommand(source(server, level),
				"kill @e[type=minecraft:block_display,tag=" + SCAN_TAG_PREFIX + id + "]");
	}

	private static CommandSourceStack source(MinecraftServer server, ServerLevel level) {
		return server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
	}

	/** Number of currently active scans (used by tests). */
	public static int activeScans() {
		return ACTIVE.size();
	}

	/** Expire all active scans immediately (used by tests). */
	public static void clearAll(MinecraftServer server) {
		for (var entry : new HashMap<>(ACTIVE).entrySet()) {
			removeMarkers(server, entry.getValue().level(), entry.getKey());
		}
		ACTIVE.clear();
	}

	private static int glowColor(String blockId) {
		if (blockId.contains("abyss")) return 0xB36BFF;
		if (blockId.contains("diamond")) return 0x44FFFF;
		if (blockId.contains("emerald")) return 0x00FF55;
		if (blockId.contains("gold")) return 0xFFD700;
		if (blockId.contains("iron")) return 0xD8AF93;
		if (blockId.contains("copper")) return 0xE77C56;
		if (blockId.contains("redstone")) return 0xFF2222;
		if (blockId.contains("lapis")) return 0x3366FF;
		if (blockId.contains("coal")) return 0x888888;
		if (blockId.contains("quartz")) return 0xFFFFFF;
		if (blockId.contains("debris")) return 0xA0522D;
		return 0xFFFFFF;
	}
}
