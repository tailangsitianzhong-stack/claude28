package com.delversrealm.test.client;

import com.delversrealm.item.ModItems;
import com.delversrealm.item.SunCombo;
import com.delversrealm.item.ThunderDash;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.ScytheSlashPayload;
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
 *   DR_CLIENT_TEST=moves xvfb-run -a ./gradlew runClientGameTest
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
		if (!CavernsClientTest.enabled("moves")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p", "difficulty normal",
					"fill -12 -61 -12 12 -61 12 minecraft:smooth_stone"}) {
				server.runCommand(cmd);
			}
			others(context, server);
			own(context, server);
			dash(context, server);
			greatswordOthers(context, server);
			greatswordOwn(context, server);
			scytheOthers(context, server);
			scytheOwn(context, server);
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

	/** Holding the attack key runs the combo; a full gauge is set alight with the use key; animals and blocks stay as they were. */
	private static void greatswordOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:sun_greatsword");
		server.runCommand("item replace entity @p weapon.offhand with minecraft:torch");
		server.runCommand("tp @p 0.5 -60 -5.5 0 10");
		server.runCommand("summon minecraft:husk 0.5 -60 -2.8 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_sun_own_idle");
		context.getInput().holdKey(options -> options.keyAttack);
		float health = 1024.0f;
		int blows = 0;
		// the key stays down until the third blow has landed
		for (int tick = 1; tick <= 90 && blows < 3; tick++) {
			context.waitTicks(1);
			float now = server.computeOnServer(s -> husk(s).getHealth());
			if (now < health - 3.0f) {
				blows++;
				context.takeScreenshot("moves_sun_own_blow_" + blows);
			} else if (tick == 3 || tick == 14 || tick == 22 || tick == 32 || tick == 41 || tick == 46) {
				context.takeScreenshot("moves_sun_own_" + (tick < 10 ? "0" : "") + tick);
			}
			health = now;
		}
		context.getInput().releaseKey(options -> options.keyAttack);
		context.waitTicks(30);
		check(blows == 3, "three blows one after the other while the key is held: " + blows);
		check(server.computeOnServer(s -> husk(s).getHealth()) > health - 5.0f, "and none after letting go (the fire aside)");
		check(server.computeOnServer(s -> SunCombo.charge(player(s).getMainHandItem())) == 3, "the gauge is half full");

		// the rest of the gauge, then the flames
		server.runOnServer(s -> player(s).getMainHandItem().set(ModComponents.SUN_CHARGE, SunCombo.CHARGE_FULL));
		context.waitTicks(10);
		context.takeScreenshot("moves_sun_own_full");
		context.getInput().pressKey(options -> options.keyUse);
		int now = 0;
		for (int time : new int[] {3, 7, 10, 20}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_sun_own_ignite_" + (time < 10 ? "0" : "") + time);
		}
		check(server.computeOnServer(s -> SunCombo.flaming(player(s).getMainHandItem(), s.overworld().getGameTime())), "set alight by the use key");
		context.getInput().holdKey(options -> options.keyAttack);
		now = 0;
		for (int time : new int[] {4, 9, 27, 49}) {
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
		context.waitTicks(20);

		// a cow is struck as ever, and a block is still broken
		server.runCommand("summon minecraft:cow 0.5 -60 -3.5 {NoAI:1b}");
		server.runCommand("tp @p 0.5 -60 -5.5 0 20");
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(3);
		check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypeTest.forClass(net.minecraft.world.entity.animal.cow.Cow.class), c -> true)
				.stream().allMatch(c -> c.getHealth() < c.getMaxHealth() || !c.isAlive())), "the cow is hit at once");
		server.runCommand("kill @e[type=minecraft:cow]");
		server.runCommand("setblock 0 -59 -4 minecraft:slime_block"); // breaks at one click
		server.runCommand("tp @p 0.5 -60 -5.5 0 20");
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(5);
		check(server.computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -59, -4)).isAir()), "blocks can still be broken");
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

	/** A click at full strength sends a cut flying at an enemy far away; hasty clicks, animals and blocks do not. */
	private static void scytheOwn(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:umbral_scythe");
		server.runCommand("tp @p 0.5 -60 -5.5 0 5");
		server.runCommand("summon minecraft:husk 0.5 -60 1.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		context.waitTicks(30);
		context.takeScreenshot("moves_scythe_own_idle");
		context.getInput().pressKey(options -> options.keyAttack);
		int now = 0;
		for (int time : new int[] {2, 4, 6, 8, 11}) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("moves_scythe_own_" + (time < 10 ? "0" : "") + time);
		}
		context.waitTicks(20);
		float once = server.computeOnServer(s -> husk(s).getHealth());
		check(once < 1021.0f && once > 1016.0f, "the cut reaches an enemy out of reach: " + once);

		// wound up again: the sweep back, seen from behind; a second click right after it sends nothing
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(7);
		context.takeScreenshot("moves_scythe_behind");
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(30);
		float twice = server.computeOnServer(s -> husk(s).getHealth());
		check(once - twice > 3.0f && once - twice < 8.0f, "one cut for the full click, none for the hasty one: " + once + " -> " + twice);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("kill @e[type=minecraft:husk]");
		context.waitTicks(20);

		// no cut when striking a cow, and a block is still broken
		server.runCommand("summon minecraft:cow 0.5 -60 -3.5 {NoAI:1b}");
		server.runCommand("summon minecraft:husk 0.5 -60 1.5 {NoAI:1b,Silent:1b,attributes:[{id:\"minecraft:max_health\",base:1024}],Health:1024f}");
		server.runCommand("tp @p 0.5 -60 -5.5 0 20");
		context.waitTicks(20);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(20);
		check(server.computeOnServer(s -> husk(s).getHealth()) == 1024.0f, "the cow takes the blow and nothing flies on");
		server.runCommand("kill @e[type=minecraft:cow]");
		server.runCommand("kill @e[type=minecraft:husk]");
		context.waitTicks(20);
		server.runCommand("setblock 0 -59 -4 minecraft:slime_block");
		context.waitTicks(20);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(5);
		check(server.computeOnServer(s -> s.overworld().getBlockState(new net.minecraft.core.BlockPos(0, -59, -4)).isAir()), "blocks can still be broken");
		server.runCommand("clear @p");
	}

	// ------------------------------------------------------------------ the dash

	private static LivingEntity husk(net.minecraft.server.MinecraftServer server) {
		return server.overworld().getEntities(EntityTypeTest.forClass(net.minecraft.world.entity.monster.zombie.Husk.class), h -> true).get(0);
	}

	private static void dash(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 -4.5 0 5");
		server.runCommand("summon minecraft:husk 0.5 -60 4.5 {NoAI:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:200}],Health:200f}");
		context.waitTicks(20);
		for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
			String name = "moves_real_dash_" + (view.isFirstPerson() ? "own" : "behind");
			context.runOnClient(client -> client.options.setCameraType(view));
			context.waitTicks(5);
			Vec3 home = server.computeOnServer(s -> player(s).position());
			float before = server.computeOnServer(s -> husk(s).getHealth());
			context.getInput().pressKey(options -> options.keyAttack);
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
			// while waiting, a click only swings the sword
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(4);
			check(!server.computeOnServer(s -> ThunderDash.isDashing(player(s))), "not again at once");
			context.waitTicks(ThunderDash.COOLDOWN);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// near enough for an ordinary blow: no dash
		server.runCommand("tp @p 0.5 -60 2.3 0 5");
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(3);
		check(!server.computeOnServer(s -> ThunderDash.isDashing(player(s))), "no dash at an enemy within reach");
		server.runCommand("kill @e[type=minecraft:husk]");
	}
}
