package com.delversrealm.test.client;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.world.RealmGate;
import com.delversrealm.world.ModDimensions;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * The journey to the Crystal Caverns and back in a real world, a report on the generated terrain, and screenshots.
 * Set DR_CLIENT_TEST=caverns (or look) to run just one of the client tests.
 */
public class CavernsClientTest implements FabricClientGameTest {
	private static final BlockPos CORNER = new BlockPos(8, -60, 8);

	static boolean enabled(String name) {
		String only = System.getenv("DR_CLIENT_TEST");
		return only == null || only.isEmpty() || only.equals(name);
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static List<? extends CompanionEntity> companions(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c -> true);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!enabled("caverns")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamemode creative @p", "difficulty normal"}) {
				server.runCommand(cmd);
			}
			// joining alone is enough to find the mod's recipes in the recipe book
			server.runOnServer(s -> {
				var book = s.getPlayerList().getPlayers().get(0).getRecipeBook();
				if (!s.getRecipeManager().getRecipes().stream().filter(r -> r.id().identifier().getNamespace().equals("delversrealm"))
						.allMatch(r -> book.contains(r.id()))) {
					throw new AssertionError("the recipes of the mod are not in the recipe book");
				}
			});
			oreDisplay(context, server);
			journey(context, world, server);
			server.runOnServer(s -> {
				// From a gate built far away in the caverns to a part of the overworld where nobody has been.
				ServerLevel overworld = s.overworld();
				BlockPos target = new BlockPos(3000, 60, 3000);
				var gate = RealmGate.CRYSTAL.build(overworld, target, Direction.Axis.X);
				check(gate.corner().getY() == CORNER.getY() || overworld.canSeeSky(gate.corner().above(4)), "above ground, at " + gate.corner());
				check(overworld.getBlockState(gate.corner().below(2)).isSolidRender(), "on the ground, at " + gate.corner());
			});
			server.runOnServer(CavernsClientTest::report);
			pictures(context, world, server);
		}
	}

	/** The three new ores side by side, with them and their materials in the hotbar. */
	private static void oreDisplay(ClientGameTestContext context, TestServerContext server) {
		String[] ores = {"thunder_crystal_ore", "sun_iron_ore", "umbral_crystal_ore"};
		String[] materials = {"thunder_crystal", "sun_iron", "umbral_crystal"};
		for (int i = 0; i < 3; i++) {
			server.runCommand("fill " + (i * 3 - 4) + " -60 -37 " + (i * 3 - 3) + " -59 -37 delversrealm:" + ores[i]);
			server.runCommand("item replace entity @p hotbar." + i + " with delversrealm:" + ores[i]);
			server.runCommand("item replace entity @p hotbar." + (i + 4) + " with delversrealm:" + materials[i]);
		}
		server.runCommand("tp @p 0.0 -60 -31.5 180 5");
		context.waitTicks(40);
		context.takeScreenshot("new_ores");
		for (String weapon : new String[] {"thunder_sword", "sun_greatsword", "umbral_scythe"}) {
			server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
			context.waitTicks(20);
			context.takeScreenshot("weapon_" + weapon);
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(10);
			context.takeScreenshot("weapon_" + weapon + "_worn");
			context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		}
		server.runCommand("fill -4 -60 -37 3 -59 -37 minecraft:air");
		swordModel(context, server);
		server.runCommand("clear @p");
	}

	/** The places where the model of the thunder sword shows: in the inventory, on the ground, in a frame, seen from behind, at night. */
	private static void swordModel(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:thunder_sword");
		server.runCommand("gamemode survival @p");
		context.waitTicks(5);
		context.runOnClient(client -> client.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(10);
		context.takeScreenshot("sword_inventory");
		context.runOnClient(client -> client.setScreen(null));
		server.runCommand("gamemode creative @p");
		server.runCommand("fill -2 -60 -36 2 -57 -36 minecraft:smooth_stone");
		server.runCommand("summon minecraft:item_frame -0.5 -58.5 -34.5 {Facing:3b,Item:{id:\"delversrealm:thunder_sword\",count:1}}");
		server.runCommand("summon minecraft:item 1.2 -59.8 -34.6 {PickupDelay:32767,Item:{id:\"delversrealm:thunder_sword\",count:1}}");
		server.runCommand("tp @p 0.3 -60 -32.5 180 12");
		context.runOnClient(client -> client.options.hideGui = true);
		context.waitTicks(30);
		context.takeScreenshot("sword_frame_and_ground");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		server.runCommand("tp @p 0.0 -60 -26.5 0 10");
		context.waitTicks(20);
		context.takeScreenshot("sword_from_behind");
		// close to the hand, from its own side: the grip must sit in the fist
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		server.runCommand("summon minecraft:armor_stand 0.0 -60 -20.0 {Rotation:[0f,0f],ShowArms:1b,NoBasePlate:1b,equipment:{mainhand:{id:\"delversrealm:thunder_sword\",count:1}},Pose:{RightArm:[-10f,0f,0f]}}");
		server.runCommand("tp @p -2.3 -60 -19.6 -90 15");
		context.waitTicks(20);
		context.takeScreenshot("sword_grip");
		server.runCommand("kill @e[type=minecraft:armor_stand]");
		server.runCommand("tp @p 0.0 -60 -26.5 0 10");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		context.waitTicks(10);
		context.runOnClient(client -> client.options.hideGui = false); // hiding it would hide the hand as well
		server.runCommand("time set midnight");
		context.waitTicks(40);
		context.takeScreenshot("sword_at_night_behind");
		context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		context.waitTicks(10);
		context.takeScreenshot("sword_at_night");
		server.runCommand("time set noon");
		server.runCommand("kill @e[type=minecraft:item_frame]");
		server.runCommand("kill @e[type=minecraft:item]");
		server.runCommand("fill -2 -60 -36 2 -57 -36 minecraft:air");
	}

	private static void journey(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runOnServer(s -> {
			ServerLevel overworld = s.overworld();
			for (int w = -1; w <= 2; w++) {
				for (int h = -1; h <= 3; h++) {
					if (w == -1 || w == 2 || h == -1 || h == 3) {
						overworld.setBlockAndUpdate(CORNER.relative(Direction.Axis.X, w).above(h), Blocks.AMETHYST_BLOCK.defaultBlockState());
					}
				}
			}
			check(RealmGate.CRYSTAL.open(overworld, CORNER), "the frame opens");
			CompanionContracts.recruit(overworld, player(s), CORNER.offset(0, 0, -4).getBottomCenter(), CompanionJob.WARRIOR);
			CompanionEntity stays = CompanionContracts.recruit(overworld, player(s), CORNER.offset(2, 0, -4).getBottomCenter(), CompanionJob.MINER);
			stays.setMode(CompanionMode.STAY);
		});
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("tp @p 9 -60 3.5 0 0");
		context.waitTicks(40);
		context.takeScreenshot("gate_overworld");

		long start = System.nanoTime();
		server.runCommand("tp @p 9 -60 8.5 0 0");
		context.waitFor(client -> client.level != null && client.level.dimension() == ModDimensions.CRYSTAL_CAVERNS, 1200);
		System.out.println("[caverns] first arrival took " + (System.nanoTime() - start) / 1_000_000 + " ms");
		context.waitFor(client -> client.screen == null, 1200);
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(15);
		context.takeScreenshot("caverns_arrival_title");
		context.runOnClient(client -> client.options.hideGui = true);
		world.getClientLevel().waitForChunksRender();
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			ServerLevel caverns = s.getLevel(ModDimensions.CRYSTAL_CAVERNS);
			System.out.println("[caverns] arrived at " + p.blockPosition());
			check(p.level() == caverns, "the player is in the caverns");
			check(caverns.getBlockState(p.blockPosition()).is(ModBlocks.CRYSTAL_GATE), "standing in the far gate");
			check(!p.isInWall(), "not stuck in rock");
			check(companions(caverns).size() == 1, "the following companion came along, found " + companions(caverns).size());
			check(companions(caverns).get(0).distanceTo(p) < 8, "next to the player");
			check(!companions(caverns).get(0).blockPosition().equals(p.blockPosition()), "but not on top of the player");
		});
		context.takeScreenshot("caverns_arrival");

		server.runCommand("gamerule spawn_mobs true");
		server.runCommand("gamerule spawn_monsters false"); // changing this rule refreshes the server's spawning flag
		server.runCommand("gamerule spawn_monsters true");
		context.waitTicks(200);
		server.runOnServer(s -> {
			Map<String, Integer> mobs = new TreeMap<>();
			for (var mob : s.getLevel(ModDimensions.CRYSTAL_CAVERNS).getEntities(EntityTypeTest.forClass(Monster.class), m -> true)) {
				mobs.merge(mob.getType().toShortString(), 1, Integer::sum);
			}
			System.out.println("[caverns] monsters after 10 s " + mobs);
			spawnDiagnosis(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), player(s).blockPosition());
			check(!mobs.isEmpty(), "monsters spawn");
		});
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("kill @e[type=!player,type=!delversrealm:companion]");

		// step out, step back in: home through the same gate
		BlockPos far = server.computeOnServer(s -> player(s).blockPosition());
		server.runOnServer(s -> player(s).teleportTo(far.getX() + 0.5, far.getY() + 0.5, far.getZ() + 2.5));
		context.waitTicks(320); // the portal cooldown
		server.runOnServer(s -> player(s).teleportTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5));
		context.waitFor(client -> client.level != null && client.level.dimension() == Level.OVERWORLD, 1200);
		context.waitTicks(20);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(p.blockPosition().distManhattan(CORNER) <= 2, "back at the first gate, at " + p.blockPosition());
			check(companions(s.overworld()).size() == 2, "both companions are home, found " + companions(s.overworld()).size());
		});
	}

	/** Explains missing monsters: how many nearby floor spots there are, how many are dark, how many are allowed. */
	private static void spawnDiagnosis(ServerLevel level, BlockPos centre) {
		int floor = 0;
		int dark = 0;
		int allowed = 0;
		for (int i = 0; i < 40000; i++) {
			BlockPos pos = new BlockPos(centre.getX() + level.getRandom().nextInt(128) - 64, level.getRandom().nextInt(185), centre.getZ() + level.getRandom().nextInt(128) - 64);
			if (!level.isLoaded(pos) || !SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, pos)) {
				continue;
			}
			floor++;
			dark += Monster.isDarkEnoughToSpawn(level, pos, level.getRandom()) ? 1 : 0;
			allowed += SpawnPlacements.checkSpawnRules(EntityType.ZOMBIE, level, EntitySpawnReason.NATURAL, pos, level.getRandom()) ? 1 : 0;
		}
		System.out.println("[caverns] monster spots: floor " + floor + " dark " + dark + " allowed " + allowed + " difficulty " + level.getDifficulty()
				+ " spawning " + level.isSpawningMonsters() + " simulation distance " + level.getServer().getPlayerList().getSimulationDistance());
	}

	/** Counts blocks in 64 chunks and prints a vertical slice, to judge the terrain without looking at it. */
	private static void report(MinecraftServer server) {
		ServerLevel level = server.getLevel(ModDimensions.CRYSTAL_CAVERNS);
		Map<String, Integer> counts = new TreeMap<>();
		Map<String, Integer> biomes = new TreeMap<>();
		int chunks = 0;
		long start = System.nanoTime();
		for (int cx = 40; cx < 46; cx++) {
			for (int cz = 0; cz < 6; cz++) {
				var chunk = level.getChunk(cx, cz);
				chunks++;
				for (BlockPos pos : BlockPos.betweenClosed(cx * 16, level.getMinY(), cz * 16, cx * 16 + 15, level.getMaxY(), cz * 16 + 15)) {
					counts.merge(BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos).getBlock()).getPath(), 1, Integer::sum);
				}
			}
		}
		System.out.println("[caverns] ms per chunk: " + (System.nanoTime() - start) / 1_000_000 / chunks);
		for (int x = -1600; x <= 1600; x += 64) {
			for (int z = -1600; z <= 1600; z += 64) {
				biomes.merge(level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x >> 2, 16, z >> 2,
						level.getChunkSource().randomState().sampler()).unwrapKey().orElseThrow().identifier().getPath(), 1, Integer::sum);
			}
		}
		System.out.println("[caverns] biomes " + biomes);
		for (var e : counts.entrySet()) {
			System.out.println("[caverns] per chunk " + e.getKey() + " " + Math.round(e.getValue() * 10.0 / chunks) / 10.0);
		}
		check(counts.getOrDefault("mana_crystal_ore", 0) > 0 && counts.getOrDefault("azure_crystal", 0) > 0, "crystals and ore generate");
		check(counts.getOrDefault("thunder_crystal_ore", 0) > 0, "thunder crystal ore generates");
		for (int y = level.getMaxY(); y >= level.getMinY(); y -= 4) {
			StringBuilder line = new StringBuilder("[slice] ");
			for (int x = 640; x < 736; x++) {
				BlockState s = level.getBlockState(new BlockPos(x, y, 48));
				line.append(s.isAir() ? ' ' : !s.getFluidState().isEmpty() ? '~' : BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("crystal") ? '*' : '#');
			}
			System.out.println(line);
		}
	}

	private static void pictures(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server) {
		server.runCommand("gamemode spectator @p");
		context.runOnClient(client -> client.options.fov().set(80));
		for (String biome : new String[] {"crystal_caverns", "glowmoss_hollow", "ember_depths"}) {
			for (int n = 0; n < 2; n++) {
				int shot = n;
				String at = server.computeOnServer(s -> viewpoint(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), biome, shot));
				check(at != null, "a place to look at " + biome);
				server.runCommand("execute in delversrealm:crystal_caverns run tp @p " + at);
				context.waitTicks(30);
				world.getClientLevel().waitForChunksRender();
				context.waitTicks(10);
				context.takeScreenshot("caverns_" + biome + "_" + n);
			}
		}
	}

	/** A spot in open air, a little above the floor, looking the way with the longest free view. */
	private static String viewpoint(ServerLevel level, String biome, int skip) {
		var source = level.getChunkSource().getGenerator().getBiomeSource();
		var sampler = level.getChunkSource().randomState().sampler();
		int found = 0;
		for (int r = 0; r < 60; r++) {
			int x = (r * 7919) % 2400 - 1200;
			int z = (r * 6007) % 2400 - 1200;
			if (!source.getNoiseBiome(x >> 2, 16, z >> 2, sampler).unwrapKey().orElseThrow().identifier().getPath().equals(biome)) {
				continue;
			}
			for (int y = 120; y > 34; y--) {
				BlockPos pos = new BlockPos(x, y, z);
				if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.below(5)).isSolidRender()) {
					continue;
				}
				int best = 0;
				Direction look = Direction.NORTH;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					int free = 0;
					while (free < 48 && level.getBlockState(pos.relative(d, free)).isAir()) {
						free++;
					}
					if (free > best) {
						best = free;
						look = d;
					}
				}
				if (best >= 24) {
					if (found++ == skip) {
						return pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + look.toYRot() + " 8";
					}
					break; // the next picture should be from somewhere else
				}
			}
		}
		return null;
	}
}
