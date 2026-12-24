package com.delversrealm.test.client;

import com.delversrealm.item.MistBow;
import com.delversrealm.item.ModItems;
import com.delversrealm.network.BowPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.IntFunction;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The mist longbow with the real keys, with screenshots.
 *
 *   DR_CLIENT_TEST=bow xvfb-run -a ./gradlew runClientGameTest
 */
public class MistBowClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 930_000;
	private static final float[] YAWS = {180.0f, 90.0f, -90.0f, 0.0f};

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("bow")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p", "difficulty normal",
					"fill -14 -61 -14 14 -61 14 minecraft:smooth_stone"}) {
				server.runCommand(cmd);
			}
			others(context, server);
			own(context, server);
		}
	}

	// ------------------------------------------------------------------ as others see it

	/** From the front, from their right and left, and from behind. */
	private static void others(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.0 -59 -8.5 0 14");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < YAWS.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "archer" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(at(i), YAWS[i], 0.0f);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MIST_LONGBOW));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("bow_idle");
		play(context, server, "swipe1", WeaponMotionPayload.SWIPE1, 2, 3, 5);
		play(context, server, "swipe2", WeaponMotionPayload.SWIPE2, 2, 3, 5);
		using(context, true);
		pictures(context, "draw", 2, 5, 9, 14, 19, 26);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SHOOT));
		arrows(server, BowPayload.SHOT);
		using(context, false);
		pictures(context, "shoot", 0, 1, 3, 6);
		context.waitTicks(20);
		// let go halfway
		using(context, true);
		context.waitTicks(9);
		using(context, false);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SHOOT));
		pictures(context, "halfway", 0, 1, 2);
		context.waitTicks(20);
		technique(context, server, "rain", WeaponMotionPayload.RAIN, MistBow.RAIN_SHOT, BowPayload.RAIN_SHOT, 5, 10, 13, 15, 18, 25);
		technique(context, server, "backstep", WeaponMotionPayload.BACKSTEP, MistBow.LEAP_SHOT, BowPayload.BACKSTEP_SHOT, 3, 5, 8, 10, 12, 15);
		technique(context, server, "mist_shot", WeaponMotionPayload.MIST_SHOT, MistBow.MIST_SHOT, BowPayload.MIST_SHOT, 4, 8, 13, 16, 19);
		server.runCommand("tp @p 0.0 -57 -8.5 0 24");
		context.waitTicks(4);
		toAll(server, i -> new BowPayload(FIRST_ID, i == 0 ? BowPayload.RAIN : BowPayload.MIST, 0, new Vec3(i == 0 ? 4.0 : -4.0, -60.0, 0.0), i == 0 ? MistBow.RAIN_LASTS : i == 1 ? MistBow.MIST_LASTS : 0));
		pictures(context, "fields", 3, 8, 14, 30, 58, 64, 100, 136, 144);
		context.waitTicks(20);
		server.runCommand("tp @p 0.0 -59 -8.5 0 14");
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> ((RemotePlayer) p).setMainArm(HumanoidArm.LEFT)));
		context.waitTicks(10);
		context.takeScreenshot("bow_left_handed");
		play(context, server, "left_handed_swipe1", WeaponMotionPayload.SWIPE1, 3);
		using(context, true);
		pictures(context, "left_handed_draw", 20);
		using(context, false);
		context.runOnClient(client -> {
			for (int i = 0; i < YAWS.length; i++) {
				client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(10);
	}

	private static Vec3 at(int i) {
		return new Vec3(6.0 - i * 4.0, -60.0, 0.0);
	}

	private static Vec3 ahead(int i) {
		return Vec3.directionFromRotation(0.0f, YAWS[i]);
	}

	/** The server tells the clients that somebody uses what they hold by a flag; these players are on no server. */
	private static void using(ClientGameTestContext context, boolean now) {
		context.runOnClient(client -> {
			try {
				var field = LivingEntity.class.getDeclaredField("DATA_LIVING_ENTITY_FLAGS");
				field.setAccessible(true);
				@SuppressWarnings("unchecked")
				var flags = (EntityDataAccessor<Byte>) field.get(null);
				for (int i = 0; i < YAWS.length; i++) {
					client.level.getEntity(FIRST_ID + i).getEntityData().set(flags, (byte) (now ? 1 : 0));
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static void arrows(TestServerContext server, int what) {
		toAll(server, i -> new BowPayload(FIRST_ID + i, what, 1, at(i).add(0.0, 1.3, 0.0).add(ahead(i).scale(9.0)), 0));
	}

	private static void technique(ClientGameTestContext context, TestServerContext server, String name, int motion, int shot, int what, int... times) {
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, motion));
		context.waitTicks(1);
		int now = 0;
		for (int time : times) {
			if (now < shot && time >= shot) {
				context.waitTicks(shot - now);
				now = shot;
				arrows(server, what);
			}
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("bow_" + name + "_" + (time < 10 ? "0" : "") + time);
		}
		context.waitTicks(30);
	}

	private static void play(ClientGameTestContext context, TestServerContext server, String name, int motion, int... times) {
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, motion));
		pictures(context, name, times);
		context.waitTicks(20);
	}

	private static void pictures(ClientGameTestContext context, String name, int... times) {
		context.waitTicks(1);
		shots(context, name, times);
	}

	private static void shots(ClientGameTestContext context, String name, int... times) {
		int now = 0;
		for (int time : times) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("bow_" + name + "_" + (time < 10 ? "0" : "") + time);
		}
	}

	private static void toAll(TestServerContext server, IntFunction<CustomPacketPayload> payload) {
		server.runOnServer(s -> {
			for (int i = 0; i < YAWS.length; i++) {
				ServerPlayNetworking.send(player(s), payload.apply(i));
			}
		});
	}

	// ------------------------------------------------------------------ the player themselves

	private static LivingEntity husk(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player(server).getBoundingBox().inflate(40.0)).get(0);
	}

	private static float health(TestServerContext server) {
		return server.computeOnServer(s -> husk(s).getHealth());
	}

	private static double z(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.getZ());
	}

	/** A dummy so far ahead, facing the player, and the player where they started. */
	private static void stage(ClientGameTestContext context, TestServerContext server, double away, CameraType view) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -4.5 0 3");
		server.runCommand("summon minecraft:husk 0.5 -60 " + (-4.5 + away) + " {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},"
				+ "{id:\"minecraft:knockback_resistance\",base:1},{id:\"minecraft:armor\",base:0}],Health:1024f}");
		context.runOnClient(client -> client.options.setCameraType(view));
		context.waitTicks(25);
	}

	private static void own(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:mist_longbow");
		String[] items = {"mist_longbow", "mist_string", "mist_pearl", "mist_limbs", "mist_thread", "sentinel_gear", "warden_core", "sun_iron"};
		for (int i = 0; i < items.length; i++) {
			server.runCommand("item replace entity @p inventory." + i + " with delversrealm:" + items[i]);
		}
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = view.isFirstPerson() ? "own" : "behind";
			stage(context, server, 9.0, view);
			context.takeScreenshot("bow_" + name + "_idle");
			float before = health(server);
			context.getInput().holdKey(options -> options.keyUse);
			shots(context, name + "_draw", 3, 6, 10, 14, 20, 28);
			context.getInput().releaseKey(options -> options.keyUse);
			shots(context, name + "_shoot", 1, 2, 3, 4, 6, 8, 12);
			context.waitTicks(10);
			float shot = before - health(server);
			check(shot > 15.2f && shot < 15.6f, "drawn all the way: " + shot);
			// let go halfway
			before = health(server);
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(11);
			context.getInput().releaseKey(options -> options.keyUse);
			shots(context, name + "_halfway", 1, 2, 3);
			context.waitTicks(20);
			shot = before - health(server);
			check(shot > 5.0f && shot < 12.0f, "a weaker one: " + shot);
			// too early
			before = health(server);
			context.getInput().holdKey(options -> options.keyUse);
			context.waitTicks(2); // the server may count one more
			context.getInput().releaseKey(options -> options.keyUse);
			shots(context, name + "_too_early", 1, 2, 4);
			context.waitTicks(15);
			check(health(server) == before, "no arrow yet");
			// R: the rain
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			shots(context, name + "_rain", 5, 10, 14, 16, 18, 22, 30, 45, 70);
			context.waitTicks(40);
			float rain = before - health(server);
			check(rain > 21.8f && rain < 22.4f, "seven times: " + rain);
			// Z: the leap back
			before = health(server);
			double from = z(context);
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			shots(context, name + "_backstep", 3, 5, 7, 9, 11, 12, 14, 16, 20);
			context.waitTicks(25);
			double leapt = from - z(context);
			check(leapt > 2.8 && leapt < 3.9, "about three blocks and a quarter back: " + leapt);
			check(Math.abs(server.computeOnServer(s -> player(s).getZ()) - z(context)) < 0.1, "on the server too");
			shot = before - health(server);
			check(shot > 11.0f && shot < 11.4f, "with a shot: " + shot);
			// B: the mist
			stage(context, server, 7.0, view);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			shots(context, name + "_mist", 5, 10, 15, 17, 19, 22, 30, 60);
			check(server.computeOnServer(s -> husk(s).hasEffect(MobEffects.SLOWNESS)), "the husk is slow");
			context.takeScreenshot("bow_" + name + "_waits");
			context.waitTicks(110);
			// the left click
			stage(context, server, 2.4, view);
			before = health(server);
			context.getInput().holdKey(options -> options.keyAttack);
			shots(context, name + "_swipes", 2, 3, 5, 9, 11, 12, 14, 20);
			context.getInput().releaseKey(options -> options.keyAttack);
			context.waitTicks(20);
			check(before - health(server) >= 2 * 4.8f, "swipes: " + (before - health(server)));
			context.waitTicks(200); // the longest wait
		}
		server.runCommand("kill @e[type=!minecraft:player]"); // it would stand before the camera
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		context.takeScreenshot("bow_front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		context.waitTicks(20);
		context.takeScreenshot("bow_own_left_handed");
		context.getInput().holdKey(options -> options.keyUse);
		shots(context, "own_left_handed_draw", 22);
		context.getInput().releaseKey(options -> options.keyUse);
		shots(context, "own_left_handed_shoot", 2);
		context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
			client.setScreen(new InventoryScreen(client.player));
		});
		context.getInput().setCursorPos(4, 4);
		context.waitTicks(10);
		context.takeScreenshot("bow_inventory");
		context.runOnClient(client -> client.setScreen(null));
	}
}
