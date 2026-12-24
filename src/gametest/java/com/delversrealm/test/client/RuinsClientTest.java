package com.delversrealm.test.client;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.ruins.RuinType;
import com.delversrealm.world.ModDimensions;
import com.delversrealm.world.RealmGate;
import java.util.ArrayList;
import java.util.EnumMap;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The journey from the Crystal Caverns to the Forgotten Ruins, a fight for a vault, the way home, a terrain report and pictures. */
public class RuinsClientTest implements FabricClientGameTest {
	private static final BlockPos CORNER = new BlockPos(8, 80, 8);

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static ServerLevel ruins(MinecraftServer server) {
		return server.getLevel(ModDimensions.FORGOTTEN_RUINS);
	}

	private static List<? extends CompanionEntity> companions(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c -> true);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("ruins")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamemode creative @p", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			server.runOnServer(RuinsClientTest::report); // first, so that nobody falls into a broken world
			journey(context, world, server);
			Map<RuinType, GreatRuins.Site> sites = server.computeOnServer(RuinsClientTest::sites);
			server.runOnServer(RuinsClientTest::walkable);
			// whether she survives the arena is luck; the test is about coming home together
			server.runCommand("effect give @e[type=delversrealm:companion] minecraft:resistance infinite 4 true");
			vault(context, server, sites.get(RuinType.ARENA));
			goHome(context, server);
			pictures(context, world, server, sites);
		}
	}

	private static void journey(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runOnServer(s -> {
			ServerLevel caverns = s.getLevel(ModDimensions.CRYSTAL_CAVERNS);
			for (BlockPos pos : BlockPos.betweenClosed(CORNER.offset(-3, -1, -6), CORNER.offset(4, 5, 3))) {
				caverns.setBlockAndUpdate(pos, (pos.getY() < CORNER.getY() ? Blocks.TUFF : Blocks.AIR).defaultBlockState());
			}
			for (int w = -1; w <= 2; w++) {
				for (int h = -1; h <= 3; h++) {
					if (w == -1 || w == 2 || h == -1 || h == 3) {
						caverns.setBlockAndUpdate(CORNER.east(w).above(h), Blocks.CHISELED_TUFF_BRICKS.defaultBlockState());
					}
				}
			}
			check(RealmGate.FORGOTTEN.canOpenIn(caverns) && RealmGate.FORGOTTEN.open(caverns, CORNER), "the frame opens");
		});
		server.runCommand("execute in delversrealm:crystal_caverns run tp @p 9 80 4 0 0");
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.CRYSTAL_CAVERNS, 1200);
		context.waitFor(client -> client.screen == null, 1200);
		server.runOnServer(s -> CompanionContracts.recruit(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), player(s), CORNER.offset(0, 0, -4).getBottomCenter(), CompanionJob.WARRIOR));
		context.waitTicks(90); // until the title is gone
		context.runOnClient(client -> client.options.hideGui = true);
		context.takeScreenshot("ruins_gate");

		long start = System.nanoTime();
		server.runCommand("execute in delversrealm:crystal_caverns run tp @p 9 80 8.5 0 0");
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.FORGOTTEN_RUINS, 2400);
		System.out.println("[ruins] first arrival took " + (System.nanoTime() - start) / 1_000_000 + " ms");
		context.waitFor(client -> client.screen == null, 1200);
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(15);
		context.takeScreenshot("ruins_arrival_title");
		world.getClientLevel().waitForChunksRender();
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel ruins = ruins(s);
			System.out.println("[ruins] arrived at " + p.blockPosition());
			check(p.level() == ruins && ruins.getBlockState(p.blockPosition()).is(ModBlocks.FORGOTTEN_GATE), "standing in the far gate");
			check(!p.isInWall() && ruins.canSeeSky(p.blockPosition().above(5)), "above ground");
			check(companions(ruins).size() == 1 && companions(ruins).get(0).distanceTo(p) < 8, "the companion came along");
		});
		for (String cmd : new String[] {"gamerule spawn_mobs true", "gamerule spawn_monsters false", "gamerule spawn_monsters true"}) {
			server.runCommand(cmd);
		}
		context.waitTicks(200);
		server.runOnServer(s -> {
			Map<String, Integer> mobs = new TreeMap<>();
			int open = 0;
			for (var mob : ruins(s).getEntities(EntityTypeTest.forClass(Monster.class), m -> true)) {
				mobs.merge(mob.getType().toShortString(), 1, Integer::sum);
				open += ruins(s).canSeeSky(mob.blockPosition()) ? 1 : 0;
				check(!mob.isOnFire(), "monsters do not burn under this sun");
			}
			System.out.println("[ruins] monsters after 10 s " + mobs + ", under the open sky " + open);
			check(open > 0, "monsters spawn on the surface");
		});
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("kill @e[type=!player,type=!delversrealm:companion]");

		// The key points to the nearest ruin.
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.FORGOTTEN_KEY));
			long t = System.nanoTime();
			ModItems.FORGOTTEN_KEY.use(ruins(s), p, InteractionHand.MAIN_HAND);
			System.out.println("[ruins] pointing took " + (System.nanoTime() - t) / 1_000_000 + " ms");
		});
		context.waitTicks(5);
		context.takeScreenshot("ruins_key_points");
	}

	/** The nearest ruin of every kind, each checked to be complete. */
	private static Map<RuinType, GreatRuins.Site> sites(MinecraftServer server) {
		ServerLevel level = ruins(server);
		Map<RuinType, GreatRuins.Site> sites = new EnumMap<>(RuinType.class);
		List<String> all = new ArrayList<>();
		for (int r = 0; r < 6 && sites.size() < 4; r++) {
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					if (Math.max(Math.abs(x), Math.abs(z)) == r) {
						var site = GreatRuins.at(level, x * GreatRuins.CELL, z * GreatRuins.CELL);
						if (sites.putIfAbsent(site.type(), site) == null) {
							all.add(site.type() + " " + site.centre() + " " + site.facing());
						}
					}
				}
			}
		}
		System.out.println("[ruins] sites " + all);
		check(sites.size() == 4, "all four kinds nearby");
		for (var site : sites.values()) {
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					level.getChunk((site.centre().getX() >> 4) + x, (site.centre().getZ() >> 4) + z);
				}
			}
			int spawners = find(level, site, Blocks.TRIAL_SPAWNER).size();
			int vaults = find(level, site, Blocks.VAULT).size();
			int chests = find(level, site, Blocks.CHEST).size();
			System.out.println("[ruins] " + site.type() + " spawners " + spawners + " vaults " + vaults + " chests " + chests);
			check(spawners >= 2 && vaults == 1 && chests >= 2, site.type() + " is complete");
		}
		return sites;
	}

	/** Several ruins of every kind: can one walk from the entrance to the vault without breaking or placing anything? */
	private static void walkable(MinecraftServer server) {
		ServerLevel level = ruins(server);
		Map<RuinType, Integer> done = new EnumMap<>(RuinType.class);
		int blockedOutside = 0;
		for (int i = 0; i < 40; i++) {
			var site = GreatRuins.at(level, (i % 7 - 3) * GreatRuins.CELL, (i / 7 - 3) * GreatRuins.CELL);
			if (done.getOrDefault(site.type(), 0) >= 3) {
				continue;
			}
			done.merge(site.type(), 1, Integer::sum);
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					level.getChunk((site.centre().getX() >> 4) + x, (site.centre().getZ() >> 4) + z);
				}
			}
			BlockPos vault = find(level, site, Blocks.VAULT).get(0);
			int distance = switch (site.type()) {
				case TOWER -> 8;
				case TEMPLE -> 11;
				case ARENA -> 15;
				case TOMB -> 14;
			};
			BlockPos start = site.centre().relative(site.facing(), distance);
			start = stands(level, start) ? start : start.above(2);
			check(stands(level, start), site + " has an open entrance at " + start);
			var reached = new java.util.HashSet<BlockPos>(List.of(start));
			var queue = new java.util.ArrayDeque<BlockPos>(reached);
			boolean vaultReached = false;
			boolean outside = false;
			while (!queue.isEmpty()) {
				BlockPos pos = queue.remove();
				vaultReached |= pos.distManhattan(vault) <= 2;
				outside |= GreatRuins.horizontal(pos, site.centre()) >= 24;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					for (int dy = 1; dy >= -3; dy--) {
						BlockPos next = pos.relative(d).above(dy);
						boolean headroom = dy <= 0 ? passable(level, pos.relative(d)) && passable(level, pos.relative(d).above()) : passable(level, pos.above(2));
						if (headroom && stands(level, next) && GreatRuins.horizontal(next, site.centre()) < 26 && reached.add(next)) {
							queue.add(next);
						}
					}
				}
			}
			System.out.println("[ruins] walk " + site.type() + " " + site.centre().toShortString() + " vault " + vaultReached + " outside " + outside);
			check(vaultReached, "the vault can be reached on foot in " + site);
			blockedOutside += outside ? 0 : 1;
		}
		System.out.println("[ruins] walked " + done + ", cut off from the land around: " + blockedOutside);
		check(blockedOutside == 0, "ruins can be reached from outside");
	}

	private static boolean passable(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private static boolean stands(ServerLevel level, BlockPos pos) {
		return passable(level, pos) && passable(level, pos.above()) && !passable(level, pos.below());
	}

	private static List<BlockPos> find(ServerLevel level, GreatRuins.Site site, net.minecraft.world.level.block.Block block) {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(site.centre().offset(-15, -14, -15), site.centre().offset(15, 34, 15))) {
			if (level.getBlockState(pos).is(block)) {
				found.add(pos.immutable());
			}
		}
		return found;
	}

	/** Beats the guards (with commands), takes the sigil they drop and opens the vault with it. */
	private static void vault(ClientGameTestContext context, TestServerContext server, GreatRuins.Site site) {
		BlockPos c = site.centre();
		// The spawner in the middle of the field drops the sigil; the patrols stand to its sides.
		BlockPos spawner = server.computeOnServer(s -> find(ruins(s), site, Blocks.TRIAL_SPAWNER).stream()
				.min(java.util.Comparator.comparingDouble(p -> Math.abs(GreatRuins.horizontal(p, c) - 3.0))).orElseThrow());
		server.runCommand("gamerule spawn_mobs true");
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		server.runCommand("execute in delversrealm:forgotten_ruins run tp @p " + c.getX() + " " + (c.getY() - 4) + " " + c.getZ());
		context.waitTicks(60);
		context.takeScreenshot("ruins_discovery");
		int most = 0;
		boolean dropped = false;
		for (int i = 0; i < 40 && !dropped; i++) {
			context.waitTicks(20);
			int seen = server.computeOnServer(s -> {
				int n = 0;
				for (Monster m : ruins(s).getEntitiesOfClass(Monster.class, new AABB(c).inflate(20))) {
					n++;
					if (m.tickCount > 30) {
						m.kill(ruins(s));
					}
				}
				return n;
			});
			most = Math.max(most, seen);
			dropped = server.computeOnServer(s -> player(s).getInventory().contains(st -> st.is(ModItems.RUIN_SIGIL))
					|| !ruins(s).getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(20), e -> e.getItem().is(ModItems.RUIN_SIGIL)).isEmpty());
		}
		System.out.println("[ruins] guards at once " + most + ", sigil dropped " + dropped + ", spawner " + spawner);
		check(most >= 3 && dropped, "the guards come and drop the sigil");
		server.runOnServer(s -> {
			ServerLevel level = ruins(s);
			ServerPlayer p = player(s);
			BlockPos vault = find(level, site, Blocks.VAULT).get(0);
			BlockPos front = vault.relative(level.getBlockState(vault).getValue(net.minecraft.world.level.block.VaultBlock.FACING)).below();
			check(level.getBlockState(front).canBeReplaced() || level.getBlockState(front.above()).canBeReplaced(), "one can stand in front of the vault");
			p.teleportTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RUIN_SIGIL));
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			ServerLevel level = ruins(s);
			ServerPlayer p = player(s);
			BlockPos vault = find(level, site, Blocks.VAULT).get(0);
			p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(vault.getCenter(), Direction.UP, vault, false));
			check(!p.getMainHandItem().is(ModItems.RUIN_SIGIL), "the vault takes the sigil");
		});
		context.waitTicks(260);
		boolean seal = server.computeOnServer(s -> player(s).getInventory().contains(st -> st.is(ModItems.ROYAL_SEAL))
				|| !ruins(s).getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(20), e -> e.getItem().is(ModItems.ROYAL_SEAL)).isEmpty());
		check(seal, "the vault gives a royal seal");
		context.takeScreenshot("ruins_vault");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("kill @e[type=!player,type=!delversrealm:companion]");
	}

	private static void goHome(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			for (var c : companions(ruins(s))) {
				c.teleportTo(p.getX(), p.getY(), p.getZ());
			}
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RECALL_STONE, 2));
		});
		context.waitTicks(15);
		context.getInput().holdKeyFor(options -> options.keyUse, 75);
		context.waitFor(client -> client.level != null && client.level.dimension() == Level.OVERWORLD, 600);
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.level() == s.overworld(), "home");
			check(p.getMainHandItem().getCount() == 1, "one stone used");
			check(companions(s.overworld()).size() == 1, "together with the companion, found " + companions(s.overworld()).size());
		});
		System.out.println("[ruins] went home");
	}

	private static void report(MinecraftServer server) {
		ServerLevel level = ruins(server);
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		Map<String, Integer> biomes = new TreeMap<>();
		Map<Integer, Integer> heights = new TreeMap<>();
		for (int x = -1600; x <= 1600; x += 64) {
			for (int z = -1600; z <= 1600; z += 64) {
				biomes.merge(source.getNoiseBiome(x >> 2, 16, z >> 2, level.getChunkSource().randomState().sampler()).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
				heights.merge(level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()) / 8 * 8, 1, Integer::sum);
			}
		}
		System.out.println("[ruins] biomes " + biomes);
		System.out.println("[ruins] heights " + heights);
		Map<String, Integer> counts = new TreeMap<>();
		long start = System.nanoTime();
		for (int cx = 40; cx < 46; cx++) {
			for (int cz = 0; cz < 6; cz++) {
				var chunk = level.getChunk(cx, cz);
				for (BlockPos pos : BlockPos.betweenClosed(cx * 16, level.getMinY(), cz * 16, cx * 16 + 15, level.getMaxY(), cz * 16 + 15)) {
					counts.merge(BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).getPath(), 1, Integer::sum);
				}
			}
		}
		System.out.println("[ruins] ms per chunk: " + (System.nanoTime() - start) / 1_000_000 / 36);
		StringBuilder line = new StringBuilder("[ruins] per chunk");
		counts.forEach((name, n) -> {
			if (name.contains("ore") || name.equals("water") || name.equals("lava") || name.equals("air")) {
				line.append(' ').append(name).append(' ').append(Math.round(n / 3.6) / 10.0);
			}
		});
		System.out.println(line);
		check(counts.getOrDefault("ancient_ore", 0) > 0, "ancient ore generates");
		check(counts.getOrDefault("sun_iron_ore", 0) > 0, "sun iron ore generates");
		for (int y = 152; y >= level.getMinY(); y -= 4) {
			StringBuilder row = new StringBuilder("[slice] ");
			for (int x = 640; x < 736; x++) {
				BlockState s = level.getBlockState(new BlockPos(x, y, 48));
				row.append(s.isAir() ? ' ' : !s.getFluidState().isEmpty() ? '~' : '#');
			}
			System.out.println(row);
		}
	}

	private static void look(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Vec3 eye, Vec3 at, String name) {
		double dx = at.x - eye.x;
		double dz = at.z - eye.z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		double pitch = Math.toDegrees(Math.atan2(eye.y - at.y, Math.hypot(dx, dz)));
		server.runCommand(String.format(java.util.Locale.ROOT, "execute in delversrealm:forgotten_ruins run tp @p %.1f %.1f %.1f %.1f %.1f", eye.x, eye.y, eye.z, yaw, pitch));
		context.waitTicks(30);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(10);
		context.takeScreenshot(name);
	}

	private static void pictures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, Map<RuinType, GreatRuins.Site> sites) {
		server.runCommand("gamemode spectator @p");
		server.runCommand("effect clear @p");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.options.fov().set(80);
		});
		for (var site : sites.values()) {
			String name = "ruins_" + site.type().name().toLowerCase(java.util.Locale.ROOT);
			Vec3 c = site.centre().getBottomCenter();
			Vec3 front = Vec3.atLowerCornerOf(site.facing().getUnitVec3i());
			Vec3 side = Vec3.atLowerCornerOf(site.facing().getClockWise().getUnitVec3i());
			look(context, world, server, c.add(front.scale(24)).add(side.scale(16)).add(0, 16, 0), c.add(0, 5, 0), name);
			BlockPos vault = server.computeOnServer(s -> find(ruins(s), site, Blocks.VAULT).get(0));
			BlockPos guard = server.computeOnServer(s -> find(ruins(s), site, Blocks.TRIAL_SPAWNER).stream()
					.min(java.util.Comparator.comparingDouble(p -> p.distSqr(vault))).orElseThrow());
			look(context, world, server, guard.getCenter().add(front.scale(1.5)).add(0, 1.8, 0), vault.getCenter(), name + "_inside");
			// where the sigil is guarded: is there room for the largest of the guards?
			server.runCommand(String.format(java.util.Locale.ROOT, "execute in delversrealm:forgotten_ruins run summon delversrealm:ruin_colossus %.1f %d %.1f {NoAI:1b,Silent:1b,Rotation:[%.0ff,0f]}",
					guard.getX() + 0.5 - front.x * 2.0, guard.getY(), guard.getZ() + 0.5 - front.z * 2.0, site.facing().toYRot()));
			look(context, world, server, guard.getCenter().add(front.scale(3.5)).add(side).add(0, 1.0, 0), guard.getCenter().subtract(front.scale(2.0)).add(0, 1.0, 0), name + "_colossus");
		}
		for (String biome : new String[] {"forgotten_city", "buried_dunes", "silent_mistwood"}) {
			for (int n = 0; n < 2; n++) {
				int skip = n;
				BlockPos at = server.computeOnServer(s -> viewpoint(ruins(s), biome, skip));
				check(at != null, "a place to look at " + biome);
				look(context, world, server, at.getCenter().add(0, 9, 0), at.getCenter().add(n == 0 ? -30 : 22, 0, n == 0 ? 6 : 22), "ruins_" + biome + "_" + n);
				if (n == 0) {
					String[] own = switch (biome) {
						case "forgotten_city" -> new String[] {"moss_sentinel", "moss_arbalist"};
						case "buried_dunes" -> new String[] {"tomb_warrior", "sand_archer"};
						default -> new String[] {"mist_stalker", "mist_caller"};
					};
					for (int i = 0; i < 4; i++) {
						int x = at.getX() - 6 - i / 2 * 2;
						int z = at.getZ() - 3 + i * 2;
						int y = server.computeOnServer(s -> ruins(s).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
						server.runCommand("execute in delversrealm:forgotten_ruins run summon delversrealm:" + own[i % 2] + " " + x + " " + y + " " + z
								+ " {NoAI:1b,Silent:1b,Rotation:[" + (-70 - i * 15) + "f,0f]}");
					}
					look(context, world, server, at.getCenter().add(1, 1.5, 0), at.getCenter().add(-7, 0.5, 0), "ruins_" + biome + "_monsters");
				}
			}
		}
	}

	private static BlockPos viewpoint(ServerLevel level, String biome, int skip) {
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		int found = 0;
		for (int r = 0; r < 200; r++) {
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
