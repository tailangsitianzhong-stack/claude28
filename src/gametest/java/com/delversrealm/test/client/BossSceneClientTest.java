package com.delversrealm.test.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.Boss;
import com.delversrealm.item.Infusion;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;

/**
 * Saves screenshots of how the bosses appear and how they die.
 *
 *   DR_CLIENT_TEST=scenes xvfb-run -a ./gradlew runClientGameTest
 */
public class BossSceneClientTest implements FabricClientGameTest {
	private static final String[] BOSSES = {"ruin_knight_lord", "mausoleum_crystal_golem", "ember_forge_master", "ocean_leviathan", "storm_swordmaster", "blood_reaper", "abyss_king", "clockwork_regent", "trial_pharaoh", "mist_sovereign"};
	/** Ticks after the start at which there is something to see. */
	private static final int[][] SPAWN = {{2, 10, 16, 28, 40, 52, 62, 84}, {2, 10, 20, 30, 44, 56, 78, 90}, {2, 10, 24, 34, 42, 50, 56, 72}, {10, 18, 24, 32, 42, 50, 60, 76}, {4, 12, 17, 20, 30, 48, 64, 80}, {4, 12, 24, 32, 42, 46, 64, 70}, {4, 16, 30, 46, 57, 66, 74, 84}, {6, 20, 34, 39, 46, 62, 76, 86}, {4, 16, 30, 44, 54, 68, 82, 92}, {6, 20, 32, 42, 52, 62, 78, 94}};
	private static final int[][] DEATH = {{3, 8, 24, 50, 60, 68, 84, 98}, {3, 12, 32, 48, 52, 58, 74, 96}, {3, 8, 24, 36, 56, 66, 80, 100}, {4, 14, 28, 40, 56, 68, 80, 92}, {4, 14, 28, 44, 58, 73, 86, 92}, {4, 14, 26, 40, 56, 71, 78, 88}, {4, 14, 22, 42, 56, 70, 82, 98}, {8, 22, 34, 50, 64, 76, 88, 100}, {6, 20, 32, 46, 60, 74, 86, 100}, {8, 24, 34, 48, 60, 72, 86, 100}};

	@Override
	public void runTest(ClientGameTestContext context) {
		boolean sunlit = CavernsClientTest.enabled("sun_scenes"); // those that look different in the sunlit dungeons
		if (!sunlit && !CavernsClientTest.enabled("scenes")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(60);
			});
			for (String cmd : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false",
					"difficulty normal", "kill @e[type=!player]", "gamemode spectator @p", "fill -14 -61 -4 14 -61 22 minecraft:deepslate_tiles", "tp @p -3.0 -56.8 -1.5 -14 8"}) {
				server.runCommand(cmd);
			}
			context.waitTicks(40);
			for (int i = 0; i < BOSSES.length; i++) {
				String name = BOSSES[i];
				if (System.getenv("DR_SCENE") != null && !name.equals(System.getenv("DR_SCENE"))) {
					continue;
				}
				if (sunlit && RealmGeometry.infused(name) == null) {
					continue;
				}
				server.runOnServer(s -> {
					Boss boss = (Boss) BuiltInRegistries.ENTITY_TYPE.getValue(DelversRealm.id(name)).create(s.overworld(), EntitySpawnReason.COMMAND);
					boss.snapTo(0.0, -60.0, 10.0, 170.0f, 0.0f);
					boss.finalizeSpawn(s.overworld(), s.overworld().getCurrentDifficultyAt(boss.blockPosition()), EntitySpawnReason.COMMAND, null);
					boss.setPersistenceRequired();
					boss.setNoAi(true);
					if (sunlit) {
						boss.infuse(Infusion.SUN);
					}
					s.overworld().addFreshEntity(boss);
				});
				watch(context, name + "_spawn_", SPAWN[i]);
				context.waitTicks(40);
				context.takeScreenshot(name + "_stands");
				server.runOnServer(s -> {
					check(bosses(s).size() == 1 && !bosses(s).get(0).isAppearing(), name + " has appeared");
					bosses(s).get(0).kill(s.overworld());
				});
				watch(context, name + "_death_", DEATH[i]);
				context.waitTicks(20);
				server.runOnServer(s -> check(bosses(s).isEmpty(), name + " is gone"));
				server.runCommand("kill @e[type=!player]");
				context.waitTicks(20);
			}
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	private static void watch(ClientGameTestContext context, String name, int[] ticks) {
		int now = 0;
		for (int tick : ticks) {
			context.waitTicks(tick - now);
			now = tick;
			context.takeScreenshot(name + String.format("%03d", tick));
		}
	}

	private static List<Boss> bosses(MinecraftServer s) {
		return s.overworld().getEntitiesOfClass(Boss.class, new AABB(-40, -70, -40, 40, -30, 40));
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
