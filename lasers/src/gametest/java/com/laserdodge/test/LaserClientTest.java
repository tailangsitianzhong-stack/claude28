package com.laserdodge.test;

import com.laserdodge.Arena;
import com.laserdodge.Beam;
import com.laserdodge.LaserGame;
import com.laserdodge.Wave;
import com.laserdodge.client.LaserDodgeClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Plays with the real keys: each kind hits who stands still and misses who does the right thing, and a whole game can be played up to its fastest level.
 *
 *   xvfb-run -a ./gradlew :lasers:runClientGameTest -Plasers
 *
 * LASER_TEST=kinds or =game runs only that half.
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
			String only = System.getenv("LASER_TEST");
			if (!"game".equals(only)) {
				kinds(context, server);
			}
			if (!"kinds".equals(only)) {
				leaves(context, server);
				arena(context, server);
				whole(context, server);
				gone(context, server);
			}
		}
	}

	private static void kinds(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 10");
		arena(context, server);
		for (Wave.Kind kind : Wave.Kind.values()) {
			check(!alone(context, server, kind, false), kind + " hits who stands still");
			check(alone(context, server, kind, true), kind + " can be dodged");
		}
		wrong(context, server);
		gone(context, server);
		// in the other ways, as each turns the square differently
		Wave.Kind[] turned = {Wave.Kind.NET, Wave.Kind.SPIN, Wave.Kind.BIG};
		for (int i = 0; i < turned.length; i++) {
			server.runCommand("tp @p 0.5 -60 0.5 " + 90 * (i + 1) + " 10");
			context.waitTicks(5);
			check(!alone(context, server, turned[i], false), turned[i] + " hits, turned");
			check(alone(context, server, turned[i], true), turned[i] + " can be dodged, turned");
		}
	}

	private static void arena(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 10");
		context.waitTicks(10);
		server.runCommand("execute as @p at @s run laser arena");
		context.waitTicks(40);
		server.runOnServer(s -> check(player(s).getY() > -40 && Arena.find(player(s)).isPresent(), "on a stage high up: " + player(s).position()));
		context.takeScreenshot("laser_arena");
	}

	/** The stage is taken away again, and nothing of it is left. */
	private static void gone(ClientGameTestContext context, TestServerContext server) {
		BlockPos middle = server.computeOnServer(s -> Arena.find(player(s)).orElseThrow().middle());
		server.runCommand("execute as @p at @s run laser remove");
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).getY() < -50, "back on the ground: " + player(s).position());
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-30, -3, -30), middle.offset(30, 8, 30))) {
				check(player(s).level().isEmptyBlock(pos), "nothing left at " + pos);
			}
			check(player(s).getHealth() == player(s).getMaxHealth(), "unhurt");
		});
	}

	private static void lines() {
		Beam slant = new Beam(-1.0f, 0.0f, 1.0f, 2.0f);
		check(slant.touches(-0.3, 0.0, 0.3, 1.8), "through the middle");
		check(!slant.touches(0.5, 0.0, 1.1, 0.9), "past the corner");
		check(!new Beam(0.0f, 0.4f, 1.0f, 0.4f).touches(-0.7, 0.0, -0.1, 1.8), "it ends before");
	}

	/** One alone; whether it was dodged. */
	private static boolean alone(ClientGameTestContext context, TestServerContext server, Wave.Kind kind, boolean dodges) {
		int before = context.computeOnClient(client -> LaserDodgeClient.hits());
		server.runCommand("execute as @p at @s run laser test " + kind.name().toLowerCase(java.util.Locale.ROOT));
		context.waitTicks(3);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_BACK, "seen from behind"));
		int ticks = 0;
		for (; ticks < 300 && server.computeOnServer(s -> LaserGame.of(player(s)) != null); ticks++) {
			if (dodges) {
				play(context);
			}
			context.waitTick();
			if (dodges && (ticks == 14 || ticks == 27 || ticks == 40)) {
				context.takeScreenshot("laser_" + kind + "_" + ticks);
			}
		}
		check(ticks < 300, "it comes to an end");
		release(context);
		boolean hit = context.computeOnClient(client -> LaserDodgeClient.hits()) > before;
		context.waitTicks(10);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.THIRD_PERSON_BACK, "one sees what has happened"));
		context.waitTicks(45);
		context.runOnClient(client -> check(client.options.getCameraType() == CameraType.FIRST_PERSON, "as before again"));
		System.out.println("[laser] " + kind + (dodges ? " dodging" : " standing") + ": over after " + ticks + ", hit " + hit);
		return !hit;
	}

	/** Ducking does not help against the low one, nor jumping against the high one. */
	private static void wrong(ClientGameTestContext context, TestServerContext server) {
		for (Wave.Kind kind : new Wave.Kind[] {Wave.Kind.LOW, Wave.Kind.HIGH}) {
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
			context.waitTicks(55);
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
		context.waitTicks(20);
		server.runCommand("execute as @p at @s run laser start");
		int most = LaserGame.PER_LEVEL * (FASTEST + 3);
		int dodged = 0;
		int seen = 0;
		for (int i = 0; i < 6000 && dodged < most; i++) {
			play(context);
			context.waitTick();
			int before = dodged;
			dodged = server.computeOnServer(s -> LaserGame.of(player(s)) == null ? -1 : LaserGame.of(player(s)).dodged());
			check(dodged >= 0, "still in the game after " + before + ", had " + seen);
			int here = context.computeOnClient(client -> LaserDodgeClient.waves().stream().mapToInt(c -> 1 << c.wave.kind().ordinal()).reduce(0, (a, b) -> a | b));
			seen |= here;
			if (i == 110 || i == 500 || i == 900 || i == 1400) {
				context.takeScreenshot("laser_game_" + i);
			}
		}
		check(dodged >= most, "all of them: " + dodged);
		check(seen == (1 << Wave.Kind.values().length) - 1, "every kind has come: " + seen);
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
			AABB stands = new AABB(me.x - 0.3, 0.0, me.z - 0.3, me.x + 0.3, 1.8, me.z + 0.3);
			double goes = Double.NaN; // where to go to, for the one that is here first
			double nearest = Double.MAX_VALUE;
			for (LaserDodgeClient.Coming coming : LaserDodgeClient.waves()) {
				Wave wave = coming.wave;
				switch (wave.kind()) {
					case SPIN -> {
						for (int k = 0; k <= 3; k++) {
							keys[0] |= wave.hits(stands, stands, coming.age + k);
						}
					}
					case BIG -> {
						if (coming.age <= wave.warn() + Wave.FIRES && Math.abs(me.x - wave.from()) < Wave.LANE + 0.5) {
							double out = Wave.LANE + 0.75;
							double left = wave.from() - out;
							double right = wave.from() + out;
							goes = left < -4.0 ? right : right > 4.0 ? left : Math.abs(me.x - left) < Math.abs(me.x - right) ? left : right;
							nearest = 0.0;
						}
					}
					default -> {
						double left = (wave.ahead(coming.age) - me.z) / wave.speed(); // ticks until it is here
						if (left * wave.speed() < -0.8) {
							continue;
						}
						if (wave.kind() == Wave.Kind.LOW) {
							keys[0] |= left < 4.5 && left > 1.0;
						} else if (wave.kind() == Wave.Kind.HIGH) {
							keys[1] |= left < 5.0;
						} else if (left < nearest && left < 40.0) {
							nearest = left;
							if (wave.kind() == Wave.Kind.SIDE) {
								Beam aimed = wave.beams().get(0);
								goes = aimed.x0() + (wave.beams().get(1).x0() > aimed.x0() ? -0.8 : 0.8);
							} else {
								goes = wave.from();
								keys[1] |= left < 6.0 && wave.beams().get(2).y0() < 1.8f && Math.abs(me.x - wave.from()) < 0.45;
							}
						}
					}
				}
			}
			way[0] = Double.isNaN(goes) || Math.abs(goes - me.x) < 0.2 ? 0 : goes > me.x ? 1 : -1;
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
