package com.delversrealm.test.client;

import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.KingAxe;
import com.delversrealm.item.ModItems;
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
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * The axe of the withered king with the real keys, with screenshots.
 *
 *   DR_CLIENT_TEST=axe xvfb-run -a ./gradlew runClientGameTest
 */
public class KingAxeClientTest implements FabricClientGameTest {
	private static boolean abyssal;
	private static final int FIRST_ID = 940_000;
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
		for (String suite : new String[] {"axe", "abyssal_axe"}) { // and with all the souls it takes
			if (CavernsClientTest.enabled(suite)) {
				abyssal = !suite.equals("axe");
				run(context);
			}
		}
	}

	/** What one blow does. */
	private static float attack() {
		return abyssal ? 21.6f : 18.0f;
	}

	private static ItemStack axe() {
		ItemStack axe = new ItemStack(ModItems.WITHERED_KING_AXE);
		return abyssal ? AbyssalClientTest.filled(axe) : axe;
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
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "king" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(at(i), YAWS[i], 0.0f);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, axe());
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("axe_idle");
		play(context, server, "cleave1", WeaponMotionPayload.CLEAVE1, 3, 8, 10, 12, 15);
		play(context, server, "cleave2", WeaponMotionPayload.CLEAVE2, 6, 9, 11, 13);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SPIN));
		pictures(context, "spin", 5, 8, 10, 13, 16, 19, 22);
		play(context, server, "spin_end", WeaponMotionPayload.SPIN_END, 1, 3, 5, 7, 12);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.ROOT_BIND));
		pictures(context, "root_bind", 5, 10, KingAxe.ROOT_BLOW);
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.ROOT, at(i).add(ahead(i).scale(0.5)), at(i).add(ahead(i).scale(5.5)), YAWS[i], 1.0f, 0));
		pictures(context, "root_run", 1, 3, 6, 10, 14);
		context.waitTicks(20);
		play(context, server, "guard_break", WeaponMotionPayload.GUARD_BREAK, 9, 15, 17, 18, 21, 25);
		context.waitTicks(20);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.AXE_THROW));
		pictures(context, "throw", 5, 8);
		fly(server, 1.0f);
		pictures(context, "thrown", 0, 2, 4, 9, 19, 29, 35, 36, 37, 38, 40, 44, 50);
		context.waitTicks(20);
		// roots around those who are held: of the size of a human, and larger
		toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.ROOTS, at(i), at(i), 0.0f, i == 0 ? 1.7f : 1.0f, FIRST_ID + i));
		pictures(context, "roots", 3, 9, 30, 56, 62, 69);
		context.waitTicks(20);
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> ((RemotePlayer) p).setMainArm(HumanoidArm.LEFT)));
		context.waitTicks(10);
		context.takeScreenshot("axe_left_handed");
		play(context, server, "left_handed_cleave1", WeaponMotionPayload.CLEAVE1, 10, 12);
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SPIN));
		pictures(context, "left_handed_spin", 14, 18, 22);
		play(context, server, "left_handed_spin_end", WeaponMotionPayload.SPIN_END, 3, 5);
		context.runOnClient(client -> {
			for (int i = 0; i < YAWS.length; i++) {
				client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(10);
	}

	/** All of them throw their axe, but only for a short way: they stand close to each other. */
	private static void fly(TestServerContext server, float width) {
		toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN_AXE, at(i).add(0.0, 1.75, 0.0).add(ahead(i).scale(1.93)), ahead(i).scale(4.0), 0.8f * width,
				HammerThrow.Kind.AXE.throwTicks() + 18));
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
			context.takeScreenshot("axe_" + name + "_" + (time < 10 ? "0" : "") + time);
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
		server.runOnServer(s -> player(s).getInventory().setItem(0, axe()));
		String[] items = {"withered_king_axe", "king_axe_head", "king_axe_vortex", "king_axe_haft", "ash_ember", "royal_crest", "pale_heartwood", "umbral_crystal"};
		for (int i = 0; i < items.length; i++) {
			server.runCommand("item replace entity @p inventory." + i + " with delversrealm:" + items[i]);
		}
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = view.isFirstPerson() ? "own" : "behind";
			stage(context, server, 2.8, view);
			context.takeScreenshot("axe_" + name + "_idle");
			// the left click
			float before = health(server);
			context.getInput().holdKey(options -> options.keyAttack);
			shots(context, name + "_cleaves", 4, 9, 11, 13, 16, 24, 31, 33, 35, 37);
			context.getInput().releaseKey(options -> options.keyAttack);
			context.waitTicks(30);
			float hits = (before - health(server)) / attack();
			check(Math.abs(hits - 2.0f) < 0.05f, "two swings: " + hits);
			// the use key: round and round
			stage(context, server, 2.8, view);
			before = health(server);
			context.getInput().holdKey(options -> options.keyUse);
			shots(context, name + "_spin", 4, 8, 11, 13, 15, 17, 19, 21, 23, 25, 27, 30);
			context.getInput().releaseKey(options -> options.keyUse);
			shots(context, name + "_slows", 6, 8, 10, 12, 14, 17, 21, 26);
			context.waitTicks(20);
			hits = (before - health(server)) / (attack() * KingAxe.SPIN_FORCE);
			// a picture takes a moment of its own, so it may be one turn more; KingAxeTests counts them exactly
			check(hits > 2.95f && hits < 5.05f && Math.abs(hits - Math.round(hits)) < 0.05f, "a few turns and the last one: " + hits);
			check(context.computeOnClient(client -> !com.delversrealm.item.Technique.SPIN.ready(client.player)), "takes a rest");
			// R: the root
			stage(context, server, 5.0, view);
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_R);
			shots(context, name + "_root", 6, 11, 14, 16, 18, 20, 24, 34, 60, 78, 86);
			check(Math.abs(before - health(server) - attack() * KingAxe.ROOT_FORCE) < 0.3f, "the root hurts: " + (before - health(server)));
			context.takeScreenshot("axe_" + name + "_waits");
			// Z: the guard
			stage(context, server, 2.8, view);
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			shots(context, name + "_guard", 8, 13, 16, 18, 19, 21, 24, 28, 34);
			check(Math.abs(before - health(server) - attack() * KingAxe.GUARD_FORCE) < 0.3f, "the blow: " + (before - health(server)));
			// B: the throw
			stage(context, server, 7.0, view);
			before = health(server);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			shots(context, name + "_throw", 5, 9, 11, 13, 16, 20, 25, 30, 35, 40, 45, 47, 48, 49, 50, 51, 53, 57, 62);
			context.waitTicks(10);
			hits = (before - health(server)) / (attack() * 0.8f);
			check(Math.abs(hits - 2.0f) < 0.05f, "out and back: " + hits);
			context.waitTicks(60);
		}
		// it goes round until the key is let go, and no longer than it may
		stage(context, server, 2.8, CameraType.THIRD_PERSON_BACK);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(100);
		check(context.computeOnClient(client -> com.delversrealm.item.Techniques.isBusy(client.player)), "still going round");
		context.waitTicks(50);
		check(context.computeOnClient(client -> !com.delversrealm.item.Techniques.isBusy(client.player)), "over, though the key is still held");
		context.getInput().releaseKey(options -> options.keyUse);
		check(Math.abs(server.computeOnServer(s -> player(s).getAttributeValue(Attributes.ATTACK_DAMAGE)) - attack()) < 0.01, "attack");
		check(!server.computeOnServer(s -> player(s).hasEffect(MobEffects.SLOWNESS)), "nobody slows the player");
		context.waitTicks(80);
		server.runCommand("kill @e[type=!minecraft:player]"); // it would stand before the camera
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		context.takeScreenshot("axe_front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		context.waitTicks(20);
		context.takeScreenshot("axe_own_left_handed");
		context.getInput().holdKey(options -> options.keyAttack);
		shots(context, "own_left_handed_cleave", 11, 13);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(30);
		context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
			client.setScreen(new InventoryScreen(client.player));
		});
		context.getInput().setCursorPos(4, 4);
		context.waitTicks(10);
		context.takeScreenshot("axe_inventory");
		context.runOnClient(client -> client.setScreen(null));
	}
}
