package com.delversrealm.ruins;

import com.delversrealm.DelversRealm;
import com.delversrealm.world.ModDimensions;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Where the great ruins stand: one in every {@link #CELL} x {@link #CELL} blocks of the Forgotten Ruins, on the flattest of
 * a few spots. This follows from the world seed alone, so a ruin can be pointed to before its chunk exists.
 */
public final class GreatRuins {
	/** In chunks. */
	private static final int CELL_CHUNKS = 6;
	public static final int CELL = CELL_CHUNKS * 16;
	/** No ruin is wider than this from its centre; a feature may only build in the chunks next to its own. */
	static final int RADIUS = 15;
	private static final int CANDIDATES = 4;
	private static final int DISCOVERY_DISTANCE = 20;

	/** Cells (as chunk position longs) whose ruin a player has been to. */
	private static final AttachmentType<List<Long>> DISCOVERED = AttachmentRegistry.<List<Long>>builder()
			.persistent(Codec.LONG.listOf()).copyOnDeath().buildAndRegister(DelversRealm.id("discovered_ruins"));

	/** Cells already looked at in the running world; asking for the height of the terrain is not cheap. */
	private static final Map<Long, Site> SITES = new ConcurrentHashMap<>();

	/** {@code centre} is the block above the ground in the middle of the ruin. */
	public record Site(long cell, BlockPos centre, RuinType type, Direction facing) {}

	private GreatRuins() {}

	public static void init() {
		Registry.register(BuiltInRegistries.FEATURE, DelversRealm.id("great_ruin"), new GreatRuinFeature(NoneFeatureConfiguration.CODEC));
		Registry.register(BuiltInRegistries.FEATURE, DelversRealm.id("ruin_fragment"), new RuinFragmentFeature(NoneFeatureConfiguration.CODEC));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> SITES.clear());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SITES.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel ruins = server.getTickCount() % 20 == 0 ? server.getLevel(ModDimensions.FORGOTTEN_RUINS) : null;
			if (ruins != null) {
				ruins.players().forEach(player -> discover(ruins, player));
			}
		});
	}

	// ---------------------------------------------------------------- sites

	/** The ruin of the cell that contains the given block column. */
	public static Site at(ServerLevel level, int blockX, int blockZ) {
		return site(level, Math.floorDiv(blockX, CELL), Math.floorDiv(blockZ, CELL));
	}

	/** The ruin of a cell, counted in cells. */
	public static Site site(ServerLevel level, int cellX, int cellZ) {
		long key = ChunkPos.pack(cellX, cellZ);
		Site known = SITES.get(key);
		if (known == null) {
			known = choose(level, key, cellX, cellZ);
			SITES.put(key, known);
		}
		return known;
	}

	private static Site choose(ServerLevel level, long key, int cellX, int cellZ) {
		Random random = new Random(level.getSeed() ^ cellX * 341873128712L ^ cellZ * 132897987541L ^ 0x4C057L);
		random.nextInt(); // the first value of similar seeds is similar
		RuinType type = RuinType.values()[random.nextInt(RuinType.values().length)];
		BlockPos best = null;
		int bestScore = Integer.MAX_VALUE;
		for (int i = 0; i < CANDIDATES; i++) {
			// Not in the outermost chunks of the cell, so that ruins never touch.
			int x = (cellX * CELL_CHUNKS + 1 + random.nextInt(CELL_CHUNKS - 2)) * 16 + 8;
			int z = (cellZ * CELL_CHUNKS + 1 + random.nextInt(CELL_CHUNKS - 2)) * 16 + 8;
			int middle = height(level, x, z);
			int lowest = middle;
			int highest = middle;
			for (int corner = 0; corner < 4; corner++) {
				int y = height(level, x + (corner % 2 == 0 ? -11 : 11), z + (corner / 2 == 0 ? -11 : 11));
				lowest = Math.min(lowest, y);
				highest = Math.max(highest, y);
			}
			int sea = level.getSeaLevel();
			int score = highest - lowest + (middle <= sea ? 12 + sea - middle : 0);
			if (score < bestScore) {
				bestScore = score;
				best = new BlockPos(x, Math.max(middle, sea + 1), z);
			}
			if (score <= 3) {
				break;
			}
		}
		// The entrance faces the side where the ground outside is most nearly level with it.
		Direction facing = Direction.SOUTH;
		int smallest = Integer.MAX_VALUE;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int difference = Math.abs(height(level, best.getX() + d.getStepX() * 20, best.getZ() + d.getStepZ() * 20) - best.getY());
			if (difference < smallest) {
				smallest = difference;
				facing = d;
			}
		}
		return new Site(key, best, type, facing);
	}

	/** First free block above the terrain as it is generated, without anything growing or built on it. */
	static int height(ServerLevel level, int x, int z) {
		var source = level.getChunkSource();
		return source.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
	}

	/** The nearest ruin within about 300 blocks; leaves out those {@code explorer} has been to unless it is null. */
	public static Optional<Site> nearest(ServerLevel level, BlockPos from, ServerPlayer explorer) {
		List<Long> known = explorer == null ? List.of() : explorer.getAttachedOrElse(DISCOVERED, List.of());
		int cx = Math.floorDiv(from.getX(), CELL);
		int cz = Math.floorDiv(from.getZ(), CELL);
		Site best = null;
		for (int ring = 0; ring <= 3; ring++) {
			// Whatever stands in this ring or beyond is at least this far away.
			if (best != null && horizontal(best.centre(), from) < (ring - 1) * CELL) {
				break;
			}
			for (int x = -ring; x <= ring; x++) {
				for (int z = -ring; z <= ring; z++) {
					if (Math.max(Math.abs(x), Math.abs(z)) != ring || known.contains(ChunkPos.pack(cx + x, cz + z))) {
						continue;
					}
					Site site = site(level, cx + x, cz + z);
					if (best == null || horizontal(site.centre(), from) < horizontal(best.centre(), from)) {
						best = site;
					}
				}
			}
		}
		return Optional.ofNullable(best);
	}

	public static double horizontal(BlockPos a, BlockPos b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	// ---------------------------------------------------------------- discovery

	private static void discover(ServerLevel level, ServerPlayer player) {
		Site site = at(level, player.getBlockX(), player.getBlockZ());
		List<Long> known = player.getAttachedOrElse(DISCOVERED, List.of());
		if (player.isSpectator() || horizontal(site.centre(), player.blockPosition()) > DISCOVERY_DISTANCE || known.contains(site.cell())) {
			return;
		}
		List<Long> all = new ArrayList<>(known);
		all.add(site.cell());
		player.setAttached(DISCOVERED, List.copyOf(all));
		ModDimensions.showTitle(player, site.type().title().copy().withStyle(ChatFormatting.GOLD), Component.translatable("ruin.delversrealm.found").withStyle(ChatFormatting.GRAY));
	}
}
