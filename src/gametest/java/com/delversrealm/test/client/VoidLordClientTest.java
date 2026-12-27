package com.delversrealm.test.client;

import static com.delversrealm.test.client.AbyssClientTest.kingdom;
import static com.delversrealm.test.client.DungeonClientTest.check;
import static com.delversrealm.test.client.DungeonClientTest.companions;
import static com.delversrealm.test.client.DungeonClientTest.player;
import static com.delversrealm.test.client.DungeonClientTest.waitUntil;
import static com.delversrealm.test.client.HollowClientTest.hollow;
import static com.delversrealm.test.client.HollowClientTest.titan;
import static com.delversrealm.test.client.HollowClientTest.view;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.dungeon.Hollow;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.VoidLord;
import com.delversrealm.enemy.VoidMark;
import com.delversrealm.enemy.VoidShade;
import com.delversrealm.ruins.AbyssSites;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The last form of the Void King. "lord": his blows; "lord_tricks": what is not as it looks; "lord_storm": what he does when he has lost much, and his end. */
public class VoidLordClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		boolean blows = CavernsClientTest.enabled("lord");
		boolean tricks = CavernsClientTest.enabled("lord_tricks");
		boolean storm = CavernsClientTest.enabled("lord_storm");
		boolean film = CavernsClientTest.enabled("film_lord");
		if (!blows && !tricks && !storm && !film) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamerule natural_health_regeneration false", "difficulty normal", "gamemode creative @p"}) {
				server.runCommand(cmd);
			}
			AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.castle(kingdom(s), 0, 0));
			HollowClientTest.key(context, server, site.altar(), site.facing());
			HollowClientTest.go(context, server);
			server.runOnServer(s -> companions(player(s).level()).forEach(Entity::discard));
			view(server, 0.0, Hollow.CHAMBER, -14.0, 0.0f, 0.0f);
			HollowClientTest.tire(context, server);
			waitUntil(context, server, 300, "falling", s -> !hollow(s).inChamber(player(s).position()));
			waitUntil(context, server, 500, "the titan stands", s -> titan(s) != null && !titan(s).isRising());
			server.runCommand("attribute @p minecraft:max_health base set 200");
			if (film) {
				films(context, server);
				return;
			}
			Ear ear = Ear.open(context);
			comes(context, server, blows);
			if (blows) {
				blows(context, server);
				waitUntil(context, server, 900, "he breathes", s -> {
					player(s).setHealth(player(s).getMaxHealth());
					if (!lord(s).busy()) {
						lord(s).playAmbientSound();
						return true;
					}
					return false;
				});
				context.waitTicks(3);
				ear.close(context, "lord", Set.of(), "monster.void_king.idle", "monster.void_king.emerge", "monster.void_king.land", "monster.void_king.slash", "monster.void_king.delay", "monster.void_king.combo", "monster.void_king.dash", "monster.void_king.seed", "monster.void_king.burst", "monster.void_king.cast", "monster.void_king.backstab", "monster.void_king.behind", "monster.void_king.vanish", "monster.void_king.step", "monster.void_titan.shrink", "monster.hollow.closes");
			}
			if (tricks) {
				tricks(context, server);
				ear.close(context, "lord_tricks", Set.of(), "monster.void_king.hurt", "monster.void_king.split", "monster.void_king.appear", "monster.void_king.shade", "monster.void_king.found", "monster.void_king.counter", "monster.void_king.parry", "monster.void_king.tired");
			}
			if (storm) {
				storm(context, server);
				ends(context, server);
				ear.close(context, "lord_storm", Set.of(), "monster.void_king.storm", "monster.void_king.death", "monster.void_king.shatter", "monster.hollow.opens");
			}
			System.out.println("[lord] done");
		}
	}

	static VoidLord lord(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.VOID_LORD, e -> true).stream().findFirst().orElse(null);
	}

	private static List<? extends VoidShade> shades(MinecraftServer s) {
		return s.getLevel(Dungeons.DUNGEON).getEntities(ModEnemies.VOID_SHADE, e -> true);
	}

	private static void picture(ClientGameTestContext context, int wait, String name) {
		context.waitTicks(wait);
		context.takeScreenshot("lord_" + name);
	}

	private static Vec3 of(MinecraftServer s, Vec3 at) {
		return at.subtract(hollow(s).point(0.0, 0.0, 0.0));
	}

	/** Only on demand: what tools/sound_film.py makes films of. */
	private static void films(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> client.options.hideGui = true);
		server.runCommand("attribute @p minecraft:knockback_resistance base set 1");
		view(server, 0.0, 0.0, -30.0, 0.0f, -14.0f);
		waitUntil(context, server, 900, "the titan has time", s -> !titan(s).busy());
		SoundFilm.of(context, server, "void_king_appears", () -> server.runOnServer(s -> titan(s).setHealth(1.0f)), 270, s -> {
			if (lord(s) != null && lord(s).actionTicks() == 1) {
				player(s).teleportTo(hollow(s).point(0.0, 0.0, -2.0).x, hollow(s).point(0.0, 0.0, -2.0).y, hollow(s).point(0.0, 0.0, -2.0).z);
				look(s);
			}
		});
		waitUntil(context, server, 600, "he is there", s -> lord(s) != null && !lord(s).isEmerging());
		film(context, server, "SLASH", Action.SLASH, 40);
		film(context, server, "DELAY", Action.DELAY_SLASH, 60);
		film(context, server, "COMBO", Action.COMBO, 60);
		film(context, server, "DASH", Action.DASH, 80);
		film(context, server, "BACKSTAB", Action.VANISH, 60);
		film(context, server, "CAST", Action.CAST, 80);
		film(context, server, "SPLIT", Action.SPLIT, 150);
		film(context, server, "COUNTER", Action.COUNTER, 60);
		film(context, server, "STORM", Action.STORM_RISE, 340);
		waitUntil(context, server, 900, "he is tired", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return lord(s).isDoing(Action.TIRED);
		});
		view(server, 0.0, 0.0, -5.0, 0.0f, 5.0f);
		look(server);
		context.waitTicks(4);
		SoundFilm.of(context, server, "void_king_dies", () -> server.runOnServer(s -> {
			lord(s).setHealth(0.05f);
			lord(s).invulnerableTime = 0;
			player(s).attack(lord(s));
		}), 200, s -> {});
	}

	private static void film(ClientGameTestContext context, TestServerContext server, String deed, Action first, int ticks) {
		begins(context, server, deed, first, 0.0, -12.0); // the way to him is not worth seeing: once for that
		waitUntil(context, server, 700, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			if (lord(s).isDone() && shades(s).isEmpty()) {
				lord(s).rather(deed);
				return true;
			}
			return false;
		});
		if (server.computeOnServer(s -> player(s).position().subtract(lord(s).position()).horizontalDistance()) > 12.0) { // thrown back by the last one
			view(server, 0.0, 0.0, -9.0, 0.0f, 0.0f);
		}
		SoundFilm.of(context, server, "void_king_" + deed.toLowerCase(java.util.Locale.ROOT), () -> {}, ticks, s -> {
			player(s).setHealth(player(s).getMaxHealth());
			if (lord(s) != null && lord(s).isGuarding() && lord(s).actionTicks() > 24) {
				player(s).attack(lord(s));
			}
			look(s);
		});
	}

	/** Out of the titan; whoever is far away is drawn in by the dark. */
	private static void comes(ClientGameTestContext context, TestServerContext server, boolean pictures) {
		view(server, 0.0, 0.0, -38.0, 0.0f, -6.0f);
		server.runOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			titan(s).setHealth(1.0f);
		});
		waitUntil(context, server, 200, "the titan is gone", s -> titan(s) == null);
		int[] when = {12, 26, 40};
		for (int i = 0; i < when.length; i++) {
			context.waitTicks(when[i] - (i == 0 ? 0 : when[i - 1]));
			if (pictures) {
				context.takeScreenshot("lord_0_dark_" + when[i]);
			}
		}
		waitUntil(context, server, 60, "he comes", s -> lord(s) != null);
		server.runOnServer(s -> {
			Vec3 at = of(s, player(s).position());
			System.out.println("[lord] drawn in to " + at);
			check(at.horizontalDistance() < Hollow.NARROW, "inside of the dark");
			check(player(s).level().getBlockState(hollow(s).at(21, 2, 0)).is(Blocks.BARRIER), "nobody gets out");
		});
		view(server, 0.0, 0.0, 0.0, 0.0f, 0.0f);
		for (int t : new int[] {14, 8, 10, 10, 4}) {
			context.waitTicks(t);
			if (pictures) {
				context.takeScreenshot("lord_1_emerge_" + server.computeOnServer(s -> lord(s).actionTicks()));
			}
		}
		check(lost(server, "his first cut from ten blocks away") == 0.0f, "ten blocks away one is safe");
		waitUntil(context, server, 60, "he is there", s -> !lord(s).isEmerging());
		context.waitTicks(4);
		if (pictures) {
			picture(context, 6, "2_he");
		}
	}

	private static float lost(TestServerContext server, String what) {
		return server.computeOnServer(s -> {
			float lost = player(s).getMaxHealth() - player(s).getHealth();
			System.out.println("[lord] " + what + ": " + lost + ", at " + of(s, player(s).position()) + ", he at " + of(s, lord(s).position()) + " " + lord(s).shownAction());
			return lost;
		});
	}

	/** Looks at him and has him do that. */
	private static void begins(ClientGameTestContext context, TestServerContext server, String deed, Action first, double x, double z) {
		server.runOnServer(s -> lord(s).rather("DASH")); // so that he does nothing else after what he is doing now
		waitUntil(context, server, 500, "he has time", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			if (lord(s).isDone() && shades(s).isEmpty()) { // what bursts would push them
				lord(s).rather(deed);
				return true;
			}
			return false;
		});
		view(server, x, 0.0, z, 0.0f, 0.0f);
		waitUntil(context, server, 200, "he begins: " + deed, s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return lord(s).isDoing(first);
		});
		look(server);
	}

	private static void look(TestServerContext server) {
		server.runOnServer(s -> player(s).lookAt(EntityAnchorArgument.Anchor.EYES, lord(s).position().add(0.0, 1.6, 0.0)));
	}

	private static void done(ClientGameTestContext context, TestServerContext server, String what) {
		waitUntil(context, server, 400, what + " is over", s -> lord(s).isDone());
	}

	private static void run(ClientGameTestContext context, TestServerContext server, int ticks, boolean back) {
		context.getInput().holdKey(options -> back ? options.keyDown : options.keyRight);
		context.waitTicks(ticks);
		context.getInput().releaseKey(options -> back ? options.keyDown : options.keyRight);
	}

	private static void blows(ClientGameTestContext context, TestServerContext server) {
		begins(context, server, "SLASH", Action.SLASH, 0.0, -8.0);
		picture(context, 4, "3_slash_4");
		picture(context, 3, "3_slash_7");
		picture(context, 2, "3_slash_9");
		context.waitTicks(3);
		check(lost(server, "slash") > 5.0f, "the cut hits");
		begins(context, server, "DELAY", Action.DELAY_SLASH, 0.0, -8.0);
		picture(context, 7, "4_delay_7");
		picture(context, 11, "4_delay_18");
		check(lost(server, "not yet") == 0.0f, "it does not come when one expects it");
		picture(context, 10, "4_delay_28");
		context.waitTicks(6);
		check(lost(server, "delayed slash") > 9.0f, "but later, and harder");
		begins(context, server, "COMBO", Action.COMBO, 0.0, -8.0);
		picture(context, 8, "5_combo_8");
		picture(context, 8, "5_combo_16");
		picture(context, 13, "5_combo_29");
		context.waitTicks(4);
		check(lost(server, "three cuts") > 18.0f, "three cuts");
		begins(context, server, "SLASH", Action.SLASH, 0.0, -8.0);
		run(context, server, 12, true);
		check(lost(server, "stepping back from the cut") == 0.0f, "whoever steps back is not hit");
		begins(context, server, "DASH", Action.DASH, 0.0, -8.0);
		picture(context, 6, "6_dash_6");
		picture(context, 3, "6_dash_9");
		context.waitTicks(5);
		check(lost(server, "dash") > 5.0f, "through whoever stands there");
		picture(context, 4, "6_dash_shapes");
		check(server.computeOnServer(s -> shades(s).stream().filter(VoidShade::isStill).count()) >= 1, "it leaves shapes behind");
		Vec3 shape = server.computeOnServer(s -> {
			player(s).setHealth(player(s).getMaxHealth());
			player(s).invulnerableTime = 0;
			return of(s, shades(s).getFirst().position());
		});
		view(server, shape.x, 0.0, shape.z, 0.0f, 0.0f);
		context.waitTicks(20);
		check(lost(server, "beside a shape that bursts") > 5.0f, "they burst");
		done(context, server, "dash");
		begins(context, server, "CAST", Action.CAST, 0.0, -10.0);
		picture(context, 17, "7_cast_17");
		picture(context, 16, "7_cast_33");
		context.waitTicks(24);
		check(lost(server, "lights that come late") > 8.0f, "standing still in them");
		begins(context, server, "CAST", Action.CAST, -10.0, -4.0);
		context.waitTicks(12);
		run(context, server, 40, false);
		context.waitTicks(4);
		check(lost(server, "walking away from them") == 0.0f, "whoever keeps walking is not hit");
		// how he moves when he is let be
		server.runOnServer(s -> lord(s).setHealth(lord(s).getMaxHealth() * 0.45f));
		begins(context, server, "DASH", Action.DASH, 0.0, -8.0);
		context.waitTicks(2 * 18 + 8);
		check(server.computeOnServer(s -> lord(s).isDoing(Action.DASH)), "three dashes when he is angry");
		picture(context, 0, "6_dash_angry");
		byHimself(context, server);
	}

	/** Nobody tells him anything: he does all he can, and never stands around. */
	private static void byHimself(ClientGameTestContext context, TestServerContext server) {
		done(context, server, "dashes");
		server.runOnServer(s -> {
			lord(s).setHealth(lord(s).getMaxHealth());
			lord(s).asHeLikes();
		});
		java.util.Map<Action, Integer> did = new java.util.EnumMap<>(Action.class);
		int idle = 0;
		int longest = 0;
		Action was = null;
		for (int t = 0; t < 1000; t++) {
			Action now = server.computeOnServer(s -> {
				player(s).setHealth(player(s).getMaxHealth());
				check(of(s, lord(s).position()).horizontalDistance() < Hollow.NARROW, "he stays inside");
				return lord(s).busy() ? lord(s).shownAction() : null;
			});
			if (now != null && now != was) {
				did.merge(now, 1, Integer::sum);
			}
			was = now;
			idle = now == null ? idle + 1 : 0;
			longest = Math.max(longest, idle);
			context.waitTick();
		}
		System.out.println("[lord] by himself: " + did + ", the longest pause " + longest);
		// which of the eight come before the storm is up to him
		long kinds = List.of(Action.SLASH, Action.DELAY_SLASH, Action.COMBO, Action.DASH, Action.BACKSTAB, Action.CAST, Action.SPLIT, Action.COUNTER).stream().filter(did::containsKey).count();
		check(kinds >= 5, "he knows more than " + kinds);
		check(did.containsKey(Action.STORM_IDLE), "after a while the storm comes by itself");
		check(longest <= 80, "he stands around for " + longest);
	}

	private static void tricks(ClientGameTestContext context, TestServerContext server) {
		begins(context, server, "BACKSTAB", Action.VANISH, 0.0, -6.0);
		picture(context, 4, "8_vanish_4");
		context.waitTicks(13);
		Vec3 mark = server.computeOnServer(s -> player(s).level().getEntitiesOfClass(VoidMark.class, hollow(s).bounds(), m -> m.shape() == VoidMark.Shape.CIRCLE).getFirst().position());
		server.runOnServer(s -> {
			Vec3 way = mark.subtract(player(s).position());
			check(way.horizontalDistance() > 1.5 && way.normalize().dot(Vec3.directionFromRotation(0.0f, player(s).getYRot())) < -0.5, "light behind their back: " + way);
			player(s).lookAt(EntityAnchorArgument.Anchor.EYES, mark.add(0.0, 1.0, 0.0));
		});
		picture(context, 3, "8_behind_20");
		waitUntil(context, server, 20, "he comes out", s -> lord(s).isDoing(Action.BACKSTAB));
		picture(context, 4, "8_backstab_4");
		picture(context, 5, "8_backstab_9");
		context.waitTicks(4);
		check(lost(server, "stabbed from behind") > 8.0f, "whoever stays is hit");
		begins(context, server, "BACKSTAB", Action.VANISH, 0.0, -12.0);
		context.waitTicks(15);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(24);
		context.getInput().releaseKey(options -> options.keyUp);
		check(lost(server, "running on") == 0.0f, "whoever runs on is not hit");

		split(context, server, false);
		split(context, server, true);
		// the third time nobody hits any of them
		begins(context, server, "SPLIT", Action.SPLIT, 0.0, 0.0);
		done(context, server, "split");
		check(lost(server, "all their dashes") > 5.0f, "they hit too");

		begins(context, server, "COUNTER", Action.COUNTER, 0.0, -6.0);
		picture(context, 12, "10_counter_12");
		float had = server.computeOnServer(s -> {
			float health = lord(s).getHealth();
			check(lord(s).isGuarding(), "he waits for it");
			look(s);
			player(s).attack(lord(s));
			check(lord(s).getHealth() == health, "nothing gets through");
			return health;
		});
		picture(context, 3, "10_counter_hit");
		context.waitTicks(4);
		check(lost(server, "hitting him while he waits for it") > 9.0f, "whoever hits him is hit: " + had);
		begins(context, server, "COUNTER", Action.COUNTER, 0.0, -6.0);
		waitUntil(context, server, 60, "he loses his balance", s -> lord(s).isDoing(Action.TIRED));
		picture(context, 8, "10_fooled");
		check(lost(server, "leaving him alone") == 0.0f, "whoever waits is not hit");
		server.runOnServer(s -> {
			float health = lord(s).getHealth();
			player(s).attack(lord(s));
			check(lord(s).getHealth() < health, "now he can be hit");
		});
		// if he is beaten without a pause he does not stay there
		done(context, server, "counter");
		waitUntil(context, server, 100, "enough of that", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			lord(s).invulnerableTime = 0;
			lord(s).hurtServer(player(s).level(), player(s).damageSources().playerAttack(player(s)), 2.0f);
			return lord(s).isDoing(Action.VANISH);
		});
	}

	static void look(MinecraftServer s) {
		player(s).lookAt(EntityAnchorArgument.Anchor.EYES, lord(s).position().add(0.0, 1.6, 0.0));
	}

	private static void split(ClientGameTestContext context, TestServerContext server, boolean finds) {
		begins(context, server, "SPLIT", Action.SPLIT, 0.0, 0.0);
		if (!finds) {
			picture(context, 10, "9_split_10");
			picture(context, 8, "9_split_18");
		}
		waitUntil(context, server, 80, "they go around", s -> lord(s).isHiding() && !lord(s).busy());
		context.waitTicks(8);
		server.runOnServer(s -> {
			check(lord(s).shapes().size() == 2, "two shapes: " + lord(s).shapes().size());
			player(s).lookAt(EntityAnchorArgument.Anchor.EYES, lord(s).position());
		});
		picture(context, 2, finds ? "9_he_among_them" : "9_among_them");
		server.runOnServer(s -> {
			VoidShade shape = lord(s).shapes().getFirst();
			player(s).lookAt(EntityAnchorArgument.Anchor.EYES, shape.position());
		});
		picture(context, 2, finds ? "9_a_shape_2" : "9_a_shape");
		if (!finds) {
			server.runOnServer(s -> {
				VoidShade shape = lord(s).shapes().getFirst();
				player(s).attack(shape);
				check(shape.isRemoved() && lord(s).shapes().size() <= 2 && lord(s).isHiding(), "a shape is gone with one blow, the others are not");
			});
			done(context, server, "split");
			return;
		}
		server.runOnServer(s -> {
			player(s).attack(lord(s));
			check(lord(s).isDoing(Action.TIRED) && lord(s).shapes().isEmpty(), "whoever finds him brings him to his knees");
		});
		picture(context, 10, "9_found");
		done(context, server, "found");
	}

	/** By itself, as soon as he has lost half of what he had. */
	private static void storm(ClientGameTestContext context, TestServerContext server) {
		view(server, 0.0, 0.0, -10.0, 0.0f, 0.0f);
		server.runOnServer(s -> {
			lord(s).rather("SLASH");
			lord(s).setHealth(lord(s).getMaxHealth() * 0.7f);
		});
		waitUntil(context, server, 300, "nothing to do", s -> lord(s).isDone());
		server.runOnServer(s -> lord(s).setHealth(lord(s).getMaxHealth() * 0.49f));
		waitUntil(context, server, 300, "he rises because he is angry", s -> {
			player(s).setHealth(player(s).getMaxHealth());
			return lord(s).isDoing(Action.STORM_RISE);
		});
		server.runOnServer(s -> check(of(s, lord(s).position()).horizontalDistance() < 0.1, "in the middle: " + of(s, lord(s).position())));
		look(server);
		picture(context, 8, "11_rise_8");
		picture(context, 20, "11_rise_28");
		waitUntil(context, server, 40, "the storm", s -> lord(s).isDoing(Action.STORM_IDLE));
		// in the gap between two beams, going around with them
		boolean stood = false;
		for (int t = 0; t < 400 && server.computeOnServer(s -> lord(s).isDoing(Action.STORM_IDLE)); t++) {
			int ticks = server.computeOnServer(s -> lord(s).actionTicks());
			if (ticks < 166) {
				server.runOnServer(s -> {
					double angle = Math.toRadians(lord(s).spin(0.0f) + 180.0 / Math.max(1, lord(s).beams()));
					Vec3 at = lord(s).position().add(new Vec3(Math.sin(angle), 0.0, -Math.cos(angle)).scale(6.5));
					player(s).teleportTo(at.x, at.y, at.z);
					look(s);
				});
				if (ticks == 16 || ticks == 50 || ticks == 98 || ticks == 140) {
					context.takeScreenshot("lord_12_beams_" + ticks);
				}
				if (ticks >= 164 && !stood) {
					stood = true;
					check(lost(server, "between the beams") == 0.0f, "between them one is safe");
				}
			} else {
				boolean near = server.computeOnServer(s -> player(s).level().getEntitiesOfClass(VoidMark.class, hollow(s).bounds(), m -> m.shape() == VoidMark.Shape.WAVE).stream().anyMatch(m -> {
					double left = player(s).position().subtract(m.position()).horizontalDistance() - m.a() - (m.b() - m.a()) * m.ripe(0.0f);
					return left > 1.0 && left < 3.6;
				}));
				if (near) {
					context.getInput().holdKey(options -> options.keyJump);
				} else {
					context.getInput().releaseKey(options -> options.keyJump);
				}
				if (ticks == 190 || ticks == 206) {
					context.takeScreenshot("lord_13_rings_" + ticks);
				}
			}
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyJump);
		check(lost(server, "jumping over the rings") == 0.0f, "over the rings");
		waitUntil(context, server, 20, "he gathers it", s -> lord(s).isDoing(Action.STORM_BURST));
		context.waitTicks(8);
		server.runOnServer(s -> {
			Vec3 to = lord(s).safePlaces().getFirst();
			System.out.println("[lord] a safe place " + to.distanceTo(player(s).position()) + " blocks away, at " + of(s, to));
			check(to.distanceTo(player(s).position()) < 11.0 && of(s, to).horizontalDistance() < Hollow.NARROW - 1.0, "one gets there");
			player(s).lookAt(EntityAnchorArgument.Anchor.EYES, to);
		});
		picture(context, 4, "14_safe_12");
		view(server, 0.0, 0.0, -16.0, 0.0f, 10.0f);
		picture(context, 12, "14_safe_24");
		server.runOnServer(s -> {
			Vec3 to = lord(s).safePlaces().getFirst();
			player(s).teleportTo(to.x, to.y, to.z);
			look(s);
		});
		picture(context, 16, "14_safe_40");
		picture(context, 6, "14_burst");
		check(lost(server, "in the circle") == 0.0f, "in the circle one is safe");
		waitUntil(context, server, 100, "he is tired", s -> lord(s).isDoing(Action.TIRED));
		picture(context, 10, "15_tired");
		// once more, standing still
		begins(context, server, "STORM", Action.STORM_IDLE, 0.0, -12.0);
		context.waitTicks(22);
		server.runOnServer(s -> { // where one of them is about to burn: some places are never crossed
			double angle = Math.toRadians(lord(s).spin(0.0f));
			Vec3 at = lord(s).position().add(new Vec3(Math.sin(angle), 0.0, -Math.cos(angle)).scale(12.0));
			player(s).teleportTo(at.x, at.y, at.z);
		});
		context.waitTicks(143);
		check(lost(server, "standing still in the beams") > 10.0f, "they hit");
		view(server, 0.0, 0.0, -12.0, 0.0f, 0.0f);
		waitUntil(context, server, 200, "once more", s -> lord(s).isDoing(Action.STORM_BURST));
		server.runOnServer(s -> {
			check(player(s).getHealth() < player(s).getMaxHealth(), "the rings hit too");
			player(s).setHealth(player(s).getMaxHealth());
		});
		waitUntil(context, server, 100, "over", s -> lord(s).isDoing(Action.STORM_END));
		lost(server, "wherever they were when it burst");
	}

	private static void ends(ClientGameTestContext context, TestServerContext server) {
		waitUntil(context, server, 100, "tired again", s -> lord(s).isDoing(Action.TIRED));
		begins(context, server, "DASH", Action.DASH, 0.0, -5.0); // he falls with those of him around that only stand there
		waitUntil(context, server, 40, "what a dash leaves behind", s -> {
			if (shades(s).stream().noneMatch(VoidShade::isStill)) {
				return false;
			}
			lord(s).setHealth(0.05f);
			lord(s).invulnerableTime = 0;
			player(s).attack(lord(s));
			check(!lord(s).isAlive(), "he falls");
			return true;
		});
		context.waitTicks(2);
		server.runOnServer(s -> check(shades(s).isEmpty(), "and they go with him"));
		view(server, 0.0, 0.0, -5.0, 0.0f, 5.0f);
		int last = 0;
		for (int t : new int[] {20, 60, 88, 96, 112}) {
			picture(context, t - last, "16_death_" + t);
			last = t;
		}
		waitUntil(context, server, 200, "the way home", s -> player(s).level().getBlockState(hollow(s).at(0, 1, -Hollow.RADIUS + 8)).is(ModBlocks.DUNGEON_GATE)
				|| player(s).level().getBlockState(hollow(s).at(1, 1, -Hollow.RADIUS + 8)).is(ModBlocks.DUNGEON_GATE));
		server.runOnServer(s -> {
			check(player(s).level().getBlockState(hollow(s).at(21, 2, 0)).isAir(), "the dark is gone");
			check(lord(s) == null && shades(s).isEmpty(), "nothing is left of him");
			check(player(s).level().getEntitiesOfClass(VoidMark.class, hollow(s).bounds()).isEmpty(), "no light either");
		});
	}
}
