package com.delversrealm.test.client;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.ScytheSlashPayload;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.TridentPayload;
import com.delversrealm.network.WhipPayload;
import com.delversrealm.network.WeaponMotionPayload;
import com.delversrealm.storage.ModComponents;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * How players hold and swing the thunder sword, as others and as they themselves see it, and a dash from the click to the
 * return, with screenshots.
 *
 *   DR_CLIENT_TEST=moves xvfb-run -a ./gradlew runClientGameTest     (how it looks)
 *   DR_CLIENT_TEST=controls xvfb-run -a ./gradlew runClientGameTest  (what the keys do)
 *   DR_CLIENT_TEST=keys xvfb-run -a ./gradlew runClientGameTest      (the same for the whip and the hammer)
 */
public class WeaponMotionClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 900_000;
	/** Ticks into each motion that are worth a picture. */
	private static final int[] SLASH = {1, 2, 3, 4, 6};
	private static final int[] DASH = {1, 2, 4, 5, 6, 9};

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
		boolean looks = CavernsClientTest.enabled("moves");
		boolean controls = CavernsClientTest.enabled("controls");
		boolean keys = CavernsClientTest.enabled("keys");
		if (!looks && !controls && !keys) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p", "difficulty normal",
					"fill -12 -61 -12 12 -61 12 minecraft:smooth_stone"}) {
				server.runCommand(cmd);
			}
			if (looks) {
				others(context, server);
				own(context, server);
				greatswordOthers(context, server);
				scytheOthers(context, server);
				tridentOthers(context, server);
				whipOthers(context, server);
				hammerOthers(context, server);
				hammerAimed(context, server);
			}
			if (controls) {
				switching(context, server);
				attacks(context, server, "thunder_sword", WeaponSwings.Style.THUNDER.pace);
				dash(context, server);
				attacks(context, server, "sun_greatsword", WeaponSwings.Style.SUN.pace);
				greatswordOwn(context, server);
				attacks(context, server, "umbral_scythe", WeaponSwings.Style.SCYTHE.pace);
				scytheOwn(context, server);
				attacks(context, server, "poseidon_trident", WeaponSwings.Style.TRIDENT.pace);
				tridentOwn(context, server);
			}
			if (keys) {
				whipAttacks(context, server);
				whipOwn(context, server);
				hammerAttacks(context, server);
				hammerOwn(context, server);
			}
		}
	}

	// ------------------------------------------------------------------ as others see it

	/** Players who exist on this client only: from the front, from their right and left, and from behind. */
	private static void others(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.0 -60 -5.2 0 8");
		context.runOnClient(client -> client.options.hideGui = true);
		float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
		context.runOnClient(client -> {
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				double x = 3.3 - i * 2.2;
				other.snapTo(x, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_idle");
		play(context, server, "slash", SLASH);
		play(context, server, "dash", DASH);
		everyone(context, other -> {
			for (var piece : new Object[][] {{EquipmentSlot.HEAD, Items.DIAMOND_HELMET}, {EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE},
					{EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS}, {EquipmentSlot.FEET, Items.DIAMOND_BOOTS}}) {
				other.setItemSlot((EquipmentSlot) piece[0], new ItemStack((Item) piece[1]));
			}
		});
		context.waitTicks(20);
		play(context, server, "armour", new int[] {3});
		context.waitTicks(20);
		everyone(context, other -> {
			other.setPose(Pose.CROUCHING);
			other.setShiftKeyDown(true);
		});
		context.waitTicks(5);
		context.takeScreenshot("moves_crouching");
		everyone(context, other -> {
			other.setPose(Pose.STANDING);
			other.setShiftKeyDown(false);
			other.setMainArm(HumanoidArm.LEFT);
		});
		context.waitTicks(10);
		context.takeScreenshot("moves_left_handed");
		play(context, server, "left_handed_slash", new int[] {3});
		context.runOnClient(client -> {
			for (int i = 0; i < yaws.length; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
		});
	}

	private static void everyone(ClientGameTestContext context, java.util.function.Consumer<RemotePlayer> action) {
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> action.accept((RemotePlayer) p)));
	}

	private static void play(ClientGameTestContext context, TestServerContext server, String name, int[] times) {
		if (name.equals("dash")) {
			server.runOnServer(s -> {
				for (int i = 0; i < 4; i++) {
					ServerPlayNetworking.send(player(s), new DashPayload(FIRST_ID + i, DashPayload.START, Vec3.ZERO, Vec3.ZERO));
				}
			});
			context.waitTicks(1);
		} else {
			everyone(context, other -> other.swing(InteractionHand.MAIN_HAND));
			context.waitTicks(1);
		}
		int now = 0;
		for (int time : times) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_" + name + "_" + time);
		}
		context.waitTicks(15);
	}

	// ------------------------------------------------------------------ as the player sees it

	private static void own(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:thunder_sword");
		server.runCommand("tp @p 0.0 -60 -5.2 0 0");
		context.runOnClient(client -> client.options.hideGui = false);
		context.waitTicks(30);
		context.takeScreenshot("moves_own_idle");
		context.getInput().pressKey(options -> options.keyAttack);
		int now = 0;
		for (int time : SLASH) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_own_slash_" + time);
		}
		context.waitTicks(15);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(5);
		context.takeScreenshot("moves_own_front");
		server.runCommand("gamemode survival @p");
		context.waitTicks(3);
		context.runOnClient(client -> client.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player)));
		context.waitTicks(5);
		context.takeScreenshot("moves_own_inventory");
		context.runOnClient(client -> {
			client.setScreen(null);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		context.waitTicks(15);
		context.takeScreenshot("moves_own_left_handed");
		context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
		});
		server.runCommand("item replace entity @p weapon.offhand with minecraft:shield");
		context.waitTicks(15);
		context.takeScreenshot("moves_own_with_shield");
		server.runCommand("item replace entity @p weapon.offhand with minecraft:air");
		context.waitTicks(10);
	}

	// ------------------------------------------------------------------ the sun greatsword

	private static void greatswordOthers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 0.0 -60 -6.2 0 8");
		context.runOnClient(client -> client.options.hideGui = true);
		context.runOnClient(client -> {
			float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(4.5 - i * 3.0, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SUN_GREATSWORD));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_sun_idle");
		int[][] shots = {{3, 6, 8, 11, 15}, {3, 6, 8, 11, 15}, {5, 9, 11, 13, 18}, {3, 8, 10, 14}};
		String[] names = {"swing1", "swing2", "slam", "ignite"};
		for (int motion = 0; motion < 4; motion++) {
			if (motion == 3) {
				everyone(context, other -> {
					ItemStack sword = new ItemStack(ModItems.SUN_GREATSWORD);
					sword.set(ModComponents.SUN_IGNITED, other.level().getGameTime() + 1);
					other.setItemInHand(InteractionHand.MAIN_HAND, sword);
				});
			}
			int which = motion;
			server.runOnServer(s -> {
				for (int i = 0; i < 4; i++) {
					ServerPlayNetworking.send(player(s), new WeaponMotionPayload(FIRST_ID + i, which));
				}
			});
			context.waitTicks(1);
			int now = 0;
			for (int time : shots[motion]) {
				context.waitTicks(time - now);
				now = time;
				context.takeScreenshot("moves_sun_" + names[motion] + "_" + time);
			}
			context.waitTicks(20);
		}
		context.takeScreenshot("moves_sun_burning");
		context.runOnClient(client -> {
			for (int i = 0; i < 4; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
	}

	private static long time(TestServerContext server) {
		return server.computeOnServer(s -> s.overworld().getGameTime());
	}

	private static float health(TestServerContext server) {
		return server.computeOnServer(s -> husk(s).getHealth());
	}

	/** Counts the blows that the husk takes in so many ticks (burning does not count), while clicking every {@code every} ticks (0: not at all). */
	private static int blows(ClientGameTestContext context, TestServerContext server, int ticks, int every) {
		float health = health(server);
		int blows = 0;
		long start = time(server);
		long clicked = -every;
		for (long tick = 0; tick < ticks; tick = time(server) - start) {
			if (every > 0 && tick - clicked >= every) {
				clicked = tick;
				context.getInput().pressKey(options -> options.keyAttack); // takes a tick itself
			} else {
				context.waitTicks(1);
			}
			float now = health(server);
			if (now < health - 3.0f) {
				blows++;
			}
			health = now;
		}
		return blows;
	}

	private static void block(TestServerContext server, String block) {
		server.runCommand("setblock 0 -59 -4 " + block);
	}

	private static boolean broken(TestServerContext server) {
		return server.computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -59, -4)).isAir());
	}

	/** What holds for each of the weapons: swings at a steady pace however the key is used, through grass and at blocks, which break meanwhile. */
	private static final int SECOND = org.lwjgl.glfw.GLFW.GLFW_KEY_Z;
	private static final int THIRD = org.lwjgl.glfw.GLFW.GLFW_KEY_B;

	/** How many blows fall while that key is held for so many ticks and in the {@code after} that follow. */
	private static int held(ClientGameTestContext context, TestServerContext server, int key, int ticks, int after) {
		context.getInput().holdKey(key);
		int blows = blows(context, server, ticks, 0);
		context.getInput().releaseKey(key);
		return blows + blows(context, server, after, 0);
	}

	/** Each of the whip's three strokes has its key; the flurry has to wait. Then once a lash at grass and at a block. */
	private static void whipAttacks(ClientGameTestContext context, TestServerContext server) {
		String weapon = "verdant_whip";
		target(context, server, weapon);
		context.takeScreenshot("moves_whip_own_controls");
		int lash = WeaponSwings.Style.WHIP.pace;
		context.getInput().holdKey(options -> options.keyAttack);
		int lashes = blows(context, server, 5 * lash, 0);
		context.getInput().releaseKey(options -> options.keyAttack);
		lashes += blows(context, server, 2 * lash, 0);
		check(lashes >= 5 && lashes <= 6, weapon + ": the held left click only lashes, " + lashes);
		int sweep = WeaponSwings.Style.WHIP.stroke(WeaponSwings.SECOND).length();
		int sweeps = held(context, server, SECOND, 3 * sweep, 2 * sweep);
		check(sweeps >= 3 && sweeps <= 4, weapon + ": the second key sweeps, and goes on while held, " + sweeps);
		// asked for in the middle of a lash, the flurry comes after it; and held, the next one only after its wait
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(2);
		int early = held(context, server, THIRD, WeaponSwings.FLURRY_COOLDOWN - 15, 0);
		check(early == 6, weapon + ": a lash and one flurry of five, " + early);
		context.takeScreenshot("moves_whip_own_waits");
		int late = held(context, server, THIRD, 60, 40);
		check(late == 5, weapon + ": and another one later, " + late);
		obstacles(context, server, weapon, lash);
	}

	private static void attacks(ClientGameTestContext context, TestServerContext server, String weapon, int pace) {
		target(context, server, weapon);
		int time = 5 * pace;
		context.getInput().holdKey(options -> options.keyAttack);
		int held = blows(context, server, time, 0);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(2 * pace);
		check(held >= 4 && held <= 5, weapon + ": the held key goes on at the weapon's pace, " + held + " blows in " + time + " ticks");
		check(blows(context, server, 2 * pace, 0) == 0, weapon + ": and none after letting go");
		int clicked = blows(context, server, time, 3);
		context.waitTicks(2 * pace);
		check(clicked >= 4 && clicked <= 5, weapon + ": clicking fast gives as many, " + clicked);
		obstacles(context, server, weapon, pace);
	}

	/** A husk within reach, and the weapon in hand. */
	private static void target(ClientGameTestContext context, TestServerContext server, String weapon) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
		server.runCommand("tp @p 0.5 -60 -5.5 0 10");
		server.runCommand("summon minecraft:husk 0.5 -60 -2.8 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(20);
	}

	private static void obstacles(ClientGameTestContext context, TestServerContext server, String weapon, int pace) {
		// grass in between, under the crosshair
		server.runCommand("setblock 0 -61 -4 minecraft:grass_block");
		server.runCommand("setblock 0 -60 -4 minecraft:short_grass");
		server.runCommand("tp @p 0.5 -60 -5.5 0 42");
		context.waitTicks(10);
		check(context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK),
				"looks at the grass");
		context.takeScreenshot("moves_" + weapon + "_grass");
		int through = blows(context, server, pace, pace + 1);
		check(through == 1, weapon + ": strikes while aiming at grass, " + through);
		check(server.computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -60, -4)).isAir()), weapon + ": and cuts the grass");
		server.runCommand("setblock 0 -61 -4 minecraft:smooth_stone");

		// a block under the crosshair: held, it is mined while the swings go on
		block(server, "minecraft:oak_leaves[persistent=true]");
		server.runCommand("tp @p 0.5 -60 -5.5 30 10");
		server.runCommand("tp @e[type=minecraft:husk] " + (weapon.equals("poseidon_trident") || weapon.equals("verdant_whip") ? "1.55 -60 -2.7" : "1.9 -60 -3.6")); // thrust and lash are narrow
		server.runCommand("tp @p 0.5 -60 -5.5 0 20");
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyAttack);
		int mining = blows(context, server, 2 * pace, 0);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(pace);
		check(mining >= 1, weapon + ": strikes while aiming at a block, " + mining);
		check(broken(server), weapon + ": which breaks as well");
		server.runCommand("gamemode creative @p");
		block(server, "minecraft:stone");
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(5);
		check(broken(server), weapon + ": blocks break in creative mode");
		server.runCommand("gamemode survival @p");
		server.runCommand("kill @e[type=!minecraft:player]");
		context.waitTicks(pace);
		server.runCommand("kill @e[type=!minecraft:player]"); // what they dropped
	}

	private static void greatswordOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:sun_greatsword");
		server.runCommand("item replace entity @p weapon.offhand with minecraft:torch");
		server.runCommand("tp @p 0.5 -60 -5.5 0 10");
		server.runCommand("summon minecraft:husk 0.5 -60 -2.8 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_sun_own_idle");
		context.getInput().holdKey(options -> options.keyAttack);
		int now = 0;
		for (int time : new int[] {3, 8, 14, 22, 27, 32}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_" + (time < 10 ? "0" : "") + time);
		}
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(110); // until the fire is out

		// raised for as long as the key is down, and down it comes
		float before = health(server);
		context.getInput().holdKey(options -> options.keyUse);
		now = 0;
		for (int time : new int[] {4, 9, 16, 30}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_raise_" + (time < 10 ? "0" : "") + time);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(3);
		context.takeScreenshot("moves_sun_front_raised");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		check(health(server) >= before - 1.0f, "nothing happens while it is raised");
		context.getInput().releaseKey(options -> options.keyUse);
		now = 0;
		for (int time : new int[] {2, 4, 6, 10}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_slam_" + (time < 10 ? "0" : "") + time);
		}
		context.waitTicks(20);
		float slam = before - health(server);
		check(slam > 14.0f, "the slam strikes hard: " + slam);
		check(server.computeOnServer(s -> !s.overworld().getBlockStates(new net.minecraft.world.phys.AABB(-6, -61, -10, 6, -55, 2))
				.anyMatch(b -> b.is(net.minecraft.world.level.block.Blocks.TORCH))), "no torch is placed with the other hand");

		// a full gauge, then the flames with their own key
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
		context.waitTicks(3);
		context.takeScreenshot("moves_sun_own_not_ready");
		check(server.computeOnServer(s -> SunCombo.sinceIgnited(player(s).getMainHandItem(), s.overworld().getGameTime())) < 0, "not with an empty gauge");
		server.runOnServer(s -> player(s).getMainHandItem().set(ModComponents.SUN_CHARGE, SunCombo.CHARGE_FULL));
		context.waitTicks(10);
		context.takeScreenshot("moves_sun_own_full");
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
		now = 0;
		for (int time : new int[] {3, 7, 10, 20}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_ignite_" + (time < 10 ? "0" : "") + time);
		}
		check(server.computeOnServer(s -> SunCombo.flaming(player(s).getMainHandItem(), s.overworld().getGameTime())), "set alight by its key");
		context.getInput().holdKey(options -> options.keyAttack);
		now = 0;
		for (int time : new int[] {4, 9, 27}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_flaming_" + (time < 10 ? "0" : "") + time);
		}
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(20);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(5);
		context.takeScreenshot("moves_sun_behind_flaming");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[type=minecraft:husk]");
		server.runCommand("clear @p");
	}

	// ------------------------------------------------------------------ the umbral scythe

	private static void scytheOthers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 0.0 -60 -6.2 0 12");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(4.5 - i * 3.0, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.UMBRAL_SCYTHE));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_scythe_idle");
		int[] shots = {2, 4, 5, 7, 10};
		for (int motion : new int[] {WeaponMotionPayload.REAP, WeaponMotionPayload.REAP_BACK}) {
			server.runOnServer(s -> {
				for (int i = 0; i < 4; i++) {
					ServerPlayNetworking.send(player(s), new WeaponMotionPayload(FIRST_ID + i, motion));
				}
			});
			context.waitTicks(1);
			int now = 0;
			for (int time : shots) {
				context.waitTicks(time - now);
				now = time;
				context.takeScreenshot("moves_scythe_" + (motion == WeaponMotionPayload.REAP ? "reap_" : "back_") + time);
			}
			context.waitTicks(20);
		}
		// the flying cut, seen from the side and coming
		server.runOnServer(s -> {
			ServerPlayNetworking.send(player(s), new ScytheSlashPayload(new Vec3(-5.0, -59.0, 2.0), new Vec3(5.0, -59.0, 2.0)));
			ServerPlayNetworking.send(player(s), new ScytheSlashPayload(new Vec3(0.0, -59.0, 8.0), new Vec3(0.0, -59.0, -2.0)));
		});
		context.waitTicks(3);
		context.takeScreenshot("moves_scythe_flying");
		context.waitTicks(9);
		context.takeScreenshot("moves_scythe_fading");
		context.runOnClient(client -> {
			for (int i = 0; i < 4; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(10);
	}

	/** The use key sends a cut flying to where the player aims, through whoever is there. */
	private static void scytheOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:umbral_scythe");
		server.runCommand("tp @p 0.5 -60 -5.5 0 2");
		server.runCommand("summon minecraft:husk 0.5 -60 11.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		server.runCommand("summon minecraft:cow 2.5 -60 5.5 {NoAI:1b,Silent:1b}");
		context.waitTicks(30);
		context.takeScreenshot("moves_scythe_own_idle");
		context.getInput().pressKey(options -> options.keyUse);
		int now = 0;
		for (int time : new int[] {2, 4, 6, 8, 11}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_scythe_own_" + (time < 10 ? "0" : "") + time);
		}
		context.waitTicks(20);
		float once = health(server);
		check(once < 1021.0f && once > 1016.0f, "the cut reaches an enemy 17 blocks away: " + once);
		check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypeTest.forClass(net.minecraft.world.entity.animal.cow.Cow.class), c -> true)
				.stream().allMatch(c -> c.getHealth() < c.getMaxHealth())), "and strikes the cow two blocks beside its way");

		// held, the key sends one each second
		context.getInput().holdKey(options -> options.keyUse);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(8);
		context.takeScreenshot("moves_scythe_behind");
		context.waitTicks(48);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(25);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		float cuts = (once - health(server)) / (1024.0f - once);
		check(cuts > 2.8f && cuts < 3.2f, "three cuts in three seconds: " + cuts);

		// down from a tower at somebody on the ground, and up again
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("fill 0 -60 -6 0 -53 -6 minecraft:stone");
		server.runCommand("tp @p 0.5 -52 -5.5 0 38");
		server.runCommand("summon minecraft:husk 0.5 -60 5.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(20);
		aim(context, server);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(9);
		context.takeScreenshot("moves_scythe_down");
		context.waitTicks(20);
		float down = health(server);
		check(down < 1021.0f, "the cut flies down to where the player aims: " + down);
		server.runCommand("tp @p 0.5 -60 -5.5 0 0");
		server.runCommand("tp @e[type=minecraft:husk] 0.5 -52 5.5");
		server.runCommand("data merge entity @e[type=minecraft:husk,limit=1] {NoGravity:1b}");
		server.runCommand("fill 0 -60 -6 0 -53 -6 minecraft:air");
		context.waitTicks(10);
		aim(context, server);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(9);
		context.takeScreenshot("moves_scythe_up");
		context.waitTicks(20);
		check(health(server) < down - 3.0f, "and up: " + down + " -> " + health(server));
		server.runCommand("kill @e[type=minecraft:husk]");
		server.runCommand("clear @p");
	}

	// ------------------------------------------------------------------ the trident

	private static void toOthers(TestServerContext server, java.util.function.IntFunction<net.minecraft.network.protocol.common.custom.CustomPacketPayload> payload) {
		server.runOnServer(s -> {
			for (int i = 0; i < 4; i++) {
				ServerPlayNetworking.send(player(s), payload.apply(i));
			}
		});
	}

	private static void shots(ClientGameTestContext context, String name, int... times) {
		int now = 0;
		for (int time : times) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot(name + "_" + (time < 10 ? "0" : "") + time);
		}
	}

	private static void tridentOthers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 0.0 -60 -7.2 0 12");
		float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(5.0 - i * 3.3, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POSEIDON_TRIDENT));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_trident_idle");
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.THRUST));
		context.waitTicks(1);
		shots(context, "moves_trident_thrust", 2, 4, 5, 7);
		context.waitTicks(20);
		// thrown, away, and caught again
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.THROW));
		context.waitTicks(1);
		shots(context, "moves_trident_throw", 4, 7);
		context.waitTicks(1);
		toOthers(server, i -> {
			Vec3 from = new Vec3(5.0 - i * 3.3, -58.7, 0.0).add(Vec3.directionFromRotation(0.0f, yaws[i]).scale(1.3));
			return new TridentPayload(FIRST_ID + i, TridentPayload.THROWN, from, from.add(Vec3.directionFromRotation(0.0f, yaws[i]).scale(26.0)), 0);
		});
		shots(context, "moves_trident_away", 1, 2);
		toOthers(server, i -> new TridentPayload(FIRST_ID + i, TridentPayload.STRUCK,
				new Vec3(5.0 - i * 3.3, -58.7, 0.0).add(Vec3.directionFromRotation(0.0f, yaws[i]).scale(3.6)), Vec3.ZERO, 9));
		context.waitTicks(1);
		shots(context, "moves_trident_back", 2, 5, 8, 10, 12, 15);
		context.waitTicks(20);
		toOthers(server, i -> new TridentPayload(FIRST_ID + i, TridentPayload.RUSH, Vec3.ZERO, Vec3.directionFromRotation(0.0f, yaws[i]), 0));
		context.waitTicks(1);
		shots(context, "moves_trident_rush", 3, 7, 9, 13);
		context.waitTicks(20);
		context.runOnClient(client -> {
			for (int i = 0; i < 4; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(10);
	}

	private static void whipOthers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 0.0 -58 -9.5 0 16");
		float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(5.0 - i * 3.3, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.VERDANT_WHIP));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_whip_idle");
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.LASH));
		context.waitTicks(1);
		shots(context, "moves_whip_lash", 3, 5, 7, 11);
		context.waitTicks(20);
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SWEEP));
		context.waitTicks(1);
		shots(context, "moves_whip_sweep", 4, 6, 8);
		context.waitTicks(20);
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.FLURRY));
		context.waitTicks(1);
		shots(context, "moves_whip_flurry", 5, 8, 12, 15, 20, 23);
		context.waitTicks(20);
		toOthers(server, i -> new WhipPayload(FIRST_ID + i, WhipPayload.PULL, new Vec3(5.0 - i * 3.3, -59.0, 0.0).add(Vec3.directionFromRotation(0.0f, yaws[i]).scale(6.0))));
		context.waitTicks(1);
		shots(context, "moves_whip_pull", 5, 7, 10, 13);
		context.waitTicks(20);
		toOthers(server, i -> new WhipPayload(FIRST_ID + i, WhipPayload.BIND, Vec3.ZERO));
		context.waitTicks(1);
		shots(context, "moves_whip_bind", 5, 8, 10);
		toOthers(server, i -> i == 3 ? new WhipPayload(FIRST_ID + i, WhipPayload.THORNS, new Vec3(-4.9, -60.0, 0.0), yaws[i]) : new WhipPayload(FIRST_ID + i, WhipPayload.FLY, Vec3.ZERO));
		shots(context, "moves_whip_thorns", 4, 30, 66);
		context.runOnClient(client -> {
			for (int i = 0; i < 4; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(50);
	}

	private static void whipOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:verdant_whip");
		server.runCommand("tp @p 0.5 -60 -5.5 0 5");
		server.runCommand("summon minecraft:husk 0.5 -60 3.0 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_whip_own_idle");
		context.getInput().holdKey(options -> options.keyAttack);
		shots(context, "moves_whip_own_lash", 4, 6, 8, 12);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(20);
		context.getInput().pressKey(SECOND);
		shots(context, "moves_whip_own_sweep", 5, 7, 9);
		context.waitTicks(20);
		context.getInput().pressKey(THIRD);
		shots(context, "moves_whip_own_flurry", 6, 9, 13, 16, 24, 28);
		context.waitTicks(30);
		// a small one comes to the player
		context.getInput().pressKey(options -> options.keyUse);
		shots(context, "moves_whip_own_pull", 6, 8, 11, 14, 17);
		context.waitTicks(5);
		double left = server.computeOnServer(s -> (double) husk(s).distanceTo(player(s)));
		check(left < 2.5, "the husk is pulled close: " + left);
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
		shots(context, "moves_whip_own_bind", 6, 9, 11, 15, 30, 78);
		context.waitTicks(60);
		// to a big one, up on a ledge, the player flies
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			context.runOnClient(client -> client.options.setCameraType(view));
			server.runCommand("kill @e[type=!minecraft:player]");
			server.runCommand("fill -2 -60 2 3 -58 6 minecraft:stone");
			server.runCommand("tp @p 0.5 -60 -5.5 0 -10");
			server.runCommand("summon minecraft:iron_golem 0.5 -57 3.2 {NoAI:1b,Silent:1b,Rotation:[180f,0f]}");
			context.waitTicks(40);
			context.getInput().pressKey(options -> options.keyUse);
			shots(context, "moves_whip_" + (view.isFirstPerson() ? "own" : "behind") + "_fly", 7, 11, 14, 17, 20);
			context.waitTicks(15);
			Vec3 end = server.computeOnServer(s -> player(s).position());
			System.out.println("[moves] flew to " + end);
			check(end.y > -57.1 && end.z > 0.5, "up to the golem on the ledge: " + end);
			check(server.computeOnServer(s -> player(s).getHealth() == player(s).getMaxHealth()), "unhurt");
			context.waitTicks(30);
		}
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("fill -2 -60 2 3 -58 6 minecraft:air");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
	}

	/** Each of the two strokes has its key; then once at grass and at a block. */
	private static void hammerAttacks(ClientGameTestContext context, TestServerContext server) {
		String weapon = "prism_hammer";
		target(context, server, weapon);
		context.takeScreenshot("moves_hammer_own_controls");
		int pace = WeaponSwings.Style.HAMMER.pace;
		float before = health(server);
		context.getInput().holdKey(options -> options.keyAttack);
		int knocks = blows(context, server, 3 * pace, 0);
		context.getInput().releaseKey(options -> options.keyAttack);
		knocks += blows(context, server, 2 * pace, 0);
		float knock = (before - health(server)) / knocks;
		check(knocks >= 3 && knocks <= 4, weapon + ": the held left click only knocks, " + knocks);
		int smash = WeaponSwings.Style.HAMMER.stroke(WeaponSwings.SECOND).length();
		before = health(server);
		int smashes = held(context, server, SECOND, 2 * smash, 2 * smash);
		float each = (before - health(server)) / smashes;
		check(smashes >= 2 && smashes <= 3, weapon + ": the second key smashes, and goes on while held, " + smashes);
		check(each > knock * 1.3f, weapon + ": harder: " + each + " to " + knock);
		check(held(context, server, THIRD, 10, 30) == 0, weapon + ": there is no third");
		// a click in the middle of a smash waits for its end
		context.getInput().pressKey(SECOND);
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyAttack);
		int both = blows(context, server, smash + 2 * pace, 0);
		check(both == 2, weapon + ": one after the other, " + both);
		obstacles(context, server, weapon, pace);
	}

	private static void hammerOthers(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode creative @p");
		server.runCommand("tp @p 0.0 -59 -8.5 0 14");
		float[] yaws = {180.0f, 90.0f, -90.0f, 0.0f};
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < yaws.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(6.0 - i * 4.0, -60.0, 0.0, yaws[i], 0.0f);
				other.setYBodyRot(yaws[i]);
				other.setYHeadRot(yaws[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRISM_HAMMER));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(30);
		context.takeScreenshot("moves_hammer_idle");
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.KNOCK));
		context.waitTicks(1);
		shots(context, "moves_hammer_sweep", 5, 7, 8, 10);
		context.waitTicks(20);
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SMASH));
		context.waitTicks(1);
		shots(context, "moves_hammer_slam", 6, 9, 12, 14, 20);
		context.waitTicks(20);
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.BLAST));
		context.waitTicks(1);
		shots(context, "moves_hammer_blast", 2, 5);
		toOthers(server, i -> {
			Vec3 ahead = Vec3.directionFromRotation(0.0f, yaws[i]);
			return new HammerPayload(FIRST_ID + i, HammerPayload.WAVE, new Vec3(6.0 - i * 4.0, -59.12, 0.0).add(ahead.scale(2.1)), ahead.scale(8.0), 0.0f, 0);
		});
		shots(context, "moves_hammer_wave", 2, 5, 9);
		context.waitTicks(20);
		// up, steeply up, and down
		toOthers(server, i -> {
			Vec3 way = Vec3.directionFromRotation(new float[] {-30.0f, -30.0f, -70.0f, 35.0f}[i], yaws[i]);
			return new HammerPayload(FIRST_ID + i, HammerPayload.WAVE, new Vec3(6.0 - i * 4.0, i == 3 ? -56.0 : -59.12, 0.0), way.scale(6.0), 0.0f, 0);
		});
		shots(context, "moves_hammer_aimed", 2, 4);
		context.waitTicks(20);
		toOthers(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.HURL));
		context.waitTicks(1);
		shots(context, "moves_hammer_throw", 4, 6);
		toOthers(server, i -> {
			Vec3 ahead = Vec3.directionFromRotation(0.0f, yaws[i]);
			return new HammerPayload(FIRST_ID + i, HammerPayload.THROWN, new Vec3(6.0 - i * 4.0, -59.15, 0.0).add(ahead.scale(1.65)), ahead.scale(5.0), 1.1f, 20);
		});
		context.waitTicks(1);
		shots(context, "moves_hammer_away", 1, 2, 4, 7, 10, 14, 17, 18, 19, 20, 21, 24, 30);
		context.waitTicks(20);
		context.runOnClient(client -> {
			for (int i = 0; i < 4; i++) {
				client.level.removeEntity(FIRST_ID + i, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
			}
			client.options.hideGui = false;
		});
		context.waitTicks(10);
	}

	private static void hammerOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:prism_hammer");
		server.runCommand("tp @p 0.5 -60 -9.5 0 4");
		server.runCommand("summon minecraft:husk 0.5 -60 -2.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_hammer_own_idle");
		context.getInput().holdKey(options -> options.keyAttack);
		shots(context, "moves_hammer_own_swing", 5, 7, 9, 12);
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(20);
		context.getInput().pressKey(SECOND);
		shots(context, "moves_hammer_own_smash", 9, 12, 14, 17);
		context.waitTicks(40);
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = "moves_hammer_" + (view.isFirstPerson() ? "own" : "behind");
			context.runOnClient(client -> client.options.setCameraType(view));
			context.waitTicks(100);
			// all the force: crystals run ahead
			float before = health(server);
			context.getInput().holdKey(options -> options.keyUse);
			shots(context, name + "_charge", 5, 12, 20, 32);
			context.getInput().releaseKey(options -> options.keyUse);
			shots(context, name + "_blast", 2, 5, 7, 9, 12, 16, 22);
			context.waitTicks(10);
			float full = before - health(server);
			check(full > 17.0f && full < 21.0f, "the full wave strikes 7 blocks away: " + full);
			context.waitTicks(40);
			// a tap: the hammer is raised all the way first, then a small wave, too short to get there
			before = health(server);
			context.getInput().pressKey(options -> options.keyUse);
			shots(context, name + "_tap", 6, 11, 14, 17, 20);
			context.waitTicks(30);
			check(before == health(server), "a tap does not reach that far: " + (before - health(server)));
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
			shots(context, name + "_throw", 4, 7, 9, 11, 14, 18, 23, 28, 32, 35, 37, 38, 39, 40, 41, 43, 48);
			context.waitTicks(20);
			float thrown = before - health(server);
			check(thrown > 18.0f && thrown < 22.0f, "the thrown hammer strikes twice: " + thrown);
			check(server.computeOnServer(s -> !com.delversrealm.item.HammerThrow.isAway(player(s)) && player(s).getMainHandItem().is(ModItems.PRISM_HAMMER)), "and is back");
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("clear @p");
		context.waitTicks(10);
	}

	/** The wave goes where the crosshair is: up at somebody in the air, and from a ledge down and on along the floor. */
	private static void hammerAimed(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:prism_hammer");
		String still = ",NoAI:1b,NoGravity:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}";
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runCommand("summon minecraft:husk 0.5 -56 -1.5 {Tags:[\"up\"]" + still);
		server.runCommand("tp @p 0.5 -60 -9.5 0 -21");
		context.waitTicks(30);
		float before = health(server);
		context.getInput().holdKeyFor(options -> options.keyUse, 34);
		shots(context, "moves_hammer_up", 6, 8, 10, 12, 15);
		context.waitTicks(20);
		float lost = before - health(server);
		check(lost > 17.0f && lost < 21.0f, "strikes who is in the air: " + lost);
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("fill -2 -60 -12 2 -57 -9 minecraft:stone");
		server.runCommand("summon minecraft:husk 0.5 -60 0.5 {Tags:[\"down\"]" + still);
		server.runCommand("tp @p 0.5 -56 -9.5 0 45");
		context.waitTicks(60);
		before = health(server);
		context.getInput().holdKeyFor(options -> options.keyUse, 34);
		shots(context, "moves_hammer_down", 6, 8, 10, 12, 15, 18);
		context.waitTicks(20);
		lost = before - health(server);
		check(lost > 17.0f && lost < 21.0f, "comes down and runs on: " + lost);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("fill -2 -60 -12 2 -57 -9 minecraft:air");
		server.runCommand("clear @p");
		server.runCommand("tp @p 0.5 -60 -9.5 0 4");
		context.waitTicks(10);
	}

	private static void tridentOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:poseidon_trident");
		server.runCommand("tp @p 0.5 -60 -5.5 0 2");
		server.runCommand("summon minecraft:husk 0.5 -60 9.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_trident_own_idle");
		context.getInput().pressKey(options -> options.keyAttack);
		shots(context, "moves_trident_own_thrust", 2, 4, 6);
		context.waitTicks(20);
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			context.runOnClient(client -> client.options.setCameraType(view));
			context.waitTicks(5);
			float before = health(server);
			String name = "moves_trident_" + (view.isFirstPerson() ? "own" : "behind") + "_throw";
			context.getInput().pressKey(options -> options.keyUse);
			shots(context, name, 5, 9, 11, 14, 17, 20, 23, 26, 29, 32);
			context.waitTicks(10);
			float thrown = before - health(server);
			check(thrown > 10.0f && thrown < 13.0f, "the trident strikes 15 blocks away: " + thrown);
			check(server.computeOnServer(s -> !com.delversrealm.item.TridentThrow.isAway(player(s)) && player(s).getMainHandItem().is(ModItems.POSEIDON_TRIDENT)), "and is back");
			context.waitTicks(30);
		}
		// a held attack key while it is away: no blows, but they go on by themselves once it is back
		server.runCommand("tp @e[type=minecraft:husk] 0.5 -60 -2.8");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.getInput().holdKey(options -> options.keyAttack);
		int blows = blows(context, server, 60, 0);
		context.getInput().releaseKey(options -> options.keyAttack);
		check(blows >= 3 && blows <= 5, "the throw and the thrusts after it: " + blows);
		context.waitTicks(20);

		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			server.runCommand("tp @p 0.5 -60 -5.5 0 2");
			server.runCommand("tp @e[type=minecraft:husk] 0.5 -60 0.5");
			// a slab and a step up on the way
			server.runCommand("fill -2 -60 -2 3 -60 -2 minecraft:smooth_stone_slab");
			context.runOnClient(client -> client.options.setCameraType(view));
			context.waitTicks(130);
			if (!view.isFirstPerson()) {
				server.runCommand("tp @e[type=minecraft:husk] 1.3 -60 0.5"); // not into the camera's way
			}
			context.waitTicks(3);
			float before = health(server);
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
			List<String> way = new ArrayList<>();
			for (int i = 1; i < 22; i++) {
				context.waitTicks(1);
				way.add(String.format("%.2f", (double) context.<Double, RuntimeException>computeOnClient(client -> client.player.getZ())));
				if (i % 3 == 0 || i == 13 || i == 14) {
					context.takeScreenshot("moves_trident_" + (view.isFirstPerson() ? "own" : "behind") + "_rush_" + (i < 10 ? "0" : "") + i);
				}
			}
			context.waitTicks(10);
			double end = server.computeOnServer(s -> player(s).getZ());
			System.out.println("[moves] rush z per tick: " + way + ", in the end " + end);
			check(end > 1.5 && end < 5.0, "the rush goes about nine blocks: " + end);
			float struck = before - health(server);
			check(struck > 7.0f, "and strikes who is in the way: " + struck);
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
			context.waitTicks(6);
			check(!server.computeOnServer(s -> com.delversrealm.item.TridentRush.isRushing(player(s))), "not again at once");
		}
		server.runCommand("fill -2 -60 -2 3 -60 -2 minecraft:air");
		// against a wall it just stops there
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[type=minecraft:husk]");
		server.runCommand("tp @p 0.5 -60 -5.5 0 2");
		server.runCommand("fill -2 -60 -2 3 -57 -2 minecraft:stone");
		context.waitTicks(120);
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
		context.waitTicks(30);
		double stopped = server.computeOnServer(s -> player(s).getZ());
		check(stopped > -3.0 && stopped < -2.0, "stops at the wall: " + stopped);
		server.runCommand("fill -2 -60 -2 3 -57 -2 minecraft:air");
		server.runCommand("clear @p");
	}

	/**
	 * The mouse wheel changes what is held between two ticks, and the game draws a picture right after it: in the middle of
	 * any technique of one weapon, any other may be in the hand by then, or one may be swung while the own view still shows
	 * the one before. None of this may crash.
	 */
	private static void switching(ClientGameTestContext context, TestServerContext server) {
		String[] weapons = {"thunder_sword", "sun_greatsword", "umbral_scythe", "poseidon_trident", "prism_hammer"};
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		for (int i = 0; i < weapons.length; i++) {
			server.runCommand("item replace entity @p hotbar." + i + " with delversrealm:" + weapons[i]);
		}
		server.runCommand("tp @p 0.5 -60 -5.5 0 5");
		server.runCommand("summon minecraft:husk 0.5 -60 0.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(20);
		int[] keys = {0, 1, 2}; // left click, right click, the skill key
		for (CameraType view : new CameraType[] {CameraType.THIRD_PERSON_BACK, CameraType.FIRST_PERSON}) {
			context.runOnClient(client -> client.options.setCameraType(view));
			for (int from = 0; from < weapons.length; from++) {
				for (int key : keys) {
					int slot = from;
					context.runOnClient(client -> client.player.getInventory().setSelectedSlot(slot));
					if (key == 2) { // the greatsword's skill needs a full gauge
						server.runOnServer(s -> player(s).getInventory().getItem(1).set(ModComponents.SUN_CHARGE, SunCombo.CHARGE_FULL));
					}
					context.waitTicks(130); // every wait between two uses is over
					server.runCommand("tp @p 0.5 -60 -5.5 0 5");
					context.waitTicks(3);
					switch (key) {
						case 0 -> context.getInput().pressKey(options -> options.keyAttack);
						case 1 -> context.getInput().holdKey(options -> options.keyUse);
						default -> context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R);
					}
					context.waitTicks(2);
					// a few ticks on, so that answers of the server arrive with the next weapon in the hand already
					for (int other = 1; other <= weapons.length; other++) {
						int next = (from + other) % (weapons.length + 1); // the slot after the last is empty
						context.runOnClient(client -> client.player.getInventory().setSelectedSlot(next));
						context.takeScreenshot("moves_switch");
						context.waitTicks(1);
						context.takeScreenshot("moves_switch");
					}
					context.getInput().releaseKey(options -> options.keyUse);
					// and a swing straight after taking it up, while the hand still shows the one before
					context.runOnClient(client -> client.player.getInventory().setSelectedSlot((slot + 1) % weapons.length));
					context.waitTicks(1);
					context.getInput().pressKey(options -> options.keyAttack);
					context.takeScreenshot("moves_switch");
					context.waitTicks(1);
					context.takeScreenshot("moves_switch");
				}
			}
		}
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runCommand("clear @p");
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(20);
	}

	/** Puts the crosshair on the husk. */
	private static void aim(ClientGameTestContext context, TestServerContext server) {
		Vec3 at = server.computeOnServer(s -> husk(s).getBoundingBox().getCenter());
		context.runOnClient(client -> client.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at));
		context.waitTicks(3);
	}

	// ------------------------------------------------------------------ the dash

	private static LivingEntity husk(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntities(EntityTypeTest.forClass(net.minecraft.world.entity.monster.zombie.Husk.class), h -> true).get(0);
	}

	private static void dash(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:thunder_sword");
		server.runCommand("tp @p 0.5 -60 -4.5 0 5");
		server.runCommand("summon minecraft:husk 0.5 -60 4.5 {NoAI:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:200}],Health:200f}");
		context.waitTicks(20);
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = "moves_real_dash_" + (view.isFirstPerson() ? "own" : "behind");
			context.runOnClient(client -> client.options.setCameraType(view));
			context.waitTicks(5);
			Vec3 home = server.computeOnServer(s -> player(s).position());
			float before = server.computeOnServer(s -> husk(s).getHealth());
			context.getInput().pressKey(options -> options.keyUse);
			List<String> way = new ArrayList<>();
			boolean arrived = false;
			boolean dashing = false;
			for (int i = 0; i < 16; i++) {
				if (i > 0) {
					context.waitTicks(1);
				}
				context.takeScreenshot(name + "_" + (i < 10 ? "0" : "") + i);
				Vec3 here = context.computeOnClient(client -> client.player.position());
				way.add(String.format("%.2f", here.z));
				arrived |= here.z > home.z + 5.0;
				dashing |= server.computeOnServer(s -> ThunderDash.isDashing(player(s)));
			}
			context.waitTicks(5);
			System.out.println("[moves] " + name + " z per tick: " + way);
			check(dashing && arrived, "the click sends the player to the enemy: " + way);
			Vec3 end = context.computeOnClient(client -> client.player.position());
			check(end.distanceTo(home) < 0.05, "and back, " + end + " instead of " + home);
			check(server.computeOnServer(s -> player(s).position()).distanceTo(home) < 0.05, "for the server as well");
			float after = server.computeOnServer(s -> husk(s).getHealth());
			check(after < before - 6, "the enemy is hurt: " + before + " -> " + after);
			// not again while waiting
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(4);
			check(!server.computeOnServer(s -> ThunderDash.isDashing(player(s))), "not again at once");
			context.waitTicks(ThunderDash.COOLDOWN);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// the attack key only strikes
		server.runCommand("tp @p 0.5 -60 2.3 0 5");
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(3);
		check(!server.computeOnServer(s -> ThunderDash.isDashing(player(s))), "no dash at an enemy within reach");
		server.runCommand("kill @e[type=minecraft:husk]");
	}
}
