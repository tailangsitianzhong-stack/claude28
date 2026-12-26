package com.delversrealm.test.client;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.SoulFire;
import com.delversrealm.network.SoulBallPayload;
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
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The soulfire staff with the real keys, with screenshots.
 *
 *   DR_CLIENT_TEST=staff xvfb-run -a ./gradlew runClientGameTest
 */
public class SoulStaffClientTest implements FabricClientGameTest {
	private static boolean abyssal;
	private static final int FIRST_ID = 960_000;
	private static final float DAMAGE = 9.0f;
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
		for (String suite : new String[] {"staff", "abyssal_staff"}) { // and with all the souls it takes
			if (CavernsClientTest.enabled(suite)) {
				abyssal = !suite.equals("staff");
				run(context);
			}
		}
	}

	private static ItemStack staff() {
		ItemStack staff = new ItemStack(ModItems.SOULFIRE_STAFF);
		return abyssal ? AbyssalClientTest.filled(staff) : staff;
	}

	private static void run(ClientGameTestContext context) {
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
		server.runCommand("tp @p 0.0 -58.5 -10 0 14");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < YAWS.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "soul" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(at(i), YAWS[i], 0.0f);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, staff());
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("staff_idle");
		for (int second = 0; second < 2; second++) {
			int what = second;
			toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, what == 0 ? WeaponMotionPayload.BOLT1 : WeaponMotionPayload.BOLT2));
			pictures(context, "bolt" + (second + 1), 2, 4);
			toAll(server, i -> new SoulBallPayload(FIRST_ID + i, what, FIRST_ID + i, at(i).add(0.0, 1.62, 0.0), ahead(i), -1));
			pictures(context, "ball" + (second + 1), 1, 2, 4);
			toAll(server, i -> new SoulBallPayload(FIRST_ID + i, SoulBallPayload.HIT, FIRST_ID + i, at(i).add(0.0, 1.62, 0.0).add(ahead(i).scale(3.5)), ahead(i), -1));
			pictures(context, "hit" + (second + 1), 2, 5);
			context.waitTicks(20);
		}
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.PILLAR));
		pictures(context, "pillar", 3, 6);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.PILLAR, at(i).add(ahead(i).scale(3.0)), at(i), YAWS[i], 1.0f, SoulFire.PILLAR_BURNS));
		pictures(context, "pillar_burns", 2, 5, 8, 10, 14, 24, 60, 73, 78);
		context.waitTicks(20);
		play(context, server, "heal", WeaponMotionPayload.HEAL, 5, 10, 14, 17, 20, 27, 34);
		play(context, server, "empower", WeaponMotionPayload.EMPOWER, 6, 10, 12, 15, 19, 26);
		play(context, server, "flame_ring", WeaponMotionPayload.FLAME_RING, 4, 8, 10, 13, 18, 21, 23, 28, 34, 38);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.MEND, at(i), at(i), 0.0f, i == 0 ? 1.5f : 1.0f, 0));
		pictures(context, "mend", 4, 10, 18);
		context.waitTicks(20);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.MIGHT, at(i), at(i), 0.0f, i == 0 ? 0.7f : 1.0f, 120));
		pictures(context, "might", 3, 8, 14, 40, 90, 114, 118);
		context.waitTicks(20);
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> ((RemotePlayer) p).setMainArm(HumanoidArm.LEFT)));
		context.waitTicks(10);
		context.takeScreenshot("staff_left_handed");
		play(context, server, "left_handed_flame_ring", WeaponMotionPayload.FLAME_RING, 8, 11, 14, 21, 25);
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
			context.takeScreenshot("staff_" + name + "_" + (time < 10 ? "0" : "") + time);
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

	/** A dummy so far ahead, facing the player, and the player where they started. */
	private static void stage(ClientGameTestContext context, TestServerContext server, double away, CameraType view) {
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("tp @p 0.5 -60 -4.5 0 3");
		server.runCommand("summon minecraft:husk 0.5 -60 " + (-4.5 + away) + " {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},"
				+ "{id:\"minecraft:knockback_resistance\",base:0.5},{id:\"minecraft:armor\",base:0}],Health:1024f}");
		context.runOnClient(client -> client.options.setCameraType(view));
		context.waitTicks(25);
	}

	private static void own(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runOnServer(s -> player(s).getInventory().setItem(0, staff()));
		String[] items = {"soulfire_staff", "soulfire_claws", "soulfire_orb", "soulfire_haft", "soul_iron", "royal_crest", "mire_fang", "umbral_crystal"};
		for (int i = 0; i < items.length; i++) {
			server.runCommand("item replace entity @p inventory." + i + " with delversrealm:" + items[i]);
		}
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = view.isFirstPerson() ? "own" : "behind";
			stage(context, server, 9.0, view);
			context.takeScreenshot("staff_" + name + "_idle");
			// the left click
			float before = health(server);
			context.getInput().holdKey(options -> options.keyAttack);
			shots(context, name + "_bolts", 3, 5, 6, 7, 9, 12, 14, 17, 18, 19, 21);
			context.getInput().releaseKey(options -> options.keyAttack);
			context.waitTicks(40);
			float hits = (before - health(server)) / DAMAGE;
			check(hits > 1.9f && hits < 4.0f, "two balls, and what the fire does: " + hits);
			// one that is not under the crosshair: the ball bends
			stage(context, server, 9.0, view);
			before = health(server);
			context.runOnClient(client -> client.player.setYRot(10.0f));
			context.getInput().pressKey(options -> options.keyAttack);
			shots(context, name + "_bends", 6, 9, 12, 14, 16);
			context.waitTicks(10);
			check(before - health(server) > DAMAGE - 0.3f, "it bends: " + (before - health(server)));
			// the use key: the pillar
			stage(context, server, 6.0, view);
			before = health(server);
			context.getInput().pressKey(options -> options.keyUse);
			shots(context, name + "_pillar", 4, 8, 11, 14, 17, 22, 40, 75, 84);
			check(before - health(server) > DAMAGE * SoulFire.PILLAR_FORCE - 0.3f, "the pillar: " + (before - health(server)));
			context.takeScreenshot("staff_" + name + "_waits");
			// R: a companion and the player are healed
			stage(context, server, 6.0, view);
			server.runOnServer(s -> {
				var companion = com.delversrealm.companion.ModEntities.COMPANION.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
				companion.snapTo(player(s).getX() + 1.2, player(s).getY(), player(s).getZ() + 2.4, 150.0f, 0.0f);
				companion.recruit(player(s), com.delversrealm.companion.CompanionJob.WARRIOR);
				companion.setNoAi(true);
				s.overworld().addFreshEntity(companion);
				companion.setHealth(2.0f);
				player(s).setHealth(6.0f);
				player(s).getFoodData().setFoodLevel(10);
			});
			context.waitTicks(5);
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			shots(context, name + "_heal", 5, 10, 14, 17, 20, 24, 28, 34, 40);
			check(server.computeOnServer(s -> player(s).getHealth()) > 6.0f + SoulFire.HEALS - 0.5f, "healed");
			check(server.computeOnServer(s -> companion(s).getHealth()) > 2.0f + SoulFire.HEALS - 0.5f, "the companion too");
			// Z: both are stronger
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			shots(context, name + "_empower", 6, 10, 13, 16, 20, 26, 40, 100);
			check(server.computeOnServer(s -> companion(s).getAttributeValue(Attributes.ATTACK_DAMAGE) > companion(s).getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * 1.29), "stronger");
			// B: the ring of fire
			stage(context, server, 3.0, view);
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			shots(context, name + "_ring", 4, 6, 8, 10, 12, 14, 17, 20, 22, 24, 27, 31, 36, 42);
			context.waitTicks(10);
			check(before - health(server) > DAMAGE * SoulFire.RING_FORCE - 0.3f, "the ring: " + (before - health(server)));
			context.waitTicks(360);
		}
		server.runCommand("kill @e[type=!minecraft:player]"); // it would stand before the camera
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		context.takeScreenshot("staff_front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		context.waitTicks(20);
		context.takeScreenshot("staff_own_left_handed");
		context.getInput().holdKey(options -> options.keyAttack);
		shots(context, "own_left_handed_bolt", 5, 7, 9);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(30);
		context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
			client.setScreen(new InventoryScreen(client.player));
		});
		context.getInput().setCursorPos(4, 4);
		context.waitTicks(10);
		context.takeScreenshot("staff_inventory");
		context.runOnClient(client -> client.setScreen(null));
	}

	private static com.delversrealm.companion.CompanionEntity companion(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntitiesOfClass(com.delversrealm.companion.CompanionEntity.class, player(server).getBoundingBox().inflate(20.0)).get(0);
	}
}
