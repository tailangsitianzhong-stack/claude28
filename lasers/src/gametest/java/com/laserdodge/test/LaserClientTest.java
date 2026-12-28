package com.laserdodge.test;

import com.laserdodge.Beam;
import com.laserdodge.LaserGame;
import com.laserdodge.Wave;
import com.laserdodge.client.LaserDodgeClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Plays with the real keys: each kind hits who stands still and misses who does the right thing, and a whole game can be played up to its fastest level.
 *
 *   xvfb-run -a ./gradlew :lasers:runClientGameTest -Plasers
 */
public class LaserClientTest implements FabricClientGameTest {
	/** The level from which on nothing gets faster or closer. */
	private static final int FASTEST = 11;

	@Override
	public void runTest(ClientGameTestContext context) {
		lines();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			for (String command : new String[] {"time set 14000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false", "kill @e[type=!player]", "gamemode survival @p"}) {
				server.runCommand(command);
			}
			// in each of the four ways, as each turns the square differently
			int yaw = 0;
			for (Wave.Kind kind : Wave.Kind.values()) {
				server.runCommand("tp @p 0.5 -60 0.5 " + yaw + " 10");
				yaw += 90;
				check(!alone(context, server, kind, false), kind + " hits who stands still");
				check(alone(context, server, kind, true), kind + " can be dodged");
			}
			wrong(context, server);
			leaves(context, server);
			whole(context, server);
		}
	}

	private static void lines() {
		Beam slant = new Beam(-1.0f, 0.0f, 1.0f, 2.0f);
		check(slant.touches(-0.3, 0.0, 0.3, 1.8), "through the middle");
		check(!slant.touches(0.5, 0.0, 1.1, 0.9), "past the corner");
		check(!new Beam(0.0f, 0.4f, 1.0f, 0.4f).touches(-0.7, 0.0, -0.1, 1.8), "it ends before");
	}

	/** One alone; whether it was dodged. */
	private static boolean alone(ClientGameTestContext context, TestServerContext server, Wave.Kind kind, boolean dodges) {
		server.runCommand("execute as @p at @s run laser test " + kind.name().toLowerCase(java.util.Locale.ROOT));
		context.waitTicks(3);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_BACK, "seen from behind"));
		int[] at = new int[1];
		boolean[] hit = new boolean[1];
		for (int i = 0; i < 200; i++) {
			if (dodges) {
				play(context);
			}
			context.waitTick();
			at[0] = i;
			boolean runs = server.computeOnServer(s -> LaserGame.of(player(s)) != null);
			if (i == 30 || i == 46) {
				context.takeScreenshot("laser_" + kind + (dodges ? "_dodges_" : "_stands_") + i);
			}
			if (!runs) {
				// dodged only if it had the time to pass
				hit[0] = i < (Wave.STARTS + 1.5) / LaserGame.speed(1);
				break;
			}
		}
		check(at[0] < 199, "it comes to an end");
		release(context);
		context.waitTicks(10);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_BACK, "one sees what has happened"));
		context.waitTicks(45);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.FIRST_PERSON, "as before again"));
		System.out.println("[laser] " + kind + (dodges ? " dodging" : " standing") + ": over after " + at[0] + ", hit " + hit[0]);
		return !hit[0];
	}

	/** Ducking does not help against the low one, nor jumping against the high one. */
	private static void wrong(ClientGameTestContext context, TestServerContext server) {
		for (Wave.Kind kind : new Wave.Kind[] {Wave.Kind.LOW, Wave.Kind.HIGH}) {
			server.runCommand("tp @p 0.5 -60 0.5 0 10");
			server.runCommand("execute as @p at @s run laser test " + kind.name().toLowerCase(java.util.Locale.ROOT));
			if (kind == Wave.Kind.LOW) {
				context.getInput().holdKey(o -> o.keyShift);
			} else {
				context.getInput().holdKey(o -> o.keyJump);
			}
			int ticks = 0;
			while (server.computeOnServer(s -> LaserGame.of(player(s)) != null)) {
				context.waitTick();
				ticks++;
			}
			context.getInput().releaseKey(o -> o.keyShift);
			context.getInput().releaseKey(o -> o.keyJump);
			System.out.println("[laser] the wrong thing against " + kind + ": over after " + ticks);
			check(ticks < (Wave.STARTS + 1.5) / LaserGame.speed(1), "the wrong thing against " + kind);
			context.waitTicks(15);
		}
	}

	private static void leaves(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 10");
		server.runCommand("execute as @p at @s run laser start");
		context.waitTicks(10);
		context.takeScreenshot("laser_countdown");
		server.runCommand("tp @p 6.5 -60 0.5 0 10");
		context.waitTicks(5);
		server.runOnServer(s -> check(LaserGame.of(player(s)) == null, "over for who leaves the square"));
		context.takeScreenshot("laser_left");
	}

	private static void whole(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 10");
		context.waitTicks(20);
		server.runCommand("execute as @p at @s run laser start");
		int most = LaserGame.PER_LEVEL * (FASTEST + 3);
		int dodged = 0;
		for (int i = 0; i < 4000 && dodged < most; i++) {
			play(context);
			context.waitTick();
			int before = dodged;
			dodged = server.computeOnServer(s -> LaserGame.of(player(s)) == null ? -1 : LaserGame.of(player(s)).dodged());
			check(dodged >= 0, "still in the game after " + before);
			if (i == 110 || i == 700 || i == 1200) {
				context.takeScreenshot("laser_game_" + i);
			}
		}
		check(dodged >= most, "all of them: " + dodged);
		System.out.println("[laser] dodged " + dodged + ", the last at level " + (1 + dodged / LaserGame.PER_LEVEL));
		release(context);
		// and then one stands still
		for (int i = 0; i < 200 && server.computeOnServer(s -> LaserGame.of(player(s)) != null); i++) {
			context.waitTick();
		}
		server.runOnServer(s -> check(LaserGame.of(player(s)) == null, "out"));
		context.waitTicks(3);
		context.takeScreenshot("laser_out");
	}

	private static boolean up;
	private static boolean down;
	private static int side;

	/** Sees what comes next, as a player does, and presses the key for it. */
	private static void play(ClientGameTestContext context) {
		boolean[] keys = new boolean[2];
		int[] way = new int[1];
		context.runOnClient(client -> {
			if (LaserDodgeClient.square() == null) {
				return;
			}
			Vec3 me = LaserDodgeClient.square().inside(client.player.position());
			way[0] = 0;
			double nearest = Double.MAX_VALUE;
			for (LaserDodgeClient.Coming coming : LaserDodgeClient.waves()) {
				double left = (coming.wave.ahead(coming.age) - me.z) / coming.wave.speed(); // ticks until it is here
				if (left * coming.wave.speed() < -0.8) {
					continue;
				}
				switch (coming.wave.kind()) {
					case LOW -> keys[0] |= left < 4.5 && left > 1.0;
					case HIGH -> keys[1] |= left < 5.0;
					case SIDE -> {
						if (left < nearest && left < 24.0) {
							nearest = left;
							Beam aimed = coming.wave.beams().get(0);
							Beam other = coming.wave.beams().get(1);
							double to = aimed.x0() + (other.x0() > aimed.x0() ? -0.8 : 0.8);
							way[0] = Math.abs(to - me.x) < 0.15 ? 0 : to > me.x ? 1 : -1;
						}
					}
				}
			}
		});
		if (keys[0] != up) {
			up = keys[0];
			if (up) context.getInput().holdKey(o -> o.keyJump); else context.getInput().releaseKey(o -> o.keyJump);
		}
		if (keys[1] != down) {
			down = keys[1];
			if (down) context.getInput().holdKey(o -> o.keyShift); else context.getInput().releaseKey(o -> o.keyShift);
		}
		if (way[0] != side) {
			if (side > 0) context.getInput().releaseKey(o -> o.keyRight);
			if (side < 0) context.getInput().releaseKey(o -> o.keyLeft);
			side = way[0];
			if (side > 0) context.getInput().holdKey(o -> o.keyRight);
			if (side < 0) context.getInput().holdKey(o -> o.keyLeft);
		}
	}

	private static void release(ClientGameTestContext context) {
		context.getInput().releaseKey(o -> o.keyJump);
		context.getInput().releaseKey(o -> o.keyShift);
		context.getInput().releaseKey(o -> o.keyLeft);
		context.getInput().releaseKey(o -> o.keyRight);
		up = down = false;
		side = 0;
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
