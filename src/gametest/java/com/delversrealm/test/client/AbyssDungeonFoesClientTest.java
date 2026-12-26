package com.delversrealm.test.client;

import static com.delversrealm.test.client.MonsterClientTest.act;
import static com.delversrealm.test.client.MonsterClientTest.clear;

import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.Bulwark;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Overseer;
import com.delversrealm.item.Infusion;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.phys.AABB;

/**
 * Screenshots of the fifteen of the three dungeons of the abyss: standing, and each in what it does.
 *
 *   DR_CLIENT_TEST=deep_foes xvfb-run -a ./gradlew runClientGameTest
 *
 * and with "abyssal_foes" as they are in the harder form of those.
 */
public class AbyssDungeonFoesClientTest implements FabricClientGameTest {
	/** Front line, ranged, heavy, support, guardian. */
	private static final String[][] THEMES = {
			{"gaol_warder", "gaol_arbalist", "gaol_brute", "gaol_chaplain", "gaol_captain"},
			{"glass_templar", "prism_cantor", "rose_colossus", "candle_deacon", "censer_canon"},
			{"masked_duelist", "silhouette_archer", "fallen_chandelier", "dirge_fiddler", "mirror_marchioness"}};
	private static boolean abyssal;
	private static final String[] NAMES = {"gaol", "cathedral", "palace"};

	@Override
	public void runTest(ClientGameTestContext context) {
		for (String suite : new String[] {"deep_foes", "abyssal_foes"}) {
			if (CavernsClientTest.enabled(suite)) {
				abyssal = suite.equals("abyssal_foes");
				run(context);
			}
		}
	}

	private static void summon(TestServerContext server, String name, double x, double z, int yaw) {
		MonsterClientTest.summon(server, name, x, z, yaw);
		if (abyssal) {
			server.runOnServer(s -> s.overworld().getEntitiesOfClass(DungeonMonster.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(monster -> monster.infuse(Infusion.ABYSS)));
		}
	}

	private static void run(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(50);
			});
			for (String cmd : new String[] {
					"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "difficulty normal", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (int t = 0; t < THEMES.length; t++) {
				theme(context, server, THEMES[t], NAMES[t] + "_");
			}
			// in the dark, what glows in their textures still shines
			server.runCommand("time set midnight");
			for (int t = 0; t < THEMES.length; t++) {
				for (int i = 0; i < 5; i++) {
					summon(server, THEMES[t][i], -7.0 + i * 3.5, 6 + t * 3.5, 180);
				}
			}
			server.runCommand("tp @p 0.0 -53.0 -5.0 0 25");
			context.waitTicks(60);
			context.takeScreenshot("foes_at_night");
			clear(context, server);
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	private static void theme(ClientGameTestContext context, TestServerContext server, String[] five, String prefix) {
		double[] at = {-5.8, -3.6, -1.0, 2.0, 5.2};
		for (int yaw : new int[] {180, 40}) {
			for (int i = 0; i < five.length; i++) {
				summon(server, five[i], at[i], 8, yaw);
			}
			server.runCommand("tp @p 0.0 -58.0 -3.5 0 5");
			context.waitTicks(30);
			context.takeScreenshot(prefix + (yaw == 180 ? "1_front" : "2_side"));
			clear(context, server);
		}
		// the sword and the heavy one strike
		summon(server, five[0], -1.8, 5.5, 140);
		summon(server, five[2], 2.0, 6.0, 150);
		server.runCommand("tp @p 0.0 -58.4 -0.5 0 6");
		context.waitTicks(20);
		act(server, m -> {
			if (m instanceof Brawler brawler) {
				brawler.attack();
			}
		});
		context.waitTicks(10);
		context.takeScreenshot(prefix + "3_attack");
		context.waitTicks(30);
		act(server, m -> {
			if (m instanceof Bulwark heavy) {
				heavy.brace();
			}
		});
		context.waitTicks(17);
		context.takeScreenshot(prefix + "4_slam_wind");
		context.waitTicks(10);
		context.takeScreenshot(prefix + "5_slam_blow");
		clear(context, server);
		// the archer and the healer
		summon(server, five[1], -1.6, 5.0, 140);
		summon(server, five[3], 1.8, 5.0, 180);
		server.runCommand("tp @p 0.0 -58.6 0.5 0 6");
		context.waitTicks(20);
		act(server, m -> {
			if (m instanceof Archer archer) {
				archer.draw();
			} else if (m instanceof Acolyte) {
				m.startAction(Action.HEAL, 20, 8);
			}
		});
		context.waitTicks(12);
		context.takeScreenshot(prefix + "6_draw_heal");
		context.waitTicks(11);
		context.takeScreenshot(prefix + "7_loosed");
		clear(context, server);
		// the guardian, seen from the side and above, against a pig
		for (int what = 0; what < 2; what++) {
			boolean art = what == 1;
			summon(server, five[4], -3.0, 7, -90);
			server.runCommand("summon minecraft:pig 3.5 -60 7 {NoAI:1b,Silent:1b,Invulnerable:1b}");
			server.runCommand("tp @p 0.5 -55.5 -2.5 0 24");
			context.waitTicks(20);
			server.runOnServer(s -> {
				Pig pig = s.overworld().getEntitiesOfClass(Pig.class, new AABB(-40, -70, -40, 40, -30, 40)).get(0);
				s.overworld().getEntitiesOfClass(Overseer.class, new AABB(-40, -70, -40, 40, -30, 40)).forEach(m -> {
					m.setTarget(pig);
					if (art) {
						m.unleash();
					} else {
						m.cut();
					}
				});
			});
			String name = prefix + (art ? "9_art_" : "8_cut_");
			context.waitTicks(art ? 16 : 10);
			context.takeScreenshot(name + "a");
			context.waitTicks(art ? 8 : 5);
			context.takeScreenshot(name + "b");
			context.waitTicks(30);
			clear(context, server);
		}
	}
}
