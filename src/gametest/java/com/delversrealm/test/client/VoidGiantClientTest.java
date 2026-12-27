package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;
import static com.delversrealm.test.client.HollowClientTest.giant;
import static com.delversrealm.test.client.HollowClientTest.hollow;
import static com.delversrealm.test.client.HollowClientTest.view;

import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidPart;
import com.delversrealm.ruins.AbyssSites;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

/** The Void King in his pit: how he comes up, and every one of his attacks, whom it hits and whom it does not. */
public class VoidGiantClientTest implements FabricClientGameTest {
	/** To the way in from the middle of the chamber: he stands at {@link Hollow#KING}. */
	private static final double KING = Hollow.KING;

	@Override
	public void runTest(ClientGameTestContext context) {
		boolean film = CavernsClientTest.enabled("film_giant");
		if (!CavernsClientTest.enabled("giant") && !film) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamerule natural_health_regeneration false", "difficulty normal", "gamemode creative @p"}) {
				server.runCommand(cmd);
			}
			AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.castle(kingdom(s), 0, 0));
			BlockPos base = site.altar();
			Direction facing = site.facing();
			HollowClientTest.key(context, server, base, facing);
			Ear ear = Ear.open(context);
			HollowClientTest.go(context, server);
			server.runOnServer(s -> companions(player(s).level()).forEach(Entity::discard));
			if (film) {
				films(context, server);
				return;
			}
			emerge(context, server);
			slam(context, server);
			sweep(context, server);
			clap(context, server);
			laser(context, server);
			hurl(context, server);
			rubble(context, server);
			angry(context, server);
			watch(context, server);
			ear.close(context, "giant", Set.of("monster.void_giant.collapse.tell"), "monster.void_giant.", "monster.void.roar", "monster.void.thud", "monster.void.crash", "monster.void.strain", "monster.void.ceiling", "monster.void.boulder");
		}
	}

	/** Only on demand: what tools/sound_film.py makes films of. */
	private static void films(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("attribute @p minecraft:knockback_resistance base set 1");
		waitUntil(context, server, 400, "he comes", s -> giant(s) != null);
		SoundFilm.of(context, server, "void_giant_appears", () -> view(server, 0.0, Hollow.CHAMBER, KING - 24.0, 0.0f, -14.0f), 150, s -> {});
		film(context, server, "SLAM", 5.0, KING - 34.0, -8.0f, 90);
		film(context, server, "SWEEP", 0.0, KING - 34.0, -8.0f, 70);
		film(context, server, "LASER", 0.0, KING - 34.0, -8.0f, 90);
		film(context, server, "THROW", 6.0, KING - 34.0, -8.0f, 95);
		film(context, server, "RUBBLE", 6.0, KING - 34.0, -8.0f, 90);
	}

	private static void film(ClientGameTestContext context, TestServerContext server, String deed, double x, double z, float pitch, int ticks) {
		waitUntil(context, server, 400, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return !giant(s).busy();
		});
		server.runOnServer(s -> giant(s).hollow().crush(player(s).position(), 100.0));
		view(server, x, Hollow.CHAMBER, z, 0.0f, pitch);
		SoundFilm.of(context, server, "void_giant_" + deed.toLowerCase(java.util.Locale.ROOT), () -> server.runOnServer(s -> giant(s).rather(deed)), ticks, s -> player(s).setHealth(player(s).getMaxHealth()));
	}

	private static void emerge(ClientGameTestContext context, TestServerContext server) {
		view(server, 0.0, Hollow.CHAMBER, -14.0, 0.0f, -2.0f);
		waitUntil(context, server, 300, "he comes", s -> giant(s) != null);
		int at = 0;
		for (int tick : new int[] {30, 60, 94, 112}) {
			context.waitTicks(tick - at);
			at = tick;
			context.takeScreenshot("giant_1_emerge_" + tick);
		}
		waitUntil(context, server, 100, "he is up", s -> !giant(s).isEmerging());
		context.waitTicks(6);
		context.takeScreenshot("giant_2_idle");
	}

	/** Has him do that while somebody stands there; pictures at those ticks. True if that one was hurt until the last of them. */
	private static float does(ClientGameTestContext context, TestServerContext server, String deed, String action, double x, double z, float yaw, float pitch, int... pictures) {
		waitUntil(context, server, 400, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return !giant(s).busy();
		});
		server.runOnServer(s -> {
			giant(s).hollow().crush(player(s).position(), 100.0);
			player(s).setHealth(player(s).getMaxHealth());
			player(s).invulnerableTime = 0;
		});
		view(server, x, Hollow.CHAMBER, z, yaw, pitch);
		context.waitTicks(2);
		server.runOnServer(s -> giant(s).rather(deed));
		waitUntil(context, server, 60, "he begins: " + deed, s -> giant(s).busy() && giant(s).shownAction().animation().startsWith(action));
		int last = 0;
		for (int tick : pictures) {
			context.waitTicks(tick - last);
			last = tick;
			context.takeScreenshot("giant_" + deed.toLowerCase(java.util.Locale.ROOT) + "_" + (int) x + "_" + (int) z + "_" + tick);
		}
		float lost = server.computeOnServer(s -> player(s).getMaxHealth() - player(s).getHealth());
		System.out.println("[giant] " + deed + " at " + x + " " + z + ": " + lost + ", now at " + server.computeOnServer(s -> player(s).position().subtract(hollow(s).point(0.0, Hollow.CHAMBER, 0.0))));
		return lost;
	}

	private static void slam(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "SLAM", "pit_slam", 6.0, KING - 22.0, 0.0f, 0.0f, 16, 24, 27, 34) > 8.0f, "his hand hits");
		waitUntil(context, server, 60, "his hand lies there", s -> giant(s).isOpen(VoidPart.Which.FACE) && giant(s).shownAction().animation().startsWith("pit_down"));
		view(server, 0.0, Hollow.CHAMBER, KING - 22.0, 0.0f, 0.0f);
		context.waitTicks(20);
		context.takeScreenshot("giant_slam_down");
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
			VoidPart open = giant(s).parts().stream().filter(part -> part.which() != VoidPart.Which.FACE && giant(s).isOpen(part.which())).findFirst().orElseThrow();
			p.setPos(open.position());
			System.out.println("[giant] his hand is at " + open.position().subtract(hollow(s).point(0.0, Hollow.CHAMBER, 0.0)) + ", and it can be reached: " + open.canBeSeenAsEnemy());
			float before = giant(s).getHealth();
			p.attack(open);
			System.out.println("[giant] a sword takes " + (before - giant(s).getHealth()) + " of " + giant(s).getMaxHealth());
			check(giant(s).getHealth() < before, "a sword reaches his hand");
		});
		check(does(context, server, "SLAM", "pit_slam", 0.0, Hollow.BACK + 2.0, 0.0f, 0.0f, 30, 60) < 8.0f, "at the other end there is only the wave");
	}

	private static void sweep(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "SWEEP", "pit_sweep", 5.0, KING - 23.0, 0.0f, 0.0f, 14, 30, 35, 40, 48) > 8.0f, "his arm hits");
		check(does(context, server, "SWEEP", "pit_sweep", 0.0, KING - 11.0, 0.0f, -15.0f, 34, 50) == 0.0f, "close to the pit one is below it");
	}

	private static void clap(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "CLAP", "pit_clap", 2.0, KING - 25.0, 0.0f, 0.0f, 20, 28, 31, 40) > 8.0f, "between his hands");
	}

	private static void laser(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "LASER", "pit_laser", 4.0, KING - 26.0, 0.0f, 0.0f, 16, 32, 44, 62) > 6.0f, "where he aims");
		waitUntil(context, server, 100, "he has time", s -> !giant(s).busy());
		server.runOnServer(s -> giant(s).rather("LASER"));
		waitUntil(context, server, 60, "again", s -> giant(s).busy());
		context.waitTicks(8);
		server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
		view(server, 0.0, Hollow.CHAMBER, KING - 14.0, 0.0f, -10.0f);
		context.waitTicks(58);
		server.runOnServer(s -> check(player(s).getHealth() == player(s).getMaxHealth(), "whoever has left the line is safe: " + player(s).getHealth()));
		// behind a rock
		waitUntil(context, server, 100, "he has time", s -> !giant(s).busy());
		view(server, 0.0, Hollow.CHAMBER, KING - 32.0, 0.0f, 0.0f);
		server.runOnServer(s -> {
			for (int x = -2; x <= 2; x++) {
				giant(s).hollow().rock(hollow(s).point(x * 1.0, Hollow.CHAMBER, KING - 27.5));
			}
			giant(s).rather("LASER");
			player(s).setHealth(player(s).getMaxHealth());
		});
		waitUntil(context, server, 60, "again", s -> giant(s).busy());
		context.waitTicks(44);
		context.takeScreenshot("giant_laser_behind_rock");
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(player(s).getHealth() == player(s).getMaxHealth(), "safe behind a rock: " + player(s).getHealth());
			giant(s).hollow().crush(player(s).position(), 100.0);
		});
	}

	private static void hurl(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "THROW", "pit_throw", -6.0, KING - 25.0, 0.0f, -5.0f, 24, 42, 52, 62, 70) > 8.0f, "a rock hits");
		server.runOnServer(s -> check(giant(s).hollow().rocks() == 0, "it breaks on whoever it hits, and does not wall them in"));
		waitUntil(context, server, 100, "he has time", s -> !giant(s).busy());
		server.runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			giant(s).rather("THROW");
		});
		waitUntil(context, server, 60, "another", s -> giant(s).isDoing(DungeonMonster.Action.PIT_THROW));
		context.waitTicks(50);
		view(server, 10.0, Hollow.CHAMBER, KING - 30.0, 30.0f, 0.0f);
		context.waitTicks(20);
		server.runOnServer(s -> check(giant(s).hollow().rocks() == 1 && player(s).getHealth() == player(s).getMaxHealth(), "dodged, and it stays"));
		context.takeScreenshot("giant_throw_rock_left");
	}

	private static void rubble(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "RUBBLE", "pit_rubble", 0.0, KING - 32.0, 0.0f, -5.0f, 23, 40, 48, 58, 90) > 8.0f, "a rock from above");
	}

	private static void angry(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> giant(s).setHealth(giant(s).getMaxHealth() * 0.5f));
	}

	/** How it looks to somebody who is not meant. */
	private static void watch(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			player(s).setGameMode(GameType.CREATIVE);
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
			var target = CompanionContracts.recruit(player(s).level(), player(s), hollow(s).point(3.0, Hollow.CHAMBER, KING - 24.0), CompanionJob.WARRIOR);
			target.setNoAi(true);
			target.setInvulnerable(true);
		});
		for (String[] deed : new String[][] {{"LASER", "10", "24", "34", "46", "56"}, {"THROW", "30", "47", "56", "66", "74"}, {"SWEEP", "18", "28", "33", "38"}, {"SLAM", "16", "25", "28", "38", "70"}, {"CLAP", "20", "29", "32", "42"}, {"RUBBLE", "30", "46", "52", "62", "80"}}) {
			waitUntil(context, server, 400, "he has time", s -> !giant(s).busy());
			view(server, -17.0, Hollow.CHAMBER + 9.0, Hollow.BACK + 1.0, -30.0f, 20.0f);
			server.runOnServer(s -> {
				giant(s).hollow().crush(player(s).position(), 100.0);
				giant(s).rather(deed[0]);
			});
			waitUntil(context, server, 100, "he begins", s -> giant(s).busy());
			int last = 0;
			for (int i = 1; i < deed.length; i++) {
				int tick = Integer.parseInt(deed[i]);
				context.waitTicks(tick - last);
				last = tick;
				context.takeScreenshot("giant_watch_" + deed[0].toLowerCase(java.util.Locale.ROOT) + "_" + tick);
			}
		}
		server.runOnServer(s -> {
			VoidGiant giant = giant(s);
			giant.setHealth(1.0f);
			check(giant.isSpent(), "he has had enough");
		});
		System.out.println("[giant] done");
	}
}
