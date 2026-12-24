package com.delversrealm.test.client;

import com.delversrealm.client.weapon.HeldWeapon;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunBreak;
import com.delversrealm.item.Technique;
import com.delversrealm.item.ThunderStorm;
import com.delversrealm.item.UmbralStorm;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/**
 * The techniques of the first three weapons, as others see them and with the player's own keys.
 *
 *   DR_CLIENT_TEST=techniques xvfb-run -a ./gradlew runClientGameTest
 */
public class TechniqueClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 910_000;
	private static final int SECOND = GLFW.GLFW_KEY_Z;
	private static final int THIRD = GLFW.GLFW_KEY_B;

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("techniques")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p", "difficulty normal",
					"fill -14 -61 -14 14 -61 26 minecraft:smooth_stone"}) {
				server.runCommand(cmd);
			}
			turns();
			others(context, server);
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p minecraft:regeneration infinite 4 true");
			thunder(context, server);
			sun(context, server);
			scythe(context, server);
		}
	}

	/** Whoever whirls around is in one piece at every moment of it. */
	private static void turns() {
		for (float around = -400.0f; around <= 400.0f; around += 0.5f) {
			for (float lean : new float[] {-24.0f, 0.0f, 22.0f}) {
				Matrix4f turn = new Matrix4f().rotateY((float) Math.toRadians(around)).rotateX((float) Math.toRadians(lean)).rotateZ(0.02f * lean);
				Vector3f angles = HeldWeapon.angles(turn);
				Matrix4f again = new Matrix4f().rotationZYX(angles.z, angles.y, angles.x);
				check(again.equals(turn, 0.01f), "turned by " + around + ", leaning by " + lean + ":\n" + turn + again);
			}
		}
	}

	// ------------------------------------------------------------------ as others see it

	private static void others(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.0 -60 -6.8 0 12");
		context.runOnClient(client -> client.options.hideGui = true);
		people(context, ModItems.THUNDER_SWORD);
		motion(context, server, "storm", WeaponMotionPayload.STORM, 40, 2, 4, 6, 10, 14, 18, 20, 23);
		motion(context, server, "surge", WeaponMotionPayload.SURGE, 25, 4, 7, 11);
		motion(context, server, "blink1", WeaponMotionPayload.BLINK1, 20, 1, 3, 4);
		motion(context, server, "blink2", WeaponMotionPayload.BLINK2, 20, 1, 3, 4);
		people(context, ModItems.SUN_GREATSWORD);
		motion(context, server, "fissure", WeaponMotionPayload.FISSURE, 40, 5, 9, 12, 14, 20);
		motion(context, server, "sun_gather", WeaponMotionPayload.SUN_GATHER, 0, 6, 12, 24, 44);
		motion(context, server, "sun_break", WeaponMotionPayload.SUN_BREAK, 40, 2, 5, 7, 10, 16);
		people(context, ModItems.UMBRAL_SCYTHE);
		motion(context, server, "whirl", WeaponMotionPayload.WHIRL, 0, 4, 8, 10, 12, 14);
		motion(context, server, "whirl_throw", WeaponMotionPayload.WHIRL_THROW, 40, 3, 6, 8, 12);
		motion(context, server, "umbral_gather", WeaponMotionPayload.UMBRAL_GATHER, 0, 8, 16, 40);
		motion(context, server, "great_reap", WeaponMotionPayload.GREAT_REAP, 40, 2, 4, 6, 10);
		context.runOnClient(client -> remove(client));
		// what flies, from the side
		server.runOnServer(s -> show(s, TechniqueShowPayload.SUN_CUT, new Vec3(-6.0, -58.0, 6.0), new Vec3(6.0, -58.0, 6.0), 38.0f, 1.0f, 0));
		shots(context, "tech_sun_cut", 3, 6);
		context.waitTicks(25);
		server.runOnServer(s -> show(s, TechniqueShowPayload.UMBRAL_CUT, new Vec3(-6.0, -58.5, 4.0), new Vec3(4.0, -58.5, 4.0), 0.0f, 1.0f, 0));
		shots(context, "tech_umbral_cut", 4, 8, 12, 14);
		context.waitTicks(20);
		// and from above, with the crack in the floor
		server.runCommand("fill -1 -51 -7 1 -51 -5 minecraft:barrier");
		server.runCommand("tp @p 0.0 -50 -6.0 0 50");
		context.waitTicks(10);
		server.runOnServer(s -> {
			for (int i = 0; i < SunBreak.PIECES; i++) {
				Vec3 at = new Vec3(4.0, -60.0, -2.0 + i * SunBreak.PIECE);
				show(s, TechniqueShowPayload.CRACK, at, at, 0.0f, i == 3 ? 0.6f : 1.0f, i);
			}
			show(s, TechniqueShowPayload.UMBRAL_CUT, new Vec3(-4.0, -58.5, -4.0), new Vec3(-4.0, -58.5, 4.0), 0.0f, 1.0f, 0);
		});
		shots(context, "tech_above", 3, 6, 9);
		server.runOnServer(s -> {
			for (int angle : new int[] {-56, -28, 0, 28, 56}) {
				Vec3 way = Vec3.directionFromRotation(0.0f, angle);
				show(s, TechniqueShowPayload.SHARD, new Vec3(-4.0, -58.5, 4.0).add(way.scale(1.5)), new Vec3(-4.0, -58.5, 4.0).add(way.scale(10.0)), 0.0f, 1.0f, 0);
			}
		});
		shots(context, "tech_above_shards", 4, 8);
		context.waitTicks(20);
		context.takeScreenshot("tech_above_burning");
		server.runCommand("fill -1 -51 -7 1 -51 -5 minecraft:air");
		context.waitTicks(80);
		context.runOnClient(client -> client.options.hideGui = false);
	}

	private static void show(net.minecraft.server.MinecraftServer server, int what, Vec3 at, Vec3 to, float turn, float size, int ticks) {
		ServerPlayNetworking.send(player(server), new TechniqueShowPayload(FIRST_ID, what, at, to, turn, size, ticks));
	}

	private static void remove(net.minecraft.client.Minecraft client) {
		for (int i = 0; i < 4; i++) {
			client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
		}
	}

	/** Players who exist on this client only: from the front, from their right and left, and from behind. */
	private static void people(ClientGameTestContext context, Item weapon) {
		context.runOnClient(client -> {
			remove(client);
			float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(4.8 - i * 3.2, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(20);
	}

	private static void motion(ClientGameTestContext context, TestServerContext server, String name, int motion, int after, int... times) {
		server.runOnServer(s -> {
			for (int i = 0; i < 4; i++) {
				ServerPlayNetworking.send(player(s), new WeaponMotionPayload(FIRST_ID + i, motion));
			}
		});
		context.waitTicks(1);
		shots(context, "tech_" + name, times);
		context.waitTicks(Math.max(1, after - times[times.length - 1]));
	}

	private static void shots(ClientGameTestContext context, String name, int... times) {
		int now = 0;
		for (int time : times) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot(name + "_" + (time < 10 ? "0" : "") + time);
		}
	}

	// ------------------------------------------------------------------ with the own keys

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static LivingEntity husk(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntities(EntityTypeTest.forClass(Husk.class), h -> true).get(0);
	}

	private static float lost(TestServerContext server) {
		return server.computeOnServer(s -> husk(s).getMaxHealth() - husk(s).getHealth());
	}

	private static float waits(TestServerContext server, Technique technique) {
		return server.computeOnServer(s -> technique.waiting(player(s), 0.0f));
	}

	/** One husk so far ahead, and the weapon in hand. */
	private static void stage(ClientGameTestContext context, TestServerContext server, String weapon, double z, CameraType view) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("clear @p");
		context.waitTicks(3);
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
		server.runCommand("tp @p 0.5 -60 -5.5 0 6");
		server.runCommand("summon minecraft:husk 0.5 -60 " + z
				+ " {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			client.options.setCameraType(view);
		});
		context.waitTicks(25);
	}

	private static void thunder(ClientGameTestContext context, TestServerContext server) {
		stage(context, server, "thunder_sword", -2.5, CameraType.FIRST_PERSON);
		context.takeScreenshot("tech_own_thunder_controls");
		context.getInput().pressKey(SECOND);
		shots(context, "tech_own_storm", 3, 5, 9, 13, 18, 21, 24);
		context.waitTicks(20);
		float storm = lost(server);
		check(storm > 20.0f && storm < 28.0f, "the storm: " + storm);
		check(waits(server, Technique.STORM) > 0.5f, "and then it waits");
		context.getInput().pressKey(SECOND);
		context.waitTicks(30);
		check(lost(server) < storm + 1.0f, "nothing before that is over");

		// surrounded by lightning, each press blinks once
		context.getInput().pressKey(THIRD);
		context.waitTicks(ThunderStorm.SURGE_TICKS + 3);
		context.takeScreenshot("tech_own_surge");
		context.getInput().holdKey(THIRD);
		shots(context, "tech_own_blink", 1, 2, 3, 4, 5, 6);
		context.waitTicks(20);
		context.getInput().releaseKey(THIRD);
		double z = server.computeOnServer(s -> player(s).getZ());
		check(z > -0.8 && z < -0.4, "one blink of five blocks, however long the key is held: " + z);
		check(lost(server) > storm + 4.0f, "and cuts in passing: " + (lost(server) - storm));
		double there = context.computeOnClient(client -> client.player.getZ());
		check(Math.abs(there - z) < 0.01, "both sides agree: " + there + ", " + z);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(3);
		context.takeScreenshot("tech_own_surge_behind");
		for (int i = 0; i < 3; i++) {
			context.getInput().pressKey(THIRD);
			context.waitTicks(4);
			context.takeScreenshot("tech_own_blinks");
		}
		context.waitTicks(15);
		double far = server.computeOnServer(s -> player(s).getZ());
		check(far > z + 14.0, "three more in quick succession: " + (far - z));
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	private static void sun(ClientGameTestContext context, TestServerContext server) {
		stage(context, server, "sun_greatsword", -1.5, CameraType.FIRST_PERSON);
		context.takeScreenshot("tech_own_sun_controls");
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(1);
		context.getInput().pressKey(SECOND);
		shots(context, "tech_own_fissure", 4, 9, 13, 18, 26);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(4);
		check(lost(server) > 14.0f, "the crack: " + lost(server));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(20);
		context.takeScreenshot("tech_own_fissure_burning");
		context.waitTicks(80);

		stage(context, server, "sun_greatsword", 10.5, CameraType.FIRST_PERSON);
		context.getInput().holdKey(THIRD);
		shots(context, "tech_own_sun_gather", 8, 20, SunBreak.FULL + 6);
		check(lost(server) == 0, "held, it only gathers");
		context.getInput().releaseKey(THIRD);
		shots(context, "tech_own_sun_break", 3, 6, 8, 10, 14);
		context.waitTicks(20);
		float full = lost(server);
		check(full > 20.0f && full < 32.0f, "reaches somebody 16 blocks away at full force: " + full);
		context.waitTicks(Technique.SUN_BREAK.cooldown);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		float before = lost(server);
		context.getInput().holdKeyFor(THIRD, SunBreak.FULL + 6);
		shots(context, "tech_own_sun_break_behind", 4, 6, 8, 11);
		context.waitTicks(30);
		check(lost(server) > before + 20.0f, "and once more after its wait");
	}

	private static void scythe(ClientGameTestContext context, TestServerContext server) {
		stage(context, server, "umbral_scythe", -3.5, CameraType.FIRST_PERSON);
		context.takeScreenshot("tech_own_scythe_controls");
		context.getInput().holdKey(SECOND);
		shots(context, "tech_own_whirl", 4, 8, 11, 14, 20);
		float turning = lost(server);
		check(turning > 3.5f && turning < 10.0f, "the first turns: " + turning);
		context.getInput().releaseKey(SECOND);
		context.waitTicks(4);
		shots(context, "tech_own_whirl_throw", 3, 6, 9, 14, 20);
		context.waitTicks(HammerThrow.THROW_TICKS + 45);
		check(lost(server) > turning + 10.0f, "and thrown, out and back: " + (lost(server) - turning));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(Technique.WHIRL.cooldown);
		context.getInput().holdKey(SECOND);
		context.getInput().holdKey(options -> options.keyLeft);
		shots(context, "tech_own_whirl_behind", 6, 9, 12, 15, 18);
		context.getInput().releaseKey(options -> options.keyLeft);
		context.getInput().releaseKey(SECOND);
		context.waitTicks(4);
		shots(context, "tech_own_throw_behind", 4, 8, 12, 18, 24, 30, 40, 46, 50);
		context.waitTicks(30);

		stage(context, server, "umbral_scythe", 6.5, CameraType.FIRST_PERSON);
		context.getInput().holdKey(THIRD);
		shots(context, "tech_own_umbral_gather", 8, 20, UmbralStorm.FULL + 6);
		context.getInput().releaseKey(THIRD);
		shots(context, "tech_own_great_reap", 3, 5, 7, 10, 14, 17, 20);
		context.waitTicks(25);
		float full = lost(server);
		check(full > 4.0f, "one of the five goes on: " + full);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(Technique.GREAT_REAP.cooldown);
		context.getInput().holdKeyFor(THIRD, UmbralStorm.FULL + 6);
		shots(context, "tech_own_great_reap_behind", 4, 6, 9, 13, 16, 19, 23);
		context.waitTicks(20);

		// letting go in a screen, and a swing right after a technique
		stage(context, server, "umbral_scythe", -3.5, CameraType.FIRST_PERSON);
		context.waitTicks(Technique.GREAT_REAP.cooldown);
		context.getInput().holdKey(THIRD);
		context.waitTicks(20);
		context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		context.waitTicks(20);
		check(waits(server, Technique.GREAT_REAP) > 0.8f, "a screen lets go of the key");
		context.getInput().releaseKey(THIRD);
		context.setScreen(() -> null);
		context.waitTicks(UmbralStorm.REAP_TICKS);
		float now = lost(server);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(WeaponSwings.Style.SCYTHE.pace);
		check(lost(server) > now + 5.0f, "and a swing as ever: " + (lost(server) - now));
	}
}
