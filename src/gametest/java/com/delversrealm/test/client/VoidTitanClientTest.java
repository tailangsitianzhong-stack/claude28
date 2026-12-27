package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;
import static com.delversrealm.test.client.HollowClientTest.hollow;
import static com.delversrealm.test.client.HollowClientTest.titan;
import static com.delversrealm.test.client.HollowClientTest.view;

import com.delversrealm.client.SkyView;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.dungeon.VoidCannon;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.VoidMark;
import com.delversrealm.enemy.VoidPart;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.ruins.AbyssSites;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** The Void King on his feet. "titan": every attack, whom it hits and whom it does not. "titan_eyes": the cannons, his eyes, and how he falls on his knees. */
public class VoidTitanClientTest implements FabricClientGameTest {
	private static final double KING = Hollow.TITAN;

	@Override
	public void runTest(ClientGameTestContext context) {
		boolean attacks = CavernsClientTest.enabled("titan");
		boolean eyes = CavernsClientTest.enabled("titan_eyes");
		boolean beam = CavernsClientTest.enabled("titan_beam");
		boolean film = CavernsClientTest.enabled("film_titan");
		if (!attacks && !eyes && !beam && !film) {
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
			HollowClientTest.go(context, server);
			server.runOnServer(s -> companions(player(s).level()).forEach(Entity::discard));
			view(server, 0.0, Hollow.CHAMBER, -14.0, 0.0f, 0.0f);
			HollowClientTest.tire(context, server);
			waitUntil(context, server, 300, "falling", s -> !hollow(s).inChamber(player(s).position()));
			waitUntil(context, server, 300, "he comes", s -> titan(s) != null);
			if (film) {
				films(context, server);
				return;
			}
			Ear ear = Ear.open(context);
			rise(context, server);
			if (attacks) {
				sweep(context, server);
				stomp(context, server);
				quake(context, server);
				rain(context, server);
				server.runOnServer(s -> titan(s).setHealth(titan(s).getMaxHealth() * 0.7f));
				does(context, server, "SWEEP", "sweep", 0.0, -30.0, 0.0f, -10.0f, 60, 74);
				does(context, server, "STOMP", "stomp", 0.0, -20.0, 0.0f, -10.0f, 60, 74);
				does(context, server, "QUAKE", "quake", 0.0, -38.0, 0.0f, 0.0f, 60, 74);
				waitUntil(context, server, 900, "he breathes", s -> {
					player(s).setHealth(player(s).getMaxHealth());
					if (!titan(s).busy()) {
						titan(s).playAmbientSound();
						return true;
					}
					return false;
				});
				context.waitTicks(3);
				ear.close(context, "titan", Set.of(), "monster.void.idle", "monster.void_titan.sweep.", "monster.void_titan.stomp.", "monster.void_titan.ring", "monster.void_titan.quake.", "monster.void_titan.crack", "monster.void_titan.rain.", "monster.void.c", "monster.void.roar", "monster.void.boulder");
			}
			if (eyes) {
				one(context, server);
				all(context, server);
				ear.close(context, "titan_eyes", Set.of(), "monster.void_titan.eye", "monster.void_titan.kneel", "monster.void_titan.push", "monster.void_cannon.", "monster.void_shell.", "monster.void.strain", "monster.void.glance", "monster.void.hurt");
			}
			if (beam) {
				stared(context, server);
				runs(context, server);
				whole(context, server);
				enraged(context, server);
				ear.close(context, "titan_beam", Set.of(), "monster.void_titan.beam", "monster.hollow.thrown");
			}
			System.out.println("[titan] done");
		}
	}

	/** Only on demand: what tools/sound_film.py makes films of. */
	private static void films(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("attribute @p minecraft:max_health base set 200");
		server.runCommand("attribute @p minecraft:knockback_resistance base set 1");
		SoundFilm.of(context, server, "void_titan_appears", () -> view(server, 0.0, 0.0, -40.0, 0.0f, -14.0f), 140, s -> {});
		film(context, server, "SWEEP", 90, 0.0f);
		film(context, server, "STOMP", 100, 0.0f);
		film(context, server, "QUAKE", 90, 0.0f);
		film(context, server, "RAIN", 110, 0.0f);
		film(context, server, "BEAM", 330, 0.0f);
		waitUntil(context, server, 400, "his eyes are open", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return titan(s).isDoing(Action.TIRED);
		});
		view(server, 0.0, 0.0, -40.0, 0.0f, -16.0f);
		SoundFilm.of(context, server, "void_titan_eyes", () -> {}, 150, s -> {
			if (titan(s).isDoing(Action.TIRED) && titan(s).actionTicks() > 25 && !titan(s).openEyes().isEmpty()) {
				Vec3 at = titan(s).eye(titan(s).openEyes().getFirst());
				Vec3 from = player(s).getEyePosition();
				titan(s).shot((net.minecraft.server.level.ServerLevel) player(s).level(), from, at.add(at.subtract(from).normalize()), player(s));
			}
		});
	}

	private static void film(ClientGameTestContext context, TestServerContext server, String deed, int ticks, float yaw) {
		waitUntil(context, server, 900, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return !titan(s).busy() && titan(s).openEyes().isEmpty();
		});
		view(server, 6.0, 0.0, -36.0, yaw, -14.0f);
		SoundFilm.of(context, server, "void_titan_" + deed.toLowerCase(java.util.Locale.ROOT), () -> server.runOnServer(s -> titan(s).rather(deed)), ticks, s -> player(s).setHealth(player(s).getMaxHealth()));
	}

	private static void rise(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			Vec3 at = player(s).position().subtract(hollow(s).point(0.0, 0.0, 0.0));
			System.out.println("[titan] landed at " + at);
			player(s).setHealth(player(s).getMaxHealth());
		});
		server.runCommand("attribute @p minecraft:max_health base set 100"); // whoever dies has everything begin again
		view(server, 0.0, 0.0, KING - 9.0, 0.0f, -10.0f);
		context.waitTicks(16);
		server.runOnServer(s -> System.out.println("[titan] blown away to " + player(s).position().subtract(hollow(s).point(0.0, 0.0, 0.0))));
		view(server, 0.0, 0.0, -20.0, 0.0f, -14.0f);
		int last = 16;
		for (int tick : new int[] {26, 60, 94, 112}) {
			context.waitTicks(tick - last);
			last = tick;
			context.takeScreenshot("titan_1_rise_" + tick);
		}
		waitUntil(context, server, 60, "he stands", s -> !titan(s).isRising());
		server.runOnServer(s -> check(cannons(s).size() == 4 && cannons(s).stream().allMatch(VoidCannon::isReady), "four cannons"));
	}

	private static List<VoidCannon> cannons(MinecraftServer s) {
		return player(s).level().getEntitiesOfClass(VoidCannon.class, hollow(s).bounds());
	}

	/** Has him do that while somebody stands there; pictures at those ticks. What that one has lost until the last of them. */
	private static float does(ClientGameTestContext context, TestServerContext server, String deed, String action, double x, double z, float yaw, float pitch, int... pictures) {
		begins(context, server, deed, action, x, z, yaw, pitch);
		int last = 0;
		for (int tick : pictures) {
			context.waitTicks(tick - last);
			last = tick;
			context.takeScreenshot("titan_" + deed.toLowerCase(Locale.ROOT) + "_" + (int) x + "_" + (int) z + "_" + tick);
		}
		return lost(server, deed + " at " + x + " " + z);
	}

	private static void begins(ClientGameTestContext context, TestServerContext server, String deed, String action, double x, double z, float yaw, float pitch) {
		view(server, 0.0, 0.0, -40.0, 0.0f, 0.0f);
		waitUntil(context, server, 900, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return !titan(s).busy() && titan(s).openEyes().isEmpty();
		});
		view(server, x, 0.0, z, yaw, pitch);
		context.waitTicks(2);
		server.runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			titan(s).rather(deed);
		});
		waitUntil(context, server, 60, "he begins: " + deed, s -> titan(s).busy() && titan(s).shownAction().animation().startsWith(action));
	}

	private static float lost(TestServerContext server, String what) {
		float lost = server.computeOnServer(s -> player(s).getMaxHealth() - player(s).getHealth());
		System.out.println("[titan] " + what + ": " + lost + ", now at " + server.computeOnServer(s -> player(s).position().subtract(hollow(s).point(0.0, 0.0, 0.0))));
		return lost;
	}

	private static void sweep(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "SWEEP", "sweep", 6.0, -8.0, 0.0f, -8.0f, 24, 44, 50, 54, 60, 80) > 12.0f, "his arm hits");
		check(does(context, server, "SWEEP", "sweep", 0.0, KING - 8.0, 180.0f, 0.0f, 54, 72) == 0.0f, "at his feet one is below it");
		check(does(context, server, "SWEEP", "sweep", 0.0, KING - 46.0, 0.0f, -8.0f, 30, 54, 72) == 0.0f, "it does not reach the way in");
	}

	private static void stomp(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "STOMP", "stomp", 6.0, KING - 8.0, 0.0f, -30.0f, 30, 42) > 12.0f, "his foot hits");
		check(does(context, server, "STOMP", "stomp", 0.0, -10.0, 0.0f, 0.0f, 36, 46, 56, 74) > 6.0f, "the ring hits");
		// and over them: whoever jumps in time
		begins(context, server, "STOMP", "stomp", 0.0, -14.0, 0.0f, 0.0f);
		for (int t = 0; t < 110; t++) {
			boolean near = server.computeOnServer(s -> player(s).level().getEntitiesOfClass(VoidMark.class, hollow(s).bounds(), m -> m.shape() == VoidMark.Shape.WAVE).stream().anyMatch(m -> {
				double left = player(s).position().subtract(m.position()).horizontalDistance() - m.a() - (m.b() - m.a()) * m.ripe(0.0f);
				return left > 3.0 && left < 7.0;
			}));
			if (near) {
				context.getInput().holdKey(options -> options.keyJump);
			} else {
				context.getInput().releaseKey(options -> options.keyJump);
			}
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyJump);
		float lost = lost(server, "jumping over three rings");
		check(lost == 0.0f, "whoever jumps in time is not hit");
	}

	private static void quake(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "QUAKE", "quake", 0.0, -29.0, 0.0f, 0.0f, 24, 44, 48, 54, 60, 66) > 8.0f, "the crack hits");
		begins(context, server, "QUAKE", "quake", 0.0, -29.0, 0.0f, 0.0f);
		context.waitTicks(20);
		view(server, 30.0 * Math.sin(Math.toRadians(12.0)), 0.0, KING - 21.0 - 30.0 * Math.cos(Math.toRadians(12.0)), 0.0f, 0.0f);
		context.waitTicks(20);
		context.takeScreenshot("titan_quake_between");
		context.waitTicks(30);
		check(lost(server, "between two cracks") == 0.0f, "between them one is safe");
	}

	private static void rain(ClientGameTestContext context, TestServerContext server) {
		check(does(context, server, "RAIN", "rain", 0.0, -28.0, 0.0f, -8.0f, 30, 44, 58, 66, 80) > 8.0f, "a rock from above");
	}

	// ---------------------------------------------------------------- the light of his great eye

	private static void picture(ClientGameTestContext context, int wait, String name) {
		context.waitTicks(wait);
		context.takeScreenshot("titan_beam_" + name);
	}

	private static void until(ClientGameTestContext context, TestServerContext server, Action what) {
		for (int t = 0; t < 90; t++) {
			if (server.computeOnServer(s -> titan(s).isDoing(what))) {
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("he never does " + what);
	}

	/** Whoever stands still is hit, falls through the floor and is thrown up again; the view is that from behind, and the king is in its middle. */
	private static void stared(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("attribute @p minecraft:max_health base set 200");
		begins(context, server, "BEAM", "beam_ready", 6.0, -14.0, 90.0f, 40.0f);
		picture(context, 6, "1_turns");
		picture(context, 14, "1_stares");
		context.runOnClient(client -> {
			check(SkyView.isUp(), "seen from behind");
			check(client.level.getEntitiesOfClass(VoidTitan.class, client.player.getBoundingBox().inflate(100.0)).getFirst().shouldRenderAtSqrDistance(150.0 * 150.0), "he is drawn from the other end of the cavern");
			Vec3 to = client.level.getEntitiesOfClass(VoidTitan.class, client.player.getBoundingBox().inflate(100.0)).getFirst().position().subtract(client.gameRenderer.getMainCamera().position());
			float off = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - client.gameRenderer.getMainCamera().yRot());
			check(Math.abs(off) < 2.0f, "he is in the middle: " + off);
		});
		picture(context, 24, "1_torn");
		until(context, server, Action.BEAM_AIM);
		picture(context, 12, "2_aims");
		picture(context, 12, "2_locked");
		float before = server.computeOnServer(s -> player(s).getHealth());
		until(context, server, Action.BEAM_FIRE);
		picture(context, 4, "3_fires");
		picture(context, 4, "3_fires");
		picture(context, 4, "3_fires");
		picture(context, 6, "3_fires");
		context.waitTicks(4);
		server.runOnServer(s -> {
			check(player(s).getHealth() < before, "it hits: " + before + " " + player(s).getHealth());
			check(titan(s).hollow().holes() > 150, "the floor melts: " + titan(s).hollow().holes());
		});
		// into the hole
		float had = server.computeOnServer(s -> {
			Vec3 way = titan(s).position().add(VoidTitan.way(titan(s).target()).at(0.6f));
			check(player(s).level().getBlockState(BlockPos.containing(way).below()).isAir(), "nothing where it was");
			player(s).setHealth(player(s).getMaxHealth());
			player(s).teleportTo(way.x, way.y, way.z);
			return player(s).getHealth();
		});
		picture(context, 7, "4_falls");
		waitUntil(context, server, 40, "thrown up again", s -> player(s).getHealth() < had && player(s).getY() > hollow(s).point(0.0, 0.0, 0.0).y - 0.1);
		context.takeScreenshot("titan_beam_4_thrown");
		server.runOnServer(s -> check(player(s).getHealth() <= had - player(s).getMaxHealth() * 0.39f, "that costs much: " + player(s).getHealth()));
		waitUntil(context, server, 400, "he is tired", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return titan(s).isDoing(Action.TIRED);
		});
		context.waitTicks(16);
		context.takeScreenshot("titan_beam_5_tired");
		context.runOnClient(client -> check(!SkyView.isAway(), "with their own eyes again"));
		server.runOnServer(s -> check(titan(s).openEyes().size() == 3, "three eyes: " + titan(s).openEyes().size()));
	}

	/** Whoever runs aside in time is not hit. */
	private static void runs(ClientGameTestContext context, TestServerContext server) {
		begins(context, server, "BEAM", "beam_ready", 26.0, 0.0, 0.0f, 0.0f);
		context.waitTicks(20);
		for (int shot = 0; shot < 3; shot++) {
			until(context, server, Action.BEAM_AIM);
			context.waitTicks(shot == 2 ? 32 : 10);
			context.getInput().holdKey(options -> options.keyRight);
			context.getInput().holdKey(options -> options.keySprint);
			until(context, server, Action.BEAM_FIRE);
			picture(context, 6, "6_runs" + shot);
			context.waitTicks(10);
			context.getInput().releaseKey(options -> options.keyRight);
			context.getInput().releaseKey(options -> options.keySprint);
			lost(server, "running from beam " + shot);
		}
		check(lost(server, "running from three beams") == 0.0f, "whoever runs is not hit");
	}

	private static void whole(ClientGameTestContext context, TestServerContext server) {
		view(server, 0.0, 34.0, 0.0, 180.0f, 88.0f);
		server.runOnServer(s -> player(s).setNoGravity(true));
		context.waitTicks(4);
		context.takeScreenshot("titan_beam_7_holes");
		server.runOnServer(s -> player(s).setNoGravity(false));
		waitUntil(context, server, 700, "the floor is whole again", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return titan(s).hollow().holes() == 0;
		});
		server.runOnServer(s -> {
			for (int x = -44; x <= 44; x++) {
				for (int z = -44; z <= 44; z++) {
					check(Math.hypot(x, z) > 44.0 || hollow(s).hasGround(x, z), "a hole is left at " + x + " " + z);
				}
			}
		});
	}

	/** Without being told: as soon as he is angry. */
	private static void enraged(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> titan(s).setHealth(titan(s).getMaxHealth() * 0.7f));
		waitUntil(context, server, 900, "he does it because he is angry", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return titan(s).isDoing(Action.BEAM_READY);
		});
		System.out.println("[titan] angry beams");
	}

	// ---------------------------------------------------------------- cannons

	/** Gets on that cannon with the use key. */
	private static void man(ClientGameTestContext context, TestServerContext server, int which) {
		Vec3 cannon = server.computeOnServer(s -> cannons(s).get(which).position().subtract(hollow(s).point(0.0, 0.0, 0.0)));
		view(server, cannon.x, 0.0, cannon.z - 1.9, 0.0f, 30.0f);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		waitUntil(context, server, 10, "on the cannon", s -> player(s).getVehicle() instanceof VoidCannon);
		context.waitTicks(3);
	}

	/** Aims at that place like a player, and fires. */
	private static void shoot(ClientGameTestContext context, TestServerContext server, Vec3 at) {
		context.runOnClient(client -> {
			LocalPlayer p = client.player;
			Vec3 way = at.subtract(p.getEyePosition());
			p.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
			p.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		});
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyAttack);
	}

	private static void tires(ClientGameTestContext context, TestServerContext server) {
		begins(context, server, "STOMP", "stomp", 0.0, -42.0, 0.0f, 0.0f);
		waitUntil(context, server, 120, "he leans on his hands", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return titan(s).isDoing(Action.TIRED);
		});
	}

	/** One eye alone: his hands are soft for a while, his face is out of reach, and then he recovers. */
	private static void one(ClientGameTestContext context, TestServerContext server) {
		begins(context, server, "SWEEP", "sweep", 0.0, -42.0, 0.0f, -8.0f);
		man(context, server, 2);
		float all = server.computeOnServer(s -> titan(s).getMaxHealth());
		shoot(context, server, server.computeOnServer(s -> titan(s).position().add(0.0, 18.0, 0.0)));
		context.waitTicks(4);
		context.takeScreenshot("titan_eyes_1_shell");
		context.waitTicks(16);
		server.runOnServer(s -> check(titan(s).getHealth() == all, "nothing gets through while his eyes are shut"));
		waitUntil(context, server, 120, "he leans on his hands", s -> titan(s).isDoing(Action.TIRED));
		context.waitTicks(8);
		context.takeScreenshot("titan_eyes_2_open");
		int before = server.computeOnServer(s -> titan(s).openEyes().size());
		check(before == 2, "two are open at first: " + before);
		server.runOnServer(s -> {
			VoidPart hand = titan(s).parts().get(1);
			hand.hurtServer(player(s).level(), s.overworld().damageSources().playerAttack(player(s)), 30.0f);
			check(titan(s).getHealth() == all, "nor does a sword");
		});
		shoot(context, server, server.computeOnServer(s -> titan(s).eye(titan(s).openEyes().getFirst())));
		waitUntil(context, server, 40, "an eye is shot", s -> titan(s).openEyes().size() == 1);
		context.waitTicks(4);
		context.takeScreenshot("titan_eyes_3_shot");
		server.runOnServer(s -> {
			VoidTitan titan = titan(s);
			check(titan.getHealth() < all, "that hurts him");
			check(titan.isOpen(VoidPart.Which.RIGHT) && !titan.isOpen(VoidPart.Which.FACE), "his hands, not his face");
			player(s).stopRiding();
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
		});
		view(server, 11.0, 0.0, KING - 20.0, 0.0f, 0.0f);
		context.waitTicks(16);
		context.takeScreenshot("titan_eyes_4_hand");
		float had = server.computeOnServer(s -> titan(s).getHealth());
		server.runOnServer(s -> {
			VoidPart hand = titan(s).parts().get(1);
			System.out.println("[titan] his hand is at " + hand.position().subtract(titan(s).position()) + ", " + hand.distanceTo(player(s)) + " away");
			check(hand.canBeSeenAsEnemy(), "companions see it too");
		});
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(4);
		server.runOnServer(s -> check(titan(s).getHealth() < had, "a sword reaches his hand, as a player strikes: " + had + " " + titan(s).getHealth()));
		waitUntil(context, server, 300, "he recovers", s -> titan(s).isDoing(Action.RECOVER));
		server.runOnServer(s -> check(titan(s).openEyes().isEmpty(), "his eyes are shut again"));
		context.waitTicks(20);
	}

	private static void all(ClientGameTestContext context, TestServerContext server) {
		tires(context, server);
		man(context, server, 1);
		for (int shots = 0; shots < 3 && server.computeOnServer(s -> !titan(s).openEyes().isEmpty()); shots++) {
			int open = server.computeOnServer(s -> titan(s).openEyes().size());
			shoot(context, server, server.computeOnServer(s -> titan(s).eye(titan(s).openEyes().getFirst())));
			waitUntil(context, server, 40, "an eye is shot", s -> titan(s).openEyes().size() < open);
			context.waitTicks(28);
		}
		waitUntil(context, server, 60, "he falls on his knees", s -> titan(s).isKneeling());
		context.takeScreenshot("titan_eyes_5_kneels");
		server.runOnServer(s -> player(s).stopRiding());
		view(server, 0.0, 0.0, KING - 27.0, 0.0f, -8.0f);
		context.waitTicks(40);
		context.takeScreenshot("titan_eyes_6_head_down");
		view(server, 0.0, 0.0, KING - 15.5, 0.0f, -10.0f);
		context.waitTicks(4);
		context.takeScreenshot("titan_eyes_7_head");
		float had = server.computeOnServer(s -> titan(s).getHealth());
		float mine = server.computeOnServer(s -> player(s).getHealth());
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(4);
		server.runOnServer(s -> {
			ServerPlayer p = player(s);
			check(titan(s).getHealth() < had, "a sword reaches his head: " + had + " " + titan(s).getHealth());
			check(p.getHealth() == mine, "he does nothing");
		});
		waitUntil(context, server, 300, "he rises", s -> titan(s).isDoing(Action.KNEEL_RISE));
		context.waitTicks(46);
		server.runOnServer(s -> check(player(s).position().distanceTo(titan(s).position()) > 20.0, "and nobody is next to him: " + player(s).position().distanceTo(titan(s).position())));
		context.takeScreenshot("titan_eyes_8_risen");
	}
}
