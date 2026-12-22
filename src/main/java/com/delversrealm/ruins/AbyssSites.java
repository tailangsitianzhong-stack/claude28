package com.delversrealm.ruins;

import com.delversrealm.DelversRealm;
import com.delversrealm.world.ModDimensions;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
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
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Where the castles and seal towers of the Abyssal Kingdom stand: every {@link #CELL} x {@link #CELL} blocks have a castle
 * near their middle and a tower towards each corner. This follows from the world seed alone.
 */
public final class AbyssSites {
	/** In chunks. */
	private static final int CELL_CHUNKS = 18;
	public static final int CELL = CELL_CHUNKS * 16;
	public static final int TOWERS = 4;
	/** How far the castle's altar platform lies behind the castle's middle. */
	static final int ALTAR = 8;
	private static final int CANDIDATES = 4;
	/** The plains lie above this; below are the canyons. */
	private static final int PLAINS = 60;

	/** Middles (as longs) of the castles and towers a player has been to. */
	private static final AttachmentType<List<Long>> FOUND = AttachmentRegistry.<List<Long>>builder()
			.persistent(Codec.LONG.listOf()).copyOnDeath().buildAndRegister(DelversRealm.id("abyss_found"));
	/** Middles of the towers whose guards were beaten with that player there. */
	private static final AttachmentType<List<Long>> BEATEN = AttachmentRegistry.<List<Long>>builder()
			.persistent(Codec.LONG.listOf()).copyOnDeath().buildAndRegister(DelversRealm.id("abyss_towers_beaten"));

	/** The sites of a cell, the castle first. Asking for the height of the terrain is not cheap. */
	private static final Map<Long, List<Site>> CELLS = new ConcurrentHashMap<>();

	/** {@code centre} is the block above the ground in the middle; the entrance is on the side of {@code facing}. */
	public record Site(boolean castle, BlockPos centre, Direction facing) {
		/** Centre of the castle's altar platform. */
		public BlockPos altar() {
			return centre.relative(facing, -ALTAR);
		}

		int radius() {
			return castle ? 23 : 15;
		}

		public Component title() {
			return Component.translatable(castle ? "ruin.delversrealm.abyss_castle" : "ruin.delversrealm.seal_tower");
		}
	}

	private AbyssSites() {}

	public static void init() {
		Registry.register(BuiltInRegistries.FEATURE, DelversRealm.id("abyss_site"), new AbyssSiteFeature(NoneFeatureConfiguration.CODEC));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> CELLS.clear());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CELLS.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel kingdom = server.getTickCount() % 20 == 5 ? server.getLevel(ModDimensions.ABYSSAL_KINGDOM) : null;
			if (kingdom != null) {
				kingdom.players().forEach(player -> visit(kingdom, player));
			}
		});
	}

	// ---------------------------------------------------------------- places

	/** The castle and the towers of the cell with the given block column. */
	public static List<Site> around(ServerLevel level, int blockX, int blockZ) {
		int cellX = Math.floorDiv(blockX, CELL);
		int cellZ = Math.floorDiv(blockZ, CELL);
		long key = ChunkPos.pack(cellX, cellZ);
		List<Site> known = CELLS.get(key);
		if (known == null) {
			known = plan(level, cellX, cellZ);
			CELLS.put(key, known);
		}
		return known;
	}

	public static Site castle(ServerLevel level, int blockX, int blockZ) {
		return around(level, blockX, blockZ).get(0);
	}

	/** Whether a castle or tower stands (or will stand) here, so that nothing else may grow. */
	public static boolean isBuilt(ServerLevel level, BlockPos pos) {
		return around(level, pos.getX(), pos.getZ()).stream().anyMatch(s ->
				Math.max(Math.abs(s.centre().getX() - pos.getX()), Math.abs(s.centre().getZ() - pos.getZ())) <= s.radius() + 8);
	}

	/** The given place, or one beside the castle or tower that stands there. */
	public static BlockPos beside(ServerLevel level, BlockPos pos) {
		for (Site site : around(level, pos.getX(), pos.getZ())) {
			double distance = GreatRuins.horizontal(site.centre(), pos);
			int wanted = site.radius() + 24;
			if (distance < wanted) {
				double x = distance < 1.0 ? 1.0 : (pos.getX() - site.centre().getX()) / distance;
				double z = distance < 1.0 ? 0.0 : (pos.getZ() - site.centre().getZ()) / distance;
				return new BlockPos((int) Math.round(site.centre().getX() + x * wanted), pos.getY(), (int) Math.round(site.centre().getZ() + z * wanted));
			}
		}
		return pos;
	}

	/** The nearest tower of this cell that the player has not beaten yet, or simply the nearest when all are. */
	public static Site nextTower(ServerLevel level, ServerPlayer player) {
		List<Long> beaten = player.getAttachedOrElse(BEATEN, List.of());
		return around(level, player.getBlockX(), player.getBlockZ()).stream().filter(s -> !s.castle())
				.min(Comparator.<Site>comparingInt(s -> beaten.contains(s.centre().asLong()) ? 1 : 0)
						.thenComparingDouble(s -> GreatRuins.horizontal(s.centre(), player.blockPosition()))).orElseThrow();
	}

	private static List<Site> plan(ServerLevel level, int cellX, int cellZ) {
		Random random = new Random(level.getSeed() ^ cellX * 341873128712L ^ cellZ * 132897987541L ^ 0xAB155L);
		random.nextInt(); // the first value of similar seeds is similar
		List<Site> sites = new ArrayList<>();
		sites.add(place(level, random, true, cellX * CELL_CHUNKS + 7, cellZ * CELL_CHUNKS + 7));
		for (int i = 0; i < TOWERS; i++) {
			sites.add(place(level, random, false, cellX * CELL_CHUNKS + (i % 2 == 0 ? 1 : 13), cellZ * CELL_CHUNKS + (i / 2 == 0 ? 1 : 13)));
		}
		return List.copyOf(sites);
	}

	/** The flattest of a few spots in the 4 x 4 chunks from the given one on. */
	private static Site place(ServerLevel level, Random random, boolean castle, int chunkX, int chunkZ) {
		int reach = castle ? 18 : 9;
		int sea = level.getSeaLevel();
		BlockPos best = null;
		int bestScore = Integer.MAX_VALUE;
		List<Integer> spots = new ArrayList<>(IntStream.range(0, 16).boxed().toList());
		Collections.shuffle(spots, random);
		int left = castle ? CANDIDATES * 2 : CANDIDATES;
		for (int i = 0; i < spots.size() && left > 0; i++) {
			int x = (chunkX + spots.get(i) % 4) * 16 + 8;
			int z = (chunkZ + spots.get(i) / 4) * 16 + 8;
			int middle = GreatRuins.height(level, x, z);
			if (middle < PLAINS && (best != null || i < spots.size() - 1)) {
				continue; // a canyon; only when there is nothing else
			}
			left--;
			int lowest = middle;
			int highest = middle;
			for (int corner = 0; corner < 4; corner++) {
				int y = GreatRuins.height(level, x + (corner % 2 == 0 ? -reach : reach), z + (corner / 2 == 0 ? -reach : reach));
				lowest = Math.min(lowest, y);
				highest = Math.max(highest, y);
			}
			int score = highest - lowest + 2 * Math.max(0, PLAINS + 2 - lowest);
			if (score < bestScore) {
				bestScore = score;
				// On a slope, rather a little higher than buried.
				best = new BlockPos(x, Math.max(Math.max(middle, highest - 3), sea + 1), z);
			}
			if (score <= 3) {
				break;
			}
		}
		Direction facing = Direction.SOUTH;
		int smallest = Integer.MAX_VALUE;
		int outside = castle ? 25 : 15;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int difference = Math.abs(GreatRuins.height(level, best.getX() + d.getStepX() * outside, best.getZ() + d.getStepZ() * outside) - best.getY() + 1);
			if (difference < smallest) {
				smallest = difference;
				facing = d;
			}
		}
		return new Site(castle, best, facing);
	}

	// ---------------------------------------------------------------- visitors

	private static void visit(ServerLevel level, ServerPlayer player) {
		if (player.isSpectator()) {
			return;
		}
		for (Site site : around(level, player.getBlockX(), player.getBlockZ())) {
			if (GreatRuins.horizontal(site.centre(), player.blockPosition()) > site.radius() + 3) {
				continue;
			}
			if (note(player, FOUND, site)) {
				ModDimensions.showTitle(player, site.title().copy().withStyle(site.castle() ? ChatFormatting.AQUA : ChatFormatting.GOLD),
						Component.translatable(site.castle() ? "ruin.delversrealm.abyss_castle.found" : "ruin.delversrealm.seal_tower.found").withStyle(ChatFormatting.GRAY));
			}
			// The guards' spawner stands in the middle of every tower.
			if (!site.castle() && level.getBlockState(site.centre()).getOptionalValue(BlockStateProperties.TRIAL_SPAWNER_STATE).filter(s ->
					s == TrialSpawnerState.WAITING_FOR_REWARD_EJECTION || s == TrialSpawnerState.EJECTING_REWARD || s == TrialSpawnerState.COOLDOWN).isPresent()) {
				note(player, BEATEN, site);
			}
		}
	}

	private static boolean note(ServerPlayer player, AttachmentType<List<Long>> list, Site site) {
		List<Long> known = player.getAttachedOrElse(list, List.of());
		if (known.contains(site.centre().asLong())) {
			return false;
		}
		List<Long> all = new ArrayList<>(known);
		all.add(site.centre().asLong());
		player.setAttached(list, List.copyOf(all));
		return true;
	}
}
