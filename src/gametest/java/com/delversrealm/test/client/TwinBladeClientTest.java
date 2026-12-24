package com.delversrealm.test.client;

import com.delversrealm.client.weapon.HeldWeapon;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.TechniqueShowPayload;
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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The sand king's twin blades with the real keys, with screenshots.
 *
 *   DR_CLIENT_TEST=twin xvfb-run -a ./gradlew runClientGameTest
 */
public class TwinBladeClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 920_000;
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
		if (!CavernsClientTest.enabled("twin")) {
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
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "twin" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(at(i), YAWS[i], 0.0f);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SAND_KING_TWINBLADES));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("twin_idle");
		// near enough to see both blades
		server.runCommand("tp @p 0.0 -59.6 -3.2 0 14");
		context.waitTicks(5);
		context.takeScreenshot("twin_near_idle");
		play(context, server, "near_slash2", WeaponMotionPayload.TWIN2, 3);
		play(context, server, "near_flurry", WeaponMotionPayload.FRENZY, 22);
		server.runCommand("tp @p 0.0 -59 -8.5 0 14");
		context.waitTicks(5);
		play(context, server, "slash1", WeaponMotionPayload.TWIN1, 2, 3, 5);
		play(context, server, "slash2", WeaponMotionPayload.TWIN2, 2, 3, 5);
		play(context, server, "slash3", WeaponMotionPayload.TWIN3, 2, 3, 5);
		play(context, server, "slash4", WeaponMotionPayload.TWIN4, 2, 3, 5);
		play(context, server, "vanish", WeaponMotionPayload.VANISH, 2, 3);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.APPEAR, at(i), at(i), YAWS[i], 1.0f, 0));
		play(context, server, "backstab", WeaponMotionPayload.BACKSTAB, 1, 3, 5);
		play(context, server, "flurry", WeaponMotionPayload.FRENZY, 3, 5, 8, 10, 14, 21, 24, 26);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.CLOUD, at(i), at(i), YAWS[i], 1.0f, 40));
		play(context, server, "sandstorm", WeaponMotionPayload.SANDSTORM, 4, 7, 10, 14, 30, 47);
		play(context, server, "throw", WeaponMotionPayload.BLADES, 3, 5);
		for (int kind : new int[] {HammerPayload.THROWN_SUN, HammerPayload.THROWN_WIND}) {
			float side = kind == HammerPayload.THROWN_SUN ? 1.5f : -1.5f;
			toAll(server, i -> new HammerPayload(FIRST_ID + i, kind, at(i).add(0.0, 0.7, 0.0).add(ahead(i).scale(1.65)), ahead(i).scale(5.0), side, 24));
		}
		pictures(context, "away", 1, 4, 8, 12, 18, 23, 24, 25, 26, 28, 32);
		context.waitTicks(20);
		check(hands(context, FIRST_ID), "both blades are back");
		everyone(context, other -> other.setMainArm(HumanoidArm.LEFT));
		context.waitTicks(10);
		context.takeScreenshot("twin_left_handed");
		play(context, server, "left_handed_slash1", WeaponMotionPayload.TWIN1, 3);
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

	/** Whether that player has a blade in either hand. */
	private static boolean hands(ClientGameTestContext context, int id) {
		return context.computeOnClient(client -> {
			AbstractClientPlayer player = (AbstractClientPlayer) client.level.getEntity(id);
			AvatarRenderState state = (AvatarRenderState) client.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1.0f);
			HeldWeapon weapon = state.getData(HeldWeapon.KEY);
			return weapon != null && !weapon.item().isEmpty() && !weapon.other().isEmpty();
		});
	}

	private static void play(ClientGameTestContext context, TestServerContext server, String name, int motion, int... times) {
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, motion));
		pictures(context, name, times);
		context.waitTicks(motion == WeaponMotionPayload.BLADES ? 1 : Math.max(6, 40 - times[times.length - 1]));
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
			context.takeScreenshot("twin_" + name + "_" + (time < 10 ? "0" : "") + time);
		}
	}

	private static void everyone(ClientGameTestContext context, java.util.function.Consumer<RemotePlayer> action) {
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> action.accept((RemotePlayer) p)));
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
		return server.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Husk.class, player(server).getBoundingBox().inflate(30.0)).get(0);
	}

	private static float health(TestServerContext server) {
		return server.computeOnServer(s -> husk(s).getHealth());
	}

	/** A dummy so far ahead, facing the player, and the player where they started. */
	private static void stage(ClientGameTestContext context, TestServerContext server, double away, CameraType view) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -4.5 0 8");
		server.runCommand("summon minecraft:husk 0.5 -60 " + (-4.5 + away) + " {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},"
				+ "{id:\"minecraft:knockback_resistance\",base:1},{id:\"minecraft:armor\",base:0}],Health:1024f}");
		context.runOnClient(client -> client.options.setCameraType(view));
		context.waitTicks(25);
	}

	private static void own(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:sand_king_twinblades");
		String[] items = {"sand_king_twinblades", "sand_blades", "sand_guards", "sand_hilts", "tomb_steel", "sentinel_gear", "warden_core", "sun_iron"};
		for (int i = 0; i < items.length; i++) {
			server.runCommand("item replace entity @p inventory." + i + " with delversrealm:" + items[i]);
		}
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = view.isFirstPerson() ? "own" : "behind";
			stage(context, server, 2.6, view);
			context.takeScreenshot("twin_" + name + "_idle");
			float before = health(server);
			context.getInput().holdKey(options -> options.keyAttack);
			shots(context, name + "_cuts", 2, 3, 5, 9, 10, 12, 16, 17, 19, 23, 24, 26);
			context.getInput().releaseKey(options -> options.keyAttack);
			context.waitTicks(20);
			float cuts = before - health(server);
			check(cuts >= 4 * 5.5f, "at least four full cuts: " + cuts);
			// R: the flurry
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			shots(context, name + "_flurry", 3, 5, 8, 10, 14, 18, 21, 24, 26, 31);
			context.waitTicks(20);
			float flurry = before - health(server);
			check(flurry > 35.0f && flurry < 39.0f, "eight cuts and a last one: " + flurry);
			// B: both blades
			stage(context, server, 5.0, view);
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			shots(context, name + "_throw", 4, 6, 8, 12, 18, 24, 28, 30, 31, 32, 34, 38);
			context.waitTicks(20);
			check(health(server) < before - 5.0f, "the blades strike: " + (before - health(server)));
			check(server.computeOnServer(s -> !HammerThrow.isAway(player(s))), "and are back");
			// Z: the cloud
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			shots(context, name + "_sandstorm", 5, 8, 12, 18, 40);
			check(server.computeOnServer(s -> com.delversrealm.item.SandDance.isLost((Mob) husk(s))), "the husk cannot see");
			context.waitTicks(60);
			// the use key: behind the enemy
			stage(context, server, 6.0, view);
			before = health(server);
			context.getInput().pressKey(options -> options.keyUse);
			shots(context, name + "_vanish", 2, 4, 6, 8, 10, 14);
			context.waitTicks(10);
			float stab = before - health(server);
			check(stab > 17.5f && stab < 18.5f, "twice the damage, and half as much again from behind: " + stab);
			check(server.computeOnServer(s -> player(s).getZ() > husk(s).getZ() + 1.0), "the player stands behind it");
			check(context.computeOnClient(client -> client.player.getZ()) > 1.5 + 1.0, "on their own screen too");
			context.takeScreenshot("twin_" + name + "_waits");
			context.waitTicks(305); // the longest wait
		}
		// from the front, and in the inventory
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		context.takeScreenshot("twin_front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		context.waitTicks(20);
		context.takeScreenshot("twin_own_left_handed");
		context.getInput().pressKey(options -> options.keyAttack);
		shots(context, "own_left_handed_cut", 3);
		context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
			client.setScreen(new InventoryScreen(client.player));
		});
		context.getInput().setCursorPos(4, 4);
		context.waitTicks(10);
		context.takeScreenshot("twin_inventory");
		context.runOnClient(client -> client.setScreen(null));
		check(WeaponSwings.Style.TWIN.stroke(0) != null, "a style of its own");
	}
}
