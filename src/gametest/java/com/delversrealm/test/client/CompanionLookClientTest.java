package com.delversrealm.test.client;

import com.delversrealm.companion.client.CompanionGeometry;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3f;

/**
 * Renders companions in a real client and saves screenshots (build/run/clientGameTest/screenshots): every job from
 * all sides, in every motion, with items in the hands, and following their owner. Also writes the vertices of the
 * models in every animation to companion_vertices.txt, which tools/check_companion_models.py compares with Blockbench.
 *
 *   DR_CLIENT_TEST=look xvfb-run -a ./gradlew runClientGameTest
 */
public class CompanionLookClientTest implements FabricClientGameTest {
	private static final int JOBS = 3;
	private static final int FOLLOW = 0;
	private static final int MINE = 2;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("look")) {
			return;
		}
		context.runOnClient(client -> dumpVertices(Path.of("companion_vertices.txt")));
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(30);
			});
			for (String cmd : new String[] {
					"time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
					"gamerule spawn_mobs false", "kill @e[type=!player]", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			for (int job = 0; job < JOBS; job++) {
				sheet(context, server, job);
			}
			items(context, server);
			motions(context, server);
			moving(context, server, 0.12, "walk");
			moving(context, server, 0.27, "run");
			following(context, server);
			petting(context, server);
			knockedOut(context, server);
			screen(context, server);
			context.runOnClient(client -> client.options.hideGui = false);
		}
	}

	/** Front, right, left and back in a row, then the top. */
	private static void sheet(ClientGameTestContext context, TestServerContext server, int job) {
		int[] yaws = {180, 90, -90, 0};
		for (int i = 0; i < yaws.length; i++) {
			summon(server, -1.75 + i * 1.5, -60, 6.0, yaws[i], job, FOLLOW, "");
		}
		server.runCommand("tp @p 0.5 -61.0 0.5 0 0");
		context.waitTicks(20);
		context.takeScreenshot("sheet_" + job + "_sides");
		clear(server);

		summon(server, 0.5, -60, 0.5, 180, job, FOLLOW, "");
		server.runCommand("tp @p 0.5 -56.8 0.5 0 90");
		context.waitTicks(10);
		context.takeScreenshot("sheet_" + job + "_top");
		clear(server);
	}

	/** A shield or torch in the other hand; armour is not drawn. An armour stand gives the scale. */
	private static void items(ClientGameTestContext context, TestServerContext server) {
		String[] gear = {
				",equipment:{offhand:{id:\"minecraft:shield\"}}",
				",equipment:{offhand:{id:\"minecraft:torch\"}}",
				",equipment:{head:{id:\"minecraft:iron_helmet\"},chest:{id:\"minecraft:iron_chestplate\"},"
						+ "legs:{id:\"minecraft:iron_leggings\"},feet:{id:\"minecraft:iron_boots\"}}"};
		for (int yaw : new int[] {180, 125, 235}) {
			for (int job = 0; job < JOBS; job++) {
				summon(server, -1.5 + job * 1.4, -60, 5, yaw, job, FOLLOW, gear[job]);
			}
			server.runCommand("summon minecraft:armor_stand 2.6 -60 5 {Rotation:[180f,0f]}");
			server.runCommand("tp @p 0.5 -60.8 -1.2 0 0");
			context.waitTicks(15);
			context.takeScreenshot("items_" + yaw);
			clear(server);
		}
	}

	/** Standing companions playing each motion, in two rows. */
	private static void motions(ClientGameTestContext context, TestServerContext server) {
		for (int job = 0; job < JOBS; job++) {
			summon(server, -1.1 + job * 1.6, -60, 5, 150, job, FOLLOW, "");
			summon(server, -1.1 + job * 1.6, -60, 8, 150, job, MINE, "");
		}
		server.runCommand("setblock 0 -57 -1 minecraft:glass");
		server.runCommand("tp @p 0.5 -58.6 -0.5 0 22");
		context.waitTicks(15);
		for (int[] shot : new int[][] {{4, 0}, {3, 1}}) {
			// front row: attack; back row: mining
			context.runOnClient(client -> companions(client, c -> {
				if (shot[1] == 0) {
					c.swing(InteractionHand.MAIN_HAND);
				}
			}));
			context.waitTicks(shot[0]);
			context.takeScreenshot("motion_attack_mine_" + shot[1]);
		}
		context.waitTicks(20);
		context.runOnClient(client -> companions(client, c -> c.motion().start(CompanionMotion.Move.HEAL)));
		context.waitTicks(9);
		context.takeScreenshot("motion_heal");
		context.waitTicks(20);
		for (int i = 0; i < 4; i++) {
			context.runOnClient(client -> companions(client, c -> c.motion().pet()));
			context.waitTicks(8);
		}
		context.takeScreenshot("motion_petted");
		clear(server);
	}

	/** Carried sideways at a given speed, which must pick the walking or the running animation. */
	private static void moving(ClientGameTestContext context, TestServerContext server, double speed, String name) {
		for (int job = 0; job < JOBS; job++) {
			summon(server, -4.2 + job * 1.7, -60, 7, -90, job, FOLLOW, "");
		}
		server.runCommand("tp @p 0.5 -60.6 0.5 0 0");
		context.waitTicks(5);
		int ticks = (int) (3.0 / speed);
		for (int i = 0; i < ticks; i++) {
			server.runCommand("execute as @e[type=delversrealm:companion,x=-50,y=-70,z=-50,dx=100,dy=30,dz=100] at @s run tp @s ~" + speed + " ~ ~");
			context.waitTicks(1);
			if (i == ticks - 4 || i == ticks - 1) {
				context.takeScreenshot("motion_" + name + "_" + (i == ticks - 1 ? 1 : 0));
			}
		}
		CompanionMotion.Move expected = name.equals("walk") ? CompanionMotion.Move.WALK : CompanionMotion.Move.RUN;
		context.runOnClient(client -> companions(client, c -> {
			if (c.motion().weight(expected, 1) < 0.9f) {
				throw new AssertionError("expected " + expected + " at speed " + c.motion().speed());
			}
		}));
		clear(server);
	}

	/** Real behaviour: they run after their owner, over a step; then fight, heal and mine. */
	private static void following(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("fill -4 -60 7 4 -60 7 minecraft:stone");
		server.runCommand("tp @p 0.5 -60 0.5 0 5");
		String owner = ",Owner:\"" + context.computeOnClient(client -> client.player.getStringUUID()) + "\"}";
		for (int job = 0; job < JOBS; job++) {
			server.runCommand("summon delversrealm:companion " + (-1.5 + job * 2) + " -60 11 {CompanionJob:" + job + owner);
		}
		boolean[] seen = watch(context, 80, "following", 16, 30);
		expect(seen, CompanionMotion.Move.JUMP);
		expect(seen, CompanionMotion.Move.RUN);
		remove(context, server);
		server.runCommand("fill -4 -60 7 4 -60 7 minecraft:air");

		// a miner with ore next to her, and a priest with a wounded warrior
		server.runCommand("setblock -1 -60 6 minecraft:coal_ore");
		server.runCommand("summon delversrealm:companion -1.5 -60 7.5 {CompanionJob:1,CompanionMode:2" + owner);
		server.runCommand("summon delversrealm:companion 0.8 -60 6 {CompanionJob:2" + owner);
		server.runCommand("summon delversrealm:companion 2.2 -60 6 {Health:5f,CompanionJob:0" + owner);
		seen = watch(context, 100, "working", 14, 20, 88);
		expect(seen, CompanionMotion.Move.HEAL);
		expect(seen, CompanionMotion.Move.MINE);
		remove(context, server);

		server.runCommand("summon delversrealm:companion 2 -60 5 {CompanionJob:0" + owner);
		server.runCommand("summon minecraft:husk 0.5 -60 6 {NoAI:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500}]}");
		seen = watch(context, 50, "fighting", 26, 40);
		expect(seen, CompanionMotion.Move.ATTACK);
		remove(context, server);
		server.runCommand("gamemode spectator @p");
	}

	/** The real thing: hold the use button on her with an empty hand. */
	private static void petting(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("tp @p 0.5 -60 0.5 0 25");
		String owner = ",Owner:\"" + context.computeOnClient(client -> client.player.getStringUUID()) + "\"}";
		server.runCommand("summon delversrealm:companion 0.5 -60 2.5 {Rotation:[0f,0f],CompanionJob:2,CompanionMode:1" + owner);
		context.waitTicks(20);
		context.getInput().holdKey(options -> options.keyUse);
		boolean[] seen = watch(context, 50, "petting", 20, 40);
		context.getInput().releaseKey(options -> options.keyUse);
		expect(seen, CompanionMotion.Move.PETTED);
		context.runOnClient(client -> companions(client, c -> {
			if (c.getMode() != com.delversrealm.companion.CompanionMode.STAY) {
				throw new AssertionError("petting must not change the mode");
			}
		}));
		context.waitTicks(30);
		context.runOnClient(client -> companions(client, c -> {
			if (c.motion().weight(CompanionMotion.Move.PETTED, 1) > 0) {
				throw new AssertionError("petting should have ended");
			}
		}));
		remove(context, server);
		server.runCommand("gamemode spectator @p");
	}

	/** A blow knocks each of them out; holding a feather and using it brings her back. */
	private static void knockedOut(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("clear @p");
		String owner = ",Owner:\"" + context.computeOnClient(client -> client.player.getStringUUID()) + "\"}";
		for (int job = 0; job < JOBS; job++) {
			server.runCommand("summon delversrealm:companion " + (-1.5 + job * 2) + " -60 4 {CompanionJob:" + job + ",CompanionMode:1,Rotation:[90f,0f],CustomNameVisible:1b,CustomName:\"" + new String[] {"Lina", "Sierra", "Mia"}[job] + "\"" + owner);
		}
		server.runCommand("tp @p 0.5 -59 0.5 0 30");
		context.waitTicks(20);
		server.runCommand("execute as @e[type=delversrealm:companion] run damage @s 1000 minecraft:generic");
		context.waitTicks(220); // let the chat messages go
		server.runCommand("gamemode spectator @p");
		context.runOnClient(client -> client.options.hideGui = false);
		server.runCommand("tp @p 0.5 -60 -1.2 0 9");
		context.waitTicks(10);
		context.takeScreenshot("knocked_out");
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("tp @p 0.5 -59.0 4.0 0 90");
		context.waitTicks(10);
		context.takeScreenshot("knocked_out_top");
		context.runOnClient(client -> client.options.hideGui = false);
		server.runCommand("gamemode creative @p");
		context.runOnClient(client -> companions(client, c -> {
			if (!c.isDowned()) {
				throw new AssertionError("should be knocked out");
			}
		}));
		server.runCommand("item replace entity @p weapon.mainhand with delversrealm:revival_feather");
		server.runCommand("tp @p 0.5 -60 2.3 0 35");
		context.waitTicks(20);
		context.takeScreenshot("knocked_out_close");
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(30);
		context.takeScreenshot("revived");
		context.runOnClient(client -> {
			int[] standing = new int[1];
			companions(client, c -> standing[0] += c.isDowned() ? 0 : 1);
			if (standing[0] != 1) {
				throw new AssertionError("the one in front should be back on her feet, standing " + standing[0]);
			}
			client.options.hideGui = true;
		});
		remove(context, server);
		server.runCommand("gamemode spectator @p");
	}

	/** The real equipment screen, for each job: sneak and use her with an empty hand. */
	private static void screen(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = false);
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("give @p minecraft:iron_chestplate");
		server.runCommand("give @p minecraft:cooked_beef 5");
		context.waitTicks(200); // let the recipe and advancement pop-ups go
		context.getInput().pressKey(options -> options.keyHotbarSlots[8]); // an empty hand
		server.runCommand("tp @p 0.5 -60 0.5 0 25");
		String owner = ",Owner:\"" + context.computeOnClient(client -> client.player.getStringUUID()) + "\"}";
		for (int job = 0; job < JOBS; job++) {
			server.runCommand("summon delversrealm:companion 0.5 -60 2.5 {Rotation:[180f,0f],CompanionMode:1,CompanionJob:" + job
					+ ",CustomName:\"" + new String[] {"リナ [戦士]", "シエラ [鉱夫]", "ミア [僧侶]"}[job] + "\",equipment:{head:{id:\"minecraft:golden_helmet\"},offhand:{id:\"minecraft:shield\"}},"
					+ "CompanionBackpack:[{id:\"minecraft:apple\",count:3},{id:\"minecraft:torch\",count:16}],CompanionPerkRest:9000,CompanionLevel:" + new int[] {7, 12, 20}[job] + ",CompanionXp:45" + owner);
			context.waitTicks(15);
			context.getInput().holdKey(options -> options.keyShift);
			context.waitTicks(3);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitFor(client -> client.screen instanceof com.delversrealm.companion.client.CompanionScreen, 100);
			context.getInput().releaseKey(options -> options.keyShift);
			context.getInput().setCursorPos(360, 160); // near the picture, so that she faces the front
			context.waitTicks(10);
			context.takeScreenshot("screen_" + job);
			// the way to the next level, and one of the effects still to come
			context.getInput().setCursorPos(600, 90);
			context.waitTicks(3);
			context.takeScreenshot("screen_" + job + "_xp");
			context.getInput().setCursorPos(540, job == 2 ? 404 : 296);
			context.waitTicks(3);
			context.takeScreenshot("screen_" + job + "_perk");
			context.setScreen(() -> null);
			context.waitTicks(5);
			remove(context, server);
		}
		server.runCommand("gamemode spectator @p");
		context.runOnClient(client -> client.options.hideGui = true);
	}

	/** Which moves the companions fully went into during some ticks; takes screenshots at the given ones. */
	private static boolean[] watch(ClientGameTestContext context, int ticks, String name, int... shots) {
		boolean[] seen = new boolean[CompanionMotion.Move.values().length];
		float[] fastest = new float[1];
		for (int i = 0; i < ticks; i++) {
			context.waitTicks(1);
			context.runOnClient(client -> companions(client, c -> {
				fastest[0] = Math.max(fastest[0], c.motion().speed());
				for (CompanionMotion.Move move : CompanionMotion.Move.values()) {
					seen[move.ordinal()] |= c.motion().weight(move, 1) > 0.9f;
				}
			}));
			for (int shot : shots) {
				if (shot == i) {
					context.takeScreenshot(name + "_" + i);
				}
			}
		}
		System.out.println("WATCH " + name + " " + java.util.Arrays.toString(seen) + " top speed " + fastest[0]);
		return seen;
	}

	private static void expect(boolean[] seen, CompanionMotion.Move move) {
		if (!seen[move.ordinal()]) {
			throw new AssertionError("no companion played " + move);
		}
	}

	private static void companions(Minecraft client, Consumer<CompanionEntity> action) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof CompanionEntity companion && companion.getY() > -100) {
				action.accept(companion);
			}
		}
	}

	private static void dumpVertices(Path file) {
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
			for (String job : new String[] {"warrior", "miner", "priest"}) {
				CompanionGeometry geometry = CompanionGeometry.load(job);
				dumpPose(out, job, "none", 0, geometry.root());
				for (String animation : geometry.animations()) {
					for (int i = 0; i <= 8; i++) {
						long millis = Math.round(geometry.length(animation) * 1000 * i / 8.0);
						geometry.root().getAllParts().forEach(ModelPart::resetPose);
						geometry.animation(animation, (part, channel) -> true).apply(millis, 1.0f);
						dumpPose(out, job, animation, millis, geometry.root());
					}
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void dumpPose(PrintWriter out, String job, String animation, long millis, ModelPart root) {
		out.println("pose " + job + " " + animation + " " + millis);
		root.visit(new PoseStack(), (pose, path, index, cube) -> {
			for (ModelPart.Polygon polygon : cube.polygons) {
				for (ModelPart.Vertex v : polygon.vertices()) {
					Vector3f p = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
					out.printf(Locale.ROOT, "%.3f %.3f %.3f %.3f %.3f%n", p.x * 16, p.y * 16, p.z * 16, v.u() * 128, v.v() * 128);
				}
			}
		});
	}

	private static void summon(TestServerContext server, double x, double y, double z, int yaw, int job, int mode, String extra) {
		server.runCommand("summon delversrealm:companion " + x + " " + y + " " + z + " {NoAI:1b,Rotation:[" + yaw + "f,0f],CompanionJob:"
				+ job + ",CompanionMode:" + mode + extra + "}");
	}

	/** For companions with an owner, who would come back from where {@link #clear} sends the others. */
	private static void remove(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
		server.runCommand("kill @e[type=item]");
	}

	private static void clear(TestServerContext server) {
		server.runCommand("tp @e[type=!player] 0 -200 0");
	}
}
