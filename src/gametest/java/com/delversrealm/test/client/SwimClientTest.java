package com.delversrealm.test.client;

import com.delversrealm.client.weapon.HeldWeapon;
import com.delversrealm.item.HammerThrow;
import com.delversrealm.item.MistBow;
import com.delversrealm.item.ModItems;
import com.delversrealm.network.BowPayload;
import com.delversrealm.network.DashPayload;
import com.delversrealm.network.HammerPayload;
import com.delversrealm.network.SoulBallPayload;
import com.delversrealm.network.TechniqueShowPayload;
import com.delversrealm.network.TridentPayload;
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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How players hold and swing the weapons of the mod while they lie in the water, with screenshots.
 *
 *   DR_CLIENT_TEST=swim xvfb-run -a ./gradlew runClientGameTest
 */
public class SwimClientTest implements FabricClientGameTest {
	private static final int FIRST_ID = 910_000;
	/** From the side, looking down and up, and one that comes along. */
	private static final Vec3[] PLACES = {new Vec3(3.0, -55.6, -1.0), new Vec3(-2.2, -55.2, -1.0), new Vec3(3.0, -58.4, -1.0), new Vec3(-2.6, -58.4, 0.0)};
	private static final float[] YAWS = {90.0f, 90.0f, 90.0f, 180.0f};
	private static final float[] PITCHES = {0.0f, 40.0f, -40.0f, 0.0f};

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
		if (!CavernsClientTest.enabled("swim")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "gamemode creative @p",
					"fill -14 -61 -12 14 -61 12 minecraft:smooth_stone",
					// a tank, without a surface behind the swimmers: it would hide what glows; and a stand in it
					"fill -10 -61 -13 10 -51 5 minecraft:gray_concrete", "fill -9 -60 -12 9 -51 4 minecraft:water", "fill -1 -59 -11 1 -59 -9 minecraft:barrier",
					// a long pool
					"fill 40 -62 -10 48 -52 60 minecraft:barrier", "fill 41 -61 -9 47 -53 59 minecraft:water"}) {
				server.runCommand(cmd);
			}
			server.runCommand("effect give @p minecraft:night_vision infinite 0 true");
			server.runCommand("effect give @p minecraft:water_breathing infinite 0 true");
			context.runOnClient(client -> client.options.fov().set(38));
			others(context, server, "thunder", ModItems.THUNDER_SWORD);
			others(context, server, "sun", ModItems.SUN_GREATSWORD);
			others(context, server, "scythe", ModItems.UMBRAL_SCYTHE);
			others(context, server, "trident", ModItems.POSEIDON_TRIDENT);
			others(context, server, "whip", ModItems.VERDANT_WHIP);
			others(context, server, "hammer", ModItems.PRISM_HAMMER);
			others(context, server, "twin", ModItems.SAND_KING_TWINBLADES);
			others(context, server, "bow", ModItems.MIST_LONGBOW);
			others(context, server, "axe", ModItems.WITHERED_KING_AXE);
			others(context, server, "staff", ModItems.SOULFIRE_STAFF);
			context.runOnClient(client -> client.options.fov().set(70));
			own(context, server);
		}
	}

	// ------------------------------------------------------------------ as others see it

	private static void others(ClientGameTestContext context, TestServerContext server, String name, Item weapon) {
		server.runCommand("tp @p 0.4 -58 -10 0 0");
		context.runOnClient(client -> {
			client.options.hideGui = true;
			for (int i = 0; i < PLACES.length; i++) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "swimmer" + i));
				other.setId(FIRST_ID + i);
				other.snapTo(PLACES[i], YAWS[i], PITCHES[i]);
				other.setYBodyRot(YAWS[i]);
				other.setYHeadRot(YAWS[i]);
				other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
				client.level.addEntity(other);
			}
		});
		context.waitTicks(20);
		context.takeScreenshot("swim_" + name + "_standing");
		everyone(context, other -> other.setPose(Pose.SWIMMING));
		context.waitTicks(4);
		context.takeScreenshot("swim_" + name + "_lying_down");
		context.waitTicks(16);
		check(held(context, FIRST_ID) == 1.0f, name + ": a swimmer holds it like one");
		context.takeScreenshot("swim_" + name + "_idle");
		switch (name) {
			case "thunder" -> {
				play(context, server, "thunder_slash", WeaponMotionPayload.SLASH, 3, 5);
				toAll(server, i -> new DashPayload(FIRST_ID + i, DashPayload.START, Vec3.ZERO, Vec3.ZERO));
				shots(context, "thunder_dash", 3, 5);
				toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.STORM, PLACES[i].add(ahead(i).scale(1.8)), PLACES[i], YAWS[i], 1.0f, 26));
				play(context, server, "thunder_flurry", WeaponMotionPayload.STORM, 6, 21);
				play(context, server, "thunder_surge", WeaponMotionPayload.SURGE, 7);
				toAll(server, i -> new TechniqueShowPayload(FIRST_ID + i, TechniqueShowPayload.AURA, PLACES[i], PLACES[i], 0.0f, 1.0f, 40));
				shots(context, "thunder_aura", 3, 20);
			}
			case "sun" -> {
				play(context, server, "sun_swing1", WeaponMotionPayload.SWING1, 5, 8, 10);
				play(context, server, "sun_swing2", WeaponMotionPayload.SWING2, 8, 10);
				play(context, server, "sun_slam", WeaponMotionPayload.SLAM, 8, 11, 13);
				play(context, server, "sun_fissure", WeaponMotionPayload.FISSURE, 10, 14);
				play(context, server, "sun_gather", WeaponMotionPayload.SUN_GATHER, 14, 24);
				play(context, server, "sun_break", WeaponMotionPayload.SUN_BREAK, 6, 10);
				play(context, server, "sun_ignite", WeaponMotionPayload.IGNITE, 8);
			}
			case "scythe" -> {
				play(context, server, "scythe_reap", WeaponMotionPayload.REAP, 5, 7);
				play(context, server, "scythe_reap_back", WeaponMotionPayload.REAP_BACK, 5, 7);
				play(context, server, "scythe_whirl", WeaponMotionPayload.WHIRL, 9, 12, 14);
				play(context, server, "scythe_throw", WeaponMotionPayload.WHIRL_THROW, 6);
				toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN_SCYTHE, PLACES[i], ahead(i).scale(3.0), 0.6f, 20));
				shots(context, "scythe_thrown", 8, 18, 22);
				play(context, server, "scythe_gather", WeaponMotionPayload.UMBRAL_GATHER, 14, 24);
				play(context, server, "scythe_great", WeaponMotionPayload.GREAT_REAP, 5, 7);
			}
			case "trident" -> {
				play(context, server, "trident_thrust", WeaponMotionPayload.THRUST, 4, 6);
				play(context, server, "trident_throw", WeaponMotionPayload.THROW, 4, 8);
				toAll(server, i -> new TridentPayload(FIRST_ID + i, TridentPayload.RUSH, Vec3.ZERO, ahead(i), 0));
				shots(context, "trident_rush", 3, 7, 12);
			}
			case "whip" -> {
				play(context, server, "whip_lash", WeaponMotionPayload.LASH, 5, 7, 9);
				play(context, server, "whip_sweep", WeaponMotionPayload.SWEEP, 6, 8);
				play(context, server, "whip_flurry", WeaponMotionPayload.FLURRY, 8, 12, 20);
			}
			case "bow" -> {
				play(context, server, "bow_swipe1", WeaponMotionPayload.SWIPE1, 3);
				play(context, server, "bow_swipe2", WeaponMotionPayload.SWIPE2, 3);
				arrow(context, server, "bow_shoot", WeaponMotionPayload.SHOOT, 0, BowPayload.SHOT);
				arrow(context, server, "bow_rain", WeaponMotionPayload.RAIN, MistBow.RAIN_SHOT, BowPayload.RAIN_SHOT);
				arrow(context, server, "bow_backstep", WeaponMotionPayload.BACKSTEP, MistBow.LEAP_SHOT, BowPayload.BACKSTEP_SHOT);
				arrow(context, server, "bow_mist_shot", WeaponMotionPayload.MIST_SHOT, MistBow.MIST_SHOT, BowPayload.MIST_SHOT);
			}
			case "axe" -> {
				play(context, server, "axe_cleave1", WeaponMotionPayload.CLEAVE1, 10, 13);
				play(context, server, "axe_cleave2", WeaponMotionPayload.CLEAVE2, 9, 12);
				toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, WeaponMotionPayload.SPIN));
				shots(context, "axe_spin", 8, 14, 18, 22);
				context.waitTicks(1);
				play(context, server, "axe_spin_end", WeaponMotionPayload.SPIN_END, 2, 6);
				play(context, server, "axe_root_bind", WeaponMotionPayload.ROOT_BIND, 9, 14, 18);
				play(context, server, "axe_guard_break", WeaponMotionPayload.GUARD_BREAK, 16, 19);
				play(context, server, "axe_throw", WeaponMotionPayload.AXE_THROW, 8);
				toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN_AXE, PLACES[i], ahead(i).scale(3.0), 0.6f, 38));
				shots(context, "axe_thrown", 8, 19, 30, 39);
			}
			case "staff" -> {
				for (int second = 0; second < 2; second++) {
					int what = second;
					toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, what == 0 ? WeaponMotionPayload.BOLT1 : WeaponMotionPayload.BOLT2));
					shots(context, "staff_bolt" + (second + 1), 4);
					toAll(server, i -> new SoulBallPayload(FIRST_ID + i, what, FIRST_ID + i, PLACES[i].add(0.0, 0.4, 0.0), ahead(i), -1));
					shots(context, "staff_ball" + (second + 1), 2);
					toAll(server, i -> new SoulBallPayload(FIRST_ID + i, SoulBallPayload.HIT, FIRST_ID + i, PLACES[i].add(0.0, 0.4, 0.0).add(ahead(i).scale(3.0)), ahead(i), -1));
					context.waitTicks(20);
				}
				play(context, server, "staff_pillar", WeaponMotionPayload.PILLAR, 11);
				play(context, server, "staff_heal", WeaponMotionPayload.HEAL, 14, 20);
				play(context, server, "staff_empower", WeaponMotionPayload.EMPOWER, 12);
				play(context, server, "staff_flame_ring", WeaponMotionPayload.FLAME_RING, 8, 11, 14, 18, 21, 26);
			}
			case "twin" -> {
				play(context, server, "twin_slash1", WeaponMotionPayload.TWIN1, 3);
				play(context, server, "twin_slash4", WeaponMotionPayload.TWIN4, 3);
				play(context, server, "twin_vanish", WeaponMotionPayload.VANISH, 3);
				play(context, server, "twin_backstab", WeaponMotionPayload.BACKSTAB, 3);
				play(context, server, "twin_flurry", WeaponMotionPayload.FRENZY, 3, 14, 24);
				play(context, server, "twin_sandstorm", WeaponMotionPayload.SANDSTORM, 7, 12);
				play(context, server, "twin_throw", WeaponMotionPayload.BLADES, 5);
				toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN_SUN, PLACES[i], ahead(i).scale(3.0), 0.6f, 24));
				toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN_WIND, PLACES[i], ahead(i).scale(3.0), -0.6f, 24));
				shots(context, "twin_thrown", 8, 18, 26);
			}
			default -> {
				play(context, server, "hammer_sweep", WeaponMotionPayload.KNOCK, 7, 9);
				play(context, server, "hammer_slam", WeaponMotionPayload.SMASH, 10, 13, 15);
				play(context, server, "hammer_throw", WeaponMotionPayload.HURL, 6);
				toAll(server, i -> new HammerPayload(FIRST_ID + i, HammerPayload.THROWN, PLACES[i], ahead(i).scale(3.0), 0.6f, 20));
				shots(context, "hammer_thrown", 8, 18, 22);
				play(context, server, "hammer_blast", WeaponMotionPayload.BLAST, 5, 8);
			}
		}
		everyone(context, other -> other.setMainArm(HumanoidArm.LEFT));
		context.waitTicks(10);
		context.takeScreenshot("swim_" + name + "_left_handed");
		everyone(context, other -> other.setPose(Pose.STANDING));
		context.waitTicks(20);
		check(held(context, FIRST_ID) == 0.0f, name + ": and like one who stands again");
		context.runOnClient(client -> {
			for (int i = 0; i < PLACES.length; i++) {
				client.level.removeEntity(FIRST_ID + i, Entity.RemovalReason.DISCARDED);
			}
		});
	}

	private static Vec3 ahead(int i) {
		return Vec3.directionFromRotation(PITCHES[i], YAWS[i]);
	}

	/** How much that player holds the weapon like a swimmer, -1 if the game holds it. */
	private static float held(ClientGameTestContext context, int id) {
		return context.computeOnClient(client -> {
			AbstractClientPlayer player = (AbstractClientPlayer) client.level.getEntity(id);
			AvatarRenderState state = (AvatarRenderState) client.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1.0f);
			HeldWeapon weapon = state.getData(HeldWeapon.KEY);
			return weapon == null ? -1.0f : weapon.pose().swims();
		});
	}

	/** One of the motions in which an arrow leaves the bow: before and right after. */
	private static void arrow(ClientGameTestContext context, TestServerContext server, String name, int motion, int shot, int what) {
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, motion));
		context.waitTicks(1 + Math.max(0, shot - 2));
		context.takeScreenshot("swim_" + name + "_before");
		context.waitTicks(Math.min(2, shot));
		toAll(server, i -> new BowPayload(FIRST_ID + i, what, 1, PLACES[i].add(Vec3.directionFromRotation(PITCHES[i], YAWS[i]).scale(9.0)), 0));
		context.waitTicks(1);
		context.takeScreenshot("swim_" + name + "_after");
		context.waitTicks(30);
	}

	private static void play(ClientGameTestContext context, TestServerContext server, String name, int motion, int... times) {
		toAll(server, i -> new WeaponMotionPayload(FIRST_ID + i, motion));
		int last = times[times.length - 1];
		boolean open = motion == WeaponMotionPayload.WHIRL || motion == WeaponMotionPayload.SUN_GATHER || motion == WeaponMotionPayload.UMBRAL_GATHER || motion == WeaponMotionPayload.WHIRL_THROW
				|| motion == WeaponMotionPayload.HURL;
		pictures(context, name, times);
		context.waitTicks(open ? 1 : Math.max(5, 34 - last));
	}

	private static void shots(ClientGameTestContext context, String name, int... times) {
		pictures(context, name, times);
		context.waitTicks(25);
	}

	private static void pictures(ClientGameTestContext context, String name, int... times) {
		context.waitTicks(1);
		int now = 0;
		for (int time : times) {
			context.waitTicks(time - now);
			now = time;
			context.takeScreenshot("swim_" + name + "_" + (time < 10 ? "0" : "") + time);
		}
	}

	private static void everyone(ClientGameTestContext context, java.util.function.Consumer<RemotePlayer> action) {
		context.runOnClient(client -> client.level.players().stream().filter(RemotePlayer.class::isInstance).forEach(p -> action.accept((RemotePlayer) p)));
	}

	private static void toAll(TestServerContext server, IntFunction<CustomPacketPayload> payload) {
		server.runOnServer(s -> {
			for (int i = 0; i < PLACES.length; i++) {
				ServerPlayNetworking.send(player(s), payload.apply(i));
			}
		});
	}

	// ------------------------------------------------------------------ the player themselves

	private static void own(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("gamemode survival @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:sun_greatsword");
		server.runCommand("tp @p 44.5 -58 -6.0 0 0");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		int own = context.computeOnClient(client -> client.player.getId());
		context.waitTicks(20);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(25);
		check(context.computeOnClient(client -> client.player.isVisuallySwimming()), "the player swims");
		check(held(context, own) == 1.0f, "and holds the greatsword like a swimmer");
		context.takeScreenshot("swim_own_idle");
		context.getInput().pressKey(options -> options.keyAttack);
		pictures(context, "own_swing", 6, 9);
		context.waitTicks(15);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.hideGui = false;
		});
		context.waitTicks(3);
		check(context.computeOnClient(client -> client.player.isVisuallySwimming()), "the player still swims");
		context.takeScreenshot("swim_own_first_person");
		context.getInput().pressKey(options -> options.keyAttack);
		pictures(context, "own_first_person_swing", 8);
		// what is thrown leaves from where a swimmer's hands are, and comes back there
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:prism_hammer");
		server.runCommand("tp @p 44.5 -58 -6.0 0 0");
		context.waitTicks(25);
		check(held(context, own) == 1.0f, "the hammer is held like a swimmer does");
		check(server.computeOnServer(s -> HammerThrow.start(player(s))), "and can be thrown");
		context.waitTicks(HammerThrow.RELEASE + 3);
		check(server.computeOnServer(s -> HammerThrow.isAway(player(s))), "it is on its way");
		context.takeScreenshot("swim_own_thrown");
		context.waitTicks(80);
		check(server.computeOnServer(s -> !HammerThrow.isAway(player(s)) && player(s).getMainHandItem().is(ModItems.PRISM_HAMMER)), "and back");
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		// a gap on land: there is no room for the weapon, the game holds it
		server.runCommand("fill -2 -60 20 2 -58 26 minecraft:smooth_stone");
		server.runCommand("fill 0 -60 20 0 -60 26 minecraft:air");
		server.runCommand("setblock 0 -59 20 minecraft:air");
		server.runCommand("setblock 0 -58 20 minecraft:air");
		server.runCommand("tp @p 0.5 -60 22.0 0 0");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(30);
		check(context.computeOnClient(client -> client.player.isVisuallySwimming() && !client.player.isInWater()), "the player crawls");
		check(held(context, own) == -1.0f, "and the game holds the greatsword");
		server.runCommand("tp @p 0.5 -60 16.0 0 0");
		context.waitTicks(20);
		check(held(context, own) == 0.0f, "on their feet they hold it like before");
	}
}
