package com.delversrealm.test.client;

import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.player;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.world.ModDimensions;
import com.delversrealm.world.RealmGate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The journey from the Forgotten Ruins to the Abyssal Kingdom, a seal tower, a terrain report and pictures. */
public class AbyssClientTest implements FabricClientGameTest {
	private static final BlockPos CORNER = new BlockPos(8, 200, 8);

	static ServerLevel kingdom(MinecraftServer server) {
		return server.getLevel(ModDimensions.ABYSSAL_KINGDOM);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		boolean journey = CavernsClientTest.enabled("abyss");
		boolean view = CavernsClientTest.enabled("abyss_view");
		if (!journey && !view) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamemode creative @p", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			if (journey) {
				server.runOnServer(AbyssClientTest::report);
				journey(context, world, server);
				tower(context, server);
			}
			if (view) {
				server.runOnServer(AbyssClientTest::sites);
				pictures(context, world, server);
			}
		}
	}

	private static void journey(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runOnServer(s -> {
			ServerLevel ruins = s.getLevel(ModDimensions.FORGOTTEN_RUINS);
			for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-3, -1, -6), CORNER.offset(4, 5, 3))) {
				ruins.setBlockAndUpdate(pos, (pos.getY() < CORNER.getY() ? Blocks.TUFF : Blocks.AIR).defaultBlockState());
			}
			for (int w = -1; w <= 2; w++) {
				for (int h = -1; h <= 3; h++) {
					if (w == -1 || w == 2 || h == -1 || h == 3) {
						ruins.setBlockAndUpdate(CORNER.east(w).above(h), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
					}
				}
			}
			check(RealmGate.ABYSS.canOpenIn(ruins) && RealmGate.ABYSS.open(ruins, CORNER), "the frame opens");
		});
		server.runCommand("execute in delversrealm:forgotten_ruins run tp @p 9 200 4 0 0");
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS && client.screen == null, 1200);
		server.runOnServer(s -> CompanionContracts.recruit(s.getLevel(ModDimensions.FORGOTTEN_RUINS), player(s), CORNER.offset(0, 0, -4).getBottomCenter(), CompanionJob.WARRIOR));
		context.waitTicks(90);
		context.runOnClient(client -> client.options.hideGui = true);
		context.takeScreenshot("abyss_gate");

		server.runCommand("execute in delversrealm:forgotten_ruins run tp @p 9 200 8.5 0 0");
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.ABYSSAL_KINGDOM, 2400);
		context.waitFor(client -> client.screen == null, 1200);
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(15);
		context.takeScreenshot("abyss_arrival_title");
		world.getClientLevel().waitForChunksRender();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel kingdom = kingdom(s);
			System.out.println("[abyss] arrived at " + p.blockPosition());
			check(p.level() == kingdom && kingdom.getBlockState(p.blockPosition()).is(ModBlocks.ABYSS_GATE), "standing in the far gate");
			check(!p.isInWall() && kingdom.canSeeSky(p.blockPosition().above(5)) && !AbyssSites.isBuilt(kingdom, p.blockPosition()), "above ground, beside the castle");
			check(companions(kingdom).size() == 1 && companions(kingdom).get(0).distanceTo(p) < 8, "the companion came along");
			// Coming in at the castle itself leads to a gate beside it.
			for (AbyssSites.Site site : AbyssSites.around(kingdom, 0, 0)) {
				BlockPos beside = AbyssSites.beside(kingdom, site.centre().offset(3, 0, 2));
				check(!AbyssSites.isBuilt(kingdom, beside) && GreatRuins.horizontal(beside, site.centre()) < RealmGate.SEARCH_RADIUS - 8, "a gate at " + beside + " is not in " + site);
			}
		});
		for (String cmd : new String[] {"gamerule spawn_mobs true", "gamerule spawn_monsters false", "gamerule spawn_monsters true"}) {
			server.runCommand(cmd);
		}
		context.waitTicks(200);
		server.runOnServer(s -> {
			Map<String, Integer> mobs = new TreeMap<>();
			for (var mob : kingdom(s).getEntities(EntityTypeTest.forClass(Monster.class), m -> true)) {
				mobs.merge(mob.getType().toShortString(), 1, Integer::sum);
				check(!mob.isOnFire(), "monsters do not burn");
			}
			System.out.println("[abyss] monsters after 10 s " + mobs);
			check(!mobs.isEmpty() && !mobs.containsKey("warden"), "monsters spawn");
		});
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("kill @e[type=!player,type=!delversrealm:companion]");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.ABYSS_KEY));
			ModItems.ABYSS_KEY.use(kingdom(s), p, InteractionHand.MAIN_HAND);
		});
		context.waitTicks(5);
		context.takeScreenshot("abyss_key_points");
	}

	/** Several castles and towers: complete, and can one walk in from outside without breaking or placing anything? */
	private static void sites(MinecraftServer server) {
		ServerLevel level = kingdom(server);
		int cutOff = 0;
		for (int cell = 0; cell < 6; cell++) {
			long start = System.nanoTime();
			List<AbyssSites.Site> all = AbyssSites.around(level, (cell % 3 - 1) * AbyssSites.CELL, (cell / 3) * AbyssSites.CELL);
			long planned = System.nanoTime() - start;
			check(all.size() == 1 + AbyssSites.TOWERS && all.get(0).castle(), "a castle and four towers");
			for (AbyssSites.Site site : all) {
				BlockPos c = site.centre();
				for (int x = -3; x <= 3; x++) {
					for (int z = -3; z <= 3; z++) {
						level.getChunk((c.getX() >> 4) + x, (c.getZ() >> 4) + z);
					}
				}
				int spawners = find(level, site, Blocks.TRIAL_SPAWNER).size();
				int chests = find(level, site, Blocks.CHEST).size();
				check(spawners == (site.castle() ? 2 : 1) && chests == (site.castle() ? 4 : 1), site + " is complete: " + spawners + " spawners, " + chests + " chests");
				BlockPos goal = site.castle() ? site.altar() : c.relative(site.facing(), 2);
				if (site.castle()) {
					BlockPos altar = find(level, site, ModBlocks.DUNGEON_ALTAR).get(0);
					check(altar.equals(com.delversrealm.dungeon.DungeonAltars.altarBlock(goal, site.facing())), "the altar is where the dungeon looks for it");
				}
				check(stands(level, goal), "room to stand at " + goal);
				var reached = new HashSet<BlockPos>(List.of(goal));
				var queue = new ArrayDeque<BlockPos>(reached);
				int limit = site.castle() ? 36 : 26;
				boolean outside = false;
				while (!queue.isEmpty()) {
					BlockPos pos = queue.remove();
					outside |= GreatRuins.horizontal(pos, c) >= limit - 2;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						for (int dy = 1; dy >= -1; dy--) { // both ways, so no drops
							BlockPos next = pos.relative(d).above(dy);
							boolean headroom = dy <= 0 ? passable(level, pos.relative(d).above()) : passable(level, pos.above(2));
							if (headroom && stands(level, next) && GreatRuins.horizontal(next, c) < limit && reached.add(next)) {
								queue.add(next);
							}
						}
					}
				}
				int inside = (int) reached.stream().filter(p -> GreatRuins.horizontal(p, c) < 16).count();
				System.out.println("[abyss] " + (site.castle() ? "castle " : "tower ") + c.toShortString() + " facing " + site.facing() + " outside " + outside + " inside " + inside
						+ (site.castle() ? " planned in " + planned / 1_000_000 + " ms" : ""));
				cutOff += outside ? 0 : 1;
			}
		}
		System.out.println("[abyss] cut off from the land around: " + cutOff + " of 30");
		check(cutOff <= 2, "castles and towers can be reached on foot");
	}

	static boolean passable(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.WOOL_CARPETS);
	}

	static boolean stands(ServerLevel level, BlockPos pos) {
		return passable(level, pos) && passable(level, pos.above()) && !passable(level, pos.below());
	}

	private static List<BlockPos> find(ServerLevel level, AbyssSites.Site site, Block block) {
		List<BlockPos> found = new ArrayList<>();
		int r = site.castle() ? 22 : 10;
		for (BlockPos pos : BlockPos.betweenClosed(site.centre().offset(-r, -3, -r), site.centre().offset(r, 14, r))) {
			if (level.getBlockState(pos).is(block)) {
				found.add(pos.immutable());
			}
		}
		return found;
	}

	/** Beats the guards of a tower (with commands); the key then points to another tower. */
	private static void tower(ClientGameTestContext context, TestServerContext server) {
		AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.nextTower(kingdom(s), player(s)));
		BlockPos c = site.centre();
		server.runCommand("gamerule spawn_mobs true");
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		server.runOnServer(s -> {
			BlockPos spot = c.relative(site.facing(), 3);
			player(s).teleportTo(kingdom(s), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, java.util.Set.of(), site.facing().getOpposite().toYRot(), 10.0f, true);
		});
		context.waitTicks(60);
		context.takeScreenshot("abyss_tower_guards");
		// All of them are counted, not how many are there at once: that depends on how fast they are struck down here.
		java.util.Set<java.util.UUID> guards = new java.util.HashSet<>();
		boolean dropped = false;
		for (int i = 0; i < 50 && !dropped; i++) {
			context.waitTicks(20);
			server.runOnServer(s -> {
				for (Monster m : kingdom(s).getEntitiesOfClass(Monster.class, new AABB(c).inflate(20))) {
					guards.add(m.getUUID());
					if (m.tickCount > 30) {
						m.kill(kingdom(s));
					}
				}
			});
			dropped = server.computeOnServer(s -> player(s).getInventory().contains(st -> st.is(ModItems.ABYSS_SIGIL))
					|| !kingdom(s).getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(20), e -> e.getItem().is(ModItems.ABYSS_SIGIL)).isEmpty());
		}
		System.out.println("[abyss] guards " + guards.size() + ", sigil dropped " + dropped);
		check(guards.size() >= 10 && dropped, "the guards come and drop a sigil");
		context.waitTicks(40);
		server.runOnServer(s -> check(!AbyssSites.nextTower(kingdom(s), player(s)).equals(site), "the key points to another tower now"));
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("kill @e[type=!player]");
	}

	private static void report(MinecraftServer server) {
		ServerLevel level = kingdom(server);
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		var random = level.getChunkSource().randomState();
		Map<String, Integer> biomes = new TreeMap<>();
		Map<Integer, Integer> heights = new TreeMap<>();
		for (int x = -1600; x <= 1600; x += 64) {
			for (int z = -1600; z <= 1600; z += 64) {
				biomes.merge(source.getNoiseBiome(x >> 2, 16, z >> 2, random.sampler()).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
				heights.merge(level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) / 8 * 8, 1, Integer::sum);
			}
		}
		System.out.println("[abyss] biomes " + biomes);
		System.out.println("[abyss] heights " + heights);
		check(biomes.size() == 3 && biomes.values().stream().allMatch(n -> n > 200), "three kinds of land");
		Map<String, Integer> counts = new TreeMap<>();
		long start = System.nanoTime();
		for (int cx = 100; cx < 106; cx++) {
			for (int cz = 0; cz < 6; cz++) {
				var chunk = level.getChunk(cx, cz);
				for (BlockPos pos : BlockPos.betweenClosed(cx * 16, level.getMinY(), cz * 16, cx * 16 + 15, level.getMaxY(), cz * 16 + 15)) {
					counts.merge(BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).getPath(), 1, Integer::sum);
				}
			}
		}
		System.out.println("[abyss] ms per chunk: " + (System.nanoTime() - start) / 1_000_000 / 36);
		StringBuilder line = new StringBuilder("[abyss] per chunk");
		counts.forEach((name, n) -> {
			if (name.contains("ore") || name.equals("water") || name.equals("lava") || name.contains("shrieker")) {
				line.append(' ').append(name).append(' ').append(Math.round(n / 3.6) / 10.0);
			}
		});
		System.out.println(line);
		check(counts.getOrDefault("abyss_ore", 0) > 0, "abyss ore generates");
		check(counts.getOrDefault("umbral_crystal_ore", 0) > 0, "umbral crystal ore generates");
		for (int y = 180; y >= level.getMinY(); y -= 5) {
			StringBuilder row = new StringBuilder("[slice] ");
			for (int x = 1600; x < 1696; x++) {
				BlockState s = level.getBlockState(new BlockPos(x, y, 48));
				row.append(s.isAir() ? ' ' : !s.getFluidState().isEmpty() ? '~' : '#');
			}
			System.out.println(row);
		}
	}

	// ---------------------------------------------------------------- pictures

	static void look(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Vec3 eye, Vec3 at, String name) {
		double dx = at.x - eye.x;
		double dz = at.z - eye.z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		double pitch = Math.toDegrees(Math.atan2(eye.y - at.y, Math.hypot(dx, dz)));
		server.runCommand(String.format(java.util.Locale.ROOT, "execute in delversrealm:abyssal_kingdom run tp @p %.1f %.1f %.1f %.1f %.1f", eye.x, eye.y - 1.6, eye.z, yaw, pitch));
		context.waitTicks(30);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(10);
		context.takeScreenshot(name);
	}

	private static void pictures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode spectator @p");
		server.runCommand("effect clear @p");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.options.fov().set(80);
		});
		List<AbyssSites.Site> sites = server.computeOnServer(s -> AbyssSites.around(kingdom(s), 0, 0));
		for (AbyssSites.Site site : sites.subList(0, 2)) {
			String name = site.castle() ? "abyss_castle" : "abyss_tower";
			Vec3 c = site.centre().getBottomCenter();
			Vec3 front = Vec3.atLowerCornerOf(site.facing().getUnitVec3i());
			Vec3 side = Vec3.atLowerCornerOf(site.facing().getClockWise().getUnitVec3i());
			double f = site.castle() ? 1.0 : 0.55;
			look(context, world, server, c.add(front.scale(46 * f)).add(side.scale(26 * f)).add(0, 28 * f, 0), c.add(0, 14 * f, 0), name);
			look(context, world, server, c.add(front.scale(46 * f)).add(0, 4, 0), c.add(0, 16 * f, 0), name + "_front");
			if (site.castle()) {
				look(context, world, server, c.add(front.scale(15)).add(side.scale(6)).add(0, 3, 0), c.add(front.scale(-4)).add(0, 11, 0), name + "_court");
				look(context, world, server, c.add(front.scale(1)).add(0, 2.6, 0), c.add(front.scale(-10)).add(0, 3.4, 0), name + "_hall");
			} else {
				look(context, world, server, c.add(front.scale(6)).add(0, 2.6, 0), c.add(0, 2, 0), name + "_inside");
			}
		}
		for (String biome : new String[] {"ashen_waste", "pale_thicket", "sculk_fen"}) {
			for (int n = 0; n < 2; n++) {
				int skip = biome.equals("pale_thicket") ? n + 1 : n;
				BlockPos at = server.computeOnServer(s -> viewpoint(kingdom(s), biome, skip));
				check(at != null, "a place to look at " + biome);
				look(context, world, server, at.getCenter().add(0, 11, 0), at.getCenter().add(n == 0 ? -30 : 22, 0, n == 0 ? 6 : 22), "abyss_" + biome + "_" + n);
			}
		}
	}

	private static BlockPos viewpoint(ServerLevel level, String biome, int skip) {
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		int found = 0;
		for (int r = 0; r < 300; r++) {
			int x = (r * 7919) % 2400 - 1200;
			int z = (r * 6007) % 2400 - 1200;
			boolean inside = true;
			for (int i = 0; i < 9; i++) {
				inside &= source.getNoiseBiome(x + i % 3 * 40 - 40 >> 2, 16, z + i / 3 * 40 - 40 >> 2, level.getChunkSource().randomState().sampler())
						.unwrapKey().orElseThrow().identifier().getPath().equals(biome);
			}
			if (inside && found++ == skip) {
				return new BlockPos(x, level.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15), z);
			}
		}
		return null;
	}
}
