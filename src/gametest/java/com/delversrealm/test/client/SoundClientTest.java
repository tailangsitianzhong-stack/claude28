package com.delversrealm.test.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.AbyssKing;
import com.delversrealm.enemy.AbyssKnight;
import com.delversrealm.enemy.AbyssPriest;
import com.delversrealm.enemy.AntlerKeeper;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.BellWarden;
import com.delversrealm.enemy.BloodSeraph;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.Bulwark;
import com.delversrealm.enemy.ClockworkRegent;
import com.delversrealm.enemy.CogMoth;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.Executioner;
import com.delversrealm.enemy.Leaper;
import com.delversrealm.enemy.MistDancer;
import com.delversrealm.enemy.MistSovereign;
import com.delversrealm.enemy.ResinWeaver;
import com.delversrealm.enemy.RoyalGuard;
import com.delversrealm.enemy.RuinColossus;
import com.delversrealm.enemy.Seraph;
import com.delversrealm.enemy.SiegeBeast;
import com.delversrealm.enemy.Strayfire;
import com.delversrealm.enemy.TombScarab;
import com.delversrealm.enemy.TrialPharaoh;
import com.delversrealm.enemy.WardedBoss;
import com.delversrealm.enemy.WitheredWalker;
import com.delversrealm.enemy.WrapPriest;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.ThunderStorm;
import com.delversrealm.sound.ModSounds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Does with weapons and monsters what makes the mod's own sounds and writes down which of them the client played, and when.
 * With DR_SOUND_FRAMES=1 there is a picture of every tick as well: tools/sound_film.py makes a film with sound out of it.
 * There has to be a sound device, if only one that nobody hears:
 *
 *   ALSOFT_DRIVERS=null DR_CLIENT_TEST=sounds_regent xvfb-run -a ./gradlew runClientGameTest
 */
public class SoundClientTest implements FabricClientGameTest {
	private static final int SECOND = GLFW.GLFW_KEY_Z;
	private static final int THIRD = GLFW.GLFW_KEY_B;
	private static final boolean FRAMES = System.getenv("DR_SOUND_FRAMES") != null;

	/** What was heard since the last scene began. */
	private static final List<String> HEARD = new ArrayList<>();
	private static final Set<String> NAMES = new TreeSet<>();
	private static final Set<String> EVER = new TreeSet<>();
	private static final List<String> SILENT = new ArrayList<>();

	private static final class Ear implements SoundEventListener {
		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			String name = sound.getIdentifier().toString();
			HEARD.add(String.format(Locale.ROOT, "%d\t%s\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f", now(), name, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ()));
			if (name.startsWith("delversrealm:")) {
				NAMES.add(name.substring(13));
				EVER.add(name.substring(13));
				if (events.getSubtitle() == null || sound.getSound().getLocation().getPath().contains("empty")) {
					SILENT.add(name);
				}
			}
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		scene(context, "sounds_regent", SoundClientTest::regent, "monster.clockwork_regent.", "monster.gear_disc.", "monster.warded.", "monster.boss.", "monster.sunlit.");
		scene(context, "sounds_bosses_a", (c, server) -> bosses(c, server, "ruin_knight_lord", "mausoleum_crystal_golem", "ember_forge_master"), "monster.ruin_knight_lord.", "monster.mausoleum_crystal_golem.", "monster.ember_forge_master.");
		scene(context, "sounds_bosses_b", (c, server) -> bosses(c, server, "ocean_leviathan", "storm_swordmaster", "blood_reaper"), "monster.ocean_leviathan.", "monster.storm_swordmaster.", "monster.blood_reaper.");
		scene(context, "sounds_bosses_c", (c, server) -> bosses(c, server, "abyss_king", "trial_pharaoh", "mist_sovereign"), "monster.abyss_king.", "monster.trial_pharaoh.", "monster.mist_sovereign.", "monster.lamp_orb.", "monster.soul_fire.");
		scene(context, "sounds_stone", SoundClientTest::stone, "monster.stone", "monster.bow.", "monster.moss_arbalist.", "monster.ruin_colossus.");
		scene(context, "sounds_monsters_a", (c, server) -> mobs(c, server, mobsA()), "monster.crystal", "monster.flame", "monster.water", "monster.acolyte.", "monster.seraph.slash", "monster.seraph.judgment.tell", "monster.seraph.judgment.blow", "monster.crystal_big.judgment.", "monster.ember_siege_beast.", "monster.ocean_seraph.", "monster.ocean_archer.", "monster.ember_archer.");
		scene(context, "sounds_monsters_b", (c, server) -> mobs(c, server, mobsB()), "monster.storm.", "monster.storm_big.", "monster.storm_soldier.", "monster.storm_golem.", "monster.storm_archer.", "monster.seraph.thrust.", "monster.blood.", "monster.blood_big.", "monster.blood_soldier.", "monster.blood_golem.", "monster.blood_seraph.", "monster.blood_archer.", "monster.machine", "monster.winding_mender.", "monster.cog_moth.", "monster.bell_warden.", "monster.clock_gunner.shoot.", "monster.piston_brute.");
		scene(context, "sounds_monsters_c", (c, server) -> mobs(c, server, mobsC()), "monster.sand", "monster.mist.", "monster.mist_dancer.", "monster.mist_stalker.", "monster.mist_caller.shoot.", "monster.lamp_archer.", "monster.plant", "monster.insect", "monster.mire_crawler.", "monster.armour", "monster.abyss.", "monster.abyss_knight.", "monster.abyss_priest.", "monster.abyss_royal_guard.", "monster.antler_keeper.", "monster.resin_weaver.", "monster.withered_walker.", "monster.wrap_priest.", "monster.tomb_", "monster.strayfire.", "monster.jackal_executioner.", "monster.spear_warden.", "monster.coffin_guard.", "monster.resin_hulk.", "monster.soulfire_archer.");
		scene(context, "sounds_thunder", SoundClientTest::thunder, "weapon.thunder_sword.");
		scene(context, "sounds_skills_a", SoundClientTest::skillsA, "weapon.sun_greatsword.", "weapon.umbral_scythe.", "weapon.poseidon_trident.");
		scene(context, "sounds_skills_b", SoundClientTest::skillsB, "weapon.verdant_whip.", "weapon.prism_hammer.", "weapon.sand_king_twinblades.");
		scene(context, "sounds_skills_c", SoundClientTest::skillsC, "weapon.mist_longbow.", "weapon.withered_king_axe.", "weapon.soulfire_staff.");
		scene(context, "sounds_weight", SoundClientTest::weight, OTHERS.stream().map(name -> "weapon." + name + ".").toArray(String[]::new));
	}

	/** Everything whose name begins like that has to be heard in it. */
	private static void scene(ClientGameTestContext context, String suite, BiConsumer<ClientGameTestContext, TestServerContext> does, String... names) {
		if (!CavernsClientTest.enabled(suite)) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getClientLevel().waitForChunksRender();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "time set noon", "gamerule advance_time false", "weather clear", "gamerule advance_weather false", "gamerule mob_drops false",
					"gamemode spectator @p", "difficulty normal", "kill @e[type=!player]", "fill -14 -61 -8 14 -61 22 minecraft:deepslate_tiles"}) {
				server.runCommand(cmd);
			}
			Ear ear = new Ear();
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.fov().set(60);
				client.getSoundManager().addListener(ear);
			});
			does.accept(context, server);
			context.runOnClient(client -> {
				client.getSoundManager().removeListener(ear);
				client.options.hideGui = false;
			});
			check(SILENT.isEmpty(), "sounds without a file or a subtitle: " + SILENT);
			Set<String> never = ModSounds.all().keySet().stream().filter(name -> !EVER.contains(name) && Stream.of(names).anyMatch(name::startsWith)).collect(Collectors.toCollection(TreeSet::new));
			// only when the way to the middle of the room is blocked for him
			never.remove("monster.warded.ward.vanish");
			if (suite.startsWith("sounds_skills")) {
				never.removeIf(name -> name.matches(".*\\.(swing|hit|tip|smash)")); // the weight scenes have those
			} else if (suite.equals("sounds_weight")) {
				never.removeIf(name -> !name.matches(".*\\.(swing|hit|tip|smash)")); // and the skill scenes the rest
			}
			check(never.isEmpty(), "never heard: " + never);
		}
	}

	// ------------------------------------------------------------------ the scenes

	private static void regent(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("fill -14 -60 -9 14 -58 -9 minecraft:deepslate_tiles"); // for the wheels to break on
		server.runCommand("tp @p -3.4 -57.0 -1.0 -16 6");
		context.waitTicks(40);
		begin();
		ClockworkRegent[] boss = new ClockworkRegent[1];
		server.runOnServer(s -> {
			boss[0] = summon(s, "clockwork_regent", 0.0, 9.0);
			boss[0].finalizeSpawn(s.overworld(), s.overworld().getCurrentDifficultyAt(boss[0].blockPosition()), EntitySpawnReason.COMMAND, null);
		});
		pass(context, 118);
		end("regent_appears", "descend", "land", "unfold", "toll", "roar", "tick");
		for (Object[] move : new Object[][] {{"regent_slash", 50, (Consumer<ClockworkRegent>) ClockworkRegent::sweep, "slash.tell", "slash.blow"},
				{"regent_thrust", 50, (Consumer<ClockworkRegent>) ClockworkRegent::thrust, "thrust.tell", "thrust.blow"},
				{"regent_gears", 70, (Consumer<ClockworkRegent>) ClockworkRegent::gears, "gears.tell", "gears.blow"},
				{"regent_dial", 100, (Consumer<ClockworkRegent>) ClockworkRegent::infusedAttack, "dial.tell", "dial.blow", "dial.turn"},
				{"regent_hurt", 40, (Consumer<ClockworkRegent>) b -> b.hurtServer((net.minecraft.server.level.ServerLevel) b.level(), b.damageSources().magic(), 5.0f), "hurt"}}) {
			begin();
			@SuppressWarnings("unchecked") Consumer<ClockworkRegent> does = (Consumer<ClockworkRegent>) move[2];
			server.runOnServer(s -> does.accept(boss[0]));
			pass(context, (int) move[1]);
			String[] expected = new String[move.length - 3];
			for (int i = 0; i < expected.length; i++) {
				expected[i] = (String) move[i + 3];
			}
			end((String) move[0], expected);
		}
		check(EVER.containsAll(Set.of("monster.gear_disc.land", "monster.gear_disc.roll", "monster.gear_disc.break")), "the wheels: " + EVER);

		// the barrier: struck, broken; and once more, until he lets it all out
		begin();
		server.runOnServer(s -> boss[0].withdraw(new Vec3(0.0, -60.0, 9.0), new AABB(-10, -61, -1, 10, -50, 19)));
		pass(context, 70);
		server.runOnServer(s -> {
			boss[0].tickCount = 4 * (boss[0].tickCount / 4);
			boss[0].hurtServer(s.overworld(), s.overworld().damageSources().explosion(boss[0], boss[0]), 5.0f);
		});
		pass(context, 20);
		server.runOnServer(s -> boss[0].shatter());
		pass(context, 90);
		end("regent_barrier", "pose.tell", "stagger.tell");
		check(EVER.containsAll(Set.of("monster.warded.ward.raise", "monster.warded.ward.hum", "monster.warded.ward.struck", "monster.warded.ward.break")), "the barrier: " + EVER);
		begin();
		server.runOnServer(s -> boss[0].withdraw(new Vec3(0.0, -60.0, 9.0), new AABB(-10, -61, -1, 10, -50, 19)));
		pass(context, 40);
		server.runOnServer(s -> boss[0].unleash());
		pass(context, 80);
		end("regent_unleash");
		check(EVER.containsAll(Set.of("monster.warded.unleash.tell", "monster.warded.unleash.blow")), "and it breaks out: " + EVER);

		// the same blow in the light of the sun
		server.runOnServer(s -> {
			boss[0].shatter();
			boss[0].infuse(Infusion.SUN);
		});
		context.waitTicks(90);
		begin();
		server.runOnServer(s -> boss[0].sweep());
		pass(context, 45);
		end("regent_sunlit_slash", "slash.tell");
		check(EVER.containsAll(Set.of("monster.sunlit.tell", "monster.sunlit.blow")), "the light: " + EVER);

		// he walks, and he is heard while he waits
		begin();
		server.runOnServer(s -> {
			boss[0].setNoAi(false);
		});
		pass(context, 5); // he finds the ground first
		server.runOnServer(s -> boss[0].getNavigation().moveTo(6.0, -60.0, 14.0, 1.0));
		pass(context, 80);
		server.runOnServer(s -> boss[0].playAmbientSound());
		pass(context, 30);
		end("regent_walks", "step", "idle");
		server.runOnServer(s -> {
			boss[0].setNoAi(true);
			boss[0].snapTo(0.0, -60.0, 9.0, 170.0f, 0.0f);
		});
		context.waitTicks(20);
		begin();
		server.runOnServer(s -> boss[0].kill(s.overworld()));
		pass(context, 130);
		end("regent_dies", "death", "part", "snap", "halt", "collapse", "tick");
		check(EVER.contains("monster.boss.passing"), "his soul: " + EVER);
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(20);
	}

	/** One thing a boss does, how long that takes, and what has to be heard of its own in that time. */
	private record Move(String name, int ticks, Consumer<Boss> does, String... heard) {}

	/** What each of them does; all of them sweep. */
	private static List<Move> moves(String name) {
		List<Move> moves = new ArrayList<>();
		moves.add(new Move("slash", 60, Boss::sweep, "slash.tell", "slash.blow"));
		if (!name.equals("mist_sovereign")) {
			moves.add(new Move("slam", 75, Boss::slam, "slam.tell", "slam.blow"));
			moves.add(new Move("summon", 75, Boss::call, "summon.tell", "summon.blow"));
		}
		switch (name) {
			case "ocean_leviathan" -> moves.add(new Move("breath", 65, Boss::breathe, "breath.tell", "breath.blow"));
			case "storm_swordmaster" -> {
				moves.add(new Move("flurry", 60, Boss::flurry, "flurry.tell", "flurry.blow", "flurry.last"));
				moves.add(new Move("dash", 75, b -> {
					b.onDungeonPhase(2);
					b.flash();
				}, "dash.tell", "dash.blow", "dash.follow"));
			}
			case "blood_reaper" -> moves.add(new Move("rows", 60, b -> {
				b.onDungeonPhase(3);
				b.sweep();
			}, "slash.blow", "spike"));
			case "abyss_king" -> {
				moves.add(new Move("flurry", 70, Boss::flurry, "flurry.tell", "flurry.blow", "flurry.last"));
				moves.add(new Move("cast", 70, b -> ((AbyssKing) b).cast(), "cast.tell", "cast.blow"));
				moves.add(new Move("wave", 100, b -> {
					b.onDungeonPhase(3);
					((AbyssKing) b).wave();
				}, "wave.tell", "wave.blow", "ring"));
				moves.add(new Move("cracks", 70, Boss::slam, "slam.blow", "cracks"));
			}
			case "trial_pharaoh" -> {
				moves.add(new Move("sandstorm", 60, b -> ((TrialPharaoh) b).sandstorm(), "sandstorm.tell", "sandstorm.blow"));
				moves.add(new Move("sunfall", 90, b -> ((TrialPharaoh) b).infusedAttack(), "sunfall.tell", "sunfall.blow"));
			}
			case "mist_sovereign" -> {
				moves.add(new Move("volley", 70, b -> ((MistSovereign) b).volley(), "volley.tell", "volley.blow"));
				moves.add(new Move("blink", 45, b -> ((MistSovereign) b).blink(), "blink.tell", "blink.blow"));
				moves.add(new Move("sunflare", 80, b -> ((MistSovereign) b).infusedAttack(), "sunflare.tell", "sunflare.blow"));
			}
			default -> {}
		}
		if (WARDED.contains(name)) {
			moves.add(new Move("barrier", 70, b -> ((WardedBoss) b).withdraw(new Vec3(0.0, -60.0, 9.0), new AABB(-10, -61, -1, 10, -50, 19)), "pose.tell"));
			moves.add(new Move("stagger", 100, b -> ((WardedBoss) b).shatter(), "stagger.tell"));
		}
		moves.add(new Move("roar", 60, b -> b.onDungeonPhase(3), name.equals("mist_sovereign") ? "toll" : "roar"));
		moves.add(new Move("hurt", 30, b -> b.hurtServer((net.minecraft.server.level.ServerLevel) b.level(), b.damageSources().magic(), 5.0f), "hurt"));
		return moves;
	}

	private static final Set<String> WARDED = Set.of("trial_pharaoh", "mist_sovereign");

	private static void bosses(ClientGameTestContext context, TestServerContext server, String... names) {
		server.runCommand("fill -14 -60 21 14 -55 21 minecraft:deepslate_tiles"); // for the lights to burst on
		server.runCommand("fill -14 -60 -9 14 -58 -9 minecraft:deepslate_tiles");
		for (String name : names) {
			server.runCommand("tp @p -3.4 -57.0 -1.0 -16 6");
			context.waitTicks(30);
			begin();
			Boss[] boss = new Boss[1];
			server.runOnServer(s -> {
				boss[0] = summon(s, name, 0.0, 9.0);
				boss[0].finalizeSpawn(s.overworld(), s.overworld().getCurrentDifficultyAt(boss[0].blockPosition()), EntitySpawnReason.COMMAND, null);
			});
			int[] lasts = {boss[0].style().scene().spawnTicks(), boss[0].style().scene().deathTicks()};
			pass(context, lasts[0] + 20);
			boss(name, "appears");
			for (Move move : moves(name)) {
				server.runOnServer(s -> {
					boss[0].snapTo(0.0, -60.0, 9.0, 170.0f, 0.0f);
					boss[0].setYBodyRot(170.0f);
					boss[0].setYHeadRot(170.0f);
				});
				begin();
				server.runOnServer(s -> {
					if (move.name().equals("blink")) { // it needs somebody to appear behind
						var husk = net.minecraft.world.entity.EntityType.HUSK.create(s.overworld(), EntitySpawnReason.COMMAND);
						husk.snapTo(2.0, -60.0, 5.0);
						husk.setNoAi(true);
						husk.setSilent(true);
						s.overworld().addFreshEntity(husk);
						boss[0].setTarget(husk);
					}
					move.does().accept(boss[0]);
				});
				pass(context, move.ticks());
				boss(name, move.name(), move.heard());
				server.runOnServer(s -> { // whom it called
					boss[0].setTarget(null);
					s.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(-20, -64, -20, 20, -40, 30), e -> e != boss[0]).forEach(net.minecraft.world.entity.Entity::discard);
				});
				context.waitTicks(5);
			}
			begin();
			server.runOnServer(s -> boss[0].setNoAi(false));
			pass(context, 5); // it finds the ground first
			server.runOnServer(s -> boss[0].getNavigation().moveTo(6.0, -60.0, 14.0, 1.0));
			pass(context, 70);
			server.runOnServer(s -> boss[0].playAmbientSound());
			pass(context, 45);
			boss(name, "walks", "step", "idle");
			server.runOnServer(s -> {
				boss[0].setNoAi(true);
				boss[0].snapTo(0.0, -60.0, 9.0, 170.0f, 0.0f);
			});
			context.waitTicks(20);
			begin();
			server.runOnServer(s -> boss[0].kill(s.overworld()));
			pass(context, lasts[1] + 25);
			boss(name, "dies", "death");
			check(NAMES.contains("monster.boss.passing") || !Set.of("ruin_knight_lord", "blood_reaper", "abyss_king", "trial_pharaoh", "mist_sovereign").contains(name), name + "'s soul: " + NAMES);
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(20);
		}
	}

	/** Writes the scene down, and nothing of the game's may be heard of a boss in it. */
	private static void boss(String name, String scene, String... heard) {
		end(name + "_" + scene);
		for (String what : heard) {
			check(NAMES.contains("monster." + name + "." + what), name + " " + scene + " without " + what + ": " + HEARD);
		}
		List<String> old = HEARD.stream().filter(line -> line.contains("\tminecraft:") && !line.contains("minecraft:entity.generic.") && !line.contains("minecraft:music") && !line.contains("minecraft:ambient")).toList();
		if (!old.isEmpty()) {
			DelversRealm.LOGGER.info("[sounds] {} {}: also of the game: {}", name, scene, old);
		}
	}

	/** A monster, what it is made of, what it does (each given so long) and the sounds that have to be heard. */
	private record Mob_(String name, String family, boolean walks, List<Consumer<DungeonMonster>> does, String... heard) {}

	private static Consumer<DungeonMonster> act(DungeonMonster.Action what, int length, int blow) {
		return m -> m.startAction(what, length, blow);
	}

	@SafeVarargs
	private static <T extends DungeonMonster> List<Consumer<DungeonMonster>> does(Consumer<T>... acts) {
		List<Consumer<DungeonMonster>> list = new ArrayList<>();
		for (Consumer<T> a : acts) {
			@SuppressWarnings("unchecked")
			Consumer<DungeonMonster> c = (Consumer<DungeonMonster>) (Consumer<?>) a;
			list.add(c);
		}
		return list;
	}

	private static Mob_ brawler(String name, String family, boolean walks) {
		return new Mob_(name, family, walks, SoundClientTest.<Brawler>does(Brawler::attack), family + ".attack.tell", family + ".attack.blow");
	}

	private static Mob_ archer(String name, String family, String shoot) {
		return new Mob_(name, family, false, SoundClientTest.<Archer>does(Archer::draw), shoot + ".shoot.blow");
	}

	private static Mob_ healer(String name, String family, String heal) {
		return new Mob_(name, family, false, List.of(act(DungeonMonster.Action.HEAL, 30, 14)), heal + ".heal.tell", heal + ".heal.blow");
	}

	private static Mob_ seraph(String name, String family, String... more) {
		return new Mob_(name, family, true, SoundClientTest.<Seraph>does(Seraph::slash, m -> m.judge(new Vec3(1.0, -60.0, 4.0))), more);
	}

	private static List<Mob_> mobsA() {
		return List.of(brawler("crystal_soldier", "crystal", false), brawler("crystal_golem", "crystal_big", true), archer("crystal_archer", "crystal", "bow"),
				healer("crystal_mausoleum_acolyte", "crystal", "acolyte"), healer("ruin_acolyte", "stone", "acolyte"),
				seraph("crystal_mausoleum_seraph", "crystal_big", "seraph.slash.tell", "seraph.slash.blow", "seraph.judgment.tell", "crystal_big.judgment.crash"),
				seraph("ruin_seraph", "stone_big", "seraph.slash.blow", "seraph.judgment.crash"),
				brawler("ember_soldier", "flame", false), brawler("ember_golem", "flame_big", true), archer("ember_archer", "flame", "ember_archer"), healer("ember_acolyte", "flame", "acolyte"),
				new Mob_("ember_siege_beast", "flame_big", true, SoundClientTest.<SiegeBeast>does(SiegeBeast::gore, SiegeBeast::stomp, m -> m.fire(new Vec3(2.0, -60.0, 2.0))),
						"ember_siege_beast.gore.tell", "ember_siege_beast.gore.blow", "ember_siege_beast.stomp.blow", "ember_siege_beast.cannon.blow", "ember_shell.hit"),
				brawler("ocean_soldier", "water", false), brawler("ocean_golem", "water_big", true), archer("ocean_archer", "water", "ocean_archer"), healer("ocean_acolyte", "water", "acolyte"),
				seraph("ocean_seraph", "water_big", "ocean_seraph.thrust.tell", "ocean_seraph.thrust.blow", "ocean_seraph.tide.tell", "ocean_seraph.tide.blow"));
	}

	private static List<Mob_> mobsB() {
		return List.of(new Mob_("storm_soldier", "storm", false, List.of(act(DungeonMonster.Action.ATTACK, 16, 7), act(DungeonMonster.Action.DASH, 22, 10)), "storm.attack.blow", "storm_soldier.dash.tell", "storm_soldier.dash.blow"),
				brawler("storm_golem", "storm_big", true), archer("storm_archer", "storm", "storm_archer"), healer("storm_acolyte", "storm", "acolyte"),
				seraph("storm_seraph", "storm_big", "seraph.thrust.tell", "seraph.thrust.blow", "storm_big.judgment.crash"),
				brawler("blood_soldier", "blood", false), new Mob_("blood_golem", "blood_big", true, SoundClientTest.<Brawler>does(Brawler::attack), "blood_golem.attack.tell", "blood_golem.attack.blow", "blood_golem.attack.grab"), archer("blood_archer", "blood", "blood_archer"), healer("blood_acolyte", "blood", "acolyte"),
				new Mob_("blood_seraph", "blood_big", true, SoundClientTest.<BloodSeraph>does(BloodSeraph::reap, BloodSeraph::bloom), "blood_seraph.reap.tell", "blood_seraph.reap.blow", "blood_seraph.bloom.tell", "blood_seraph.bloom.blow"),
				brawler("gear_footman", "machine", false), archer("clock_gunner", "machine", "clock_gunner"), healer("winding_mender", "machine", "winding_mender"),
				new Mob_("cog_moth", "machine", false, SoundClientTest.<CogMoth>does(CogMoth::dive), "cog_moth.dive.tell", "cog_moth.dive.blow"),
				new Mob_("piston_brute", "machine_big", true, SoundClientTest.<Bulwark>does(Brawler::attack, Bulwark::brace), "machine_big.attack.tell", "machine_big.attack.blow", "piston_brute.ram.tell", "piston_brute.ram.blow"),
				new Mob_("bell_warden", "machine_big", true, SoundClientTest.<BellWarden>does(BellWarden::attack, BellWarden::toll), "bell_warden.swing.tell", "bell_warden.swing.blow", "bell_warden.toll.tell", "bell_warden.toll.blow", "bell_warden.toll.set"));
	}

	private static List<Mob_> mobsC() {
		return List.of(brawler("tomb_warrior", "sand", false), archer("sand_archer", "sand", "bow"), brawler("tomb_blade", "sand", false), archer("spear_warden", "sand", "spear_warden"),
				new Mob_("wrap_priest", "sand", false, SoundClientTest.<WrapPriest>does(WrapPriest::bind), "wrap_priest.bind.tell", "wrap_priest.bind.blow"),
				new Mob_("jackal_executioner", "sand_big", true, SoundClientTest.<Executioner>does(Executioner::chop, Executioner::hurl), "sand_big.attack.blow", "jackal_executioner.shoot.tell", "jackal_executioner.shoot.blow"),
				new Mob_("tomb_scarab", "insect", false, SoundClientTest.<TombScarab>does(TombScarab::bite, TombScarab::swell), "insect.attack.blow", "tomb_scarab.burst.tell", "tomb_scarab.burst.blow"),
				new Mob_("mist_stalker", "mist", false, SoundClientTest.<Leaper>does(Brawler::attack, Leaper::leap), "mist.attack.blow", "mist_stalker.leap.tell", "mist_stalker.leap.go", "mist_stalker.leap.blow"),
				archer("mist_caller", "mist", "mist_caller"), archer("lamp_archer", "mist", "lamp_archer"),
				new Mob_("mist_dancer", "mist", false, SoundClientTest.<MistDancer>does(MistDancer::cut, MistDancer::fade, m -> m.setNoAi(false)), "mist.attack.blow", "mist_dancer.fade.tell", "mist_dancer.fade.blow"),
				new Mob_("resin_weaver", "insect", false, SoundClientTest.<ResinWeaver>does(m -> m.weave(new Vec3(1.0, -60.0, 4.0))), "resin_weaver.weave.tell", "resin_weaver.weave.blow"),
				new Mob_("strayfire", "mist", false, SoundClientTest.<Strayfire>does(Strayfire::dive), "strayfire.burst.tell", "strayfire.burst.blow"),
				new Mob_("mire_crawler", "insect", false, SoundClientTest.<Leaper>does(Brawler::attack, Leaper::leap), "insect.attack.blow", "mire_crawler.leap.tell", "mire_crawler.leap.go", "mire_crawler.leap.blow"),
				new Mob_("withered_walker", "plant_big", true, SoundClientTest.<WitheredWalker>does(Brawler::attack, m -> m.roots(m.getTarget())), "plant_big.attack.blow", "withered_walker.roots.tell", "withered_walker.roots.burst"),
				new Mob_("antler_keeper", "plant_big", true, SoundClientTest.<AntlerKeeper>does(AntlerKeeper::smash, AntlerKeeper::charge), "plant_big.attack.blow", "antler_keeper.charge.tell", "antler_keeper.charge.blow"),
				brawler("abyss_soldier", "armour", false), archer("soulfire_archer", "armour", "soulfire_archer"),
				new Mob_("abyss_knight", "armour_big", true, SoundClientTest.<AbyssKnight>does(Brawler::attack, AbyssKnight::charge), "armour_big.attack.blow", "abyss_knight.charge.tell", "abyss_knight.charge.blow"),
				new Mob_("abyss_royal_guard", "armour_big", true, SoundClientTest.<RoyalGuard>does(RoyalGuard::slash, RoyalGuard::thrust), "abyss_royal_guard.slash.tell", "abyss_royal_guard.slash.blow", "abyss_royal_guard.thrust.tell", "abyss_royal_guard.thrust.blow"),
				new Mob_("abyss_priest", "abyss", false, SoundClientTest.<AbyssPriest>does(m -> m.cast(m.getTarget())), "abyss_priest.cast.tell", "abyss_priest.cast.blow"),
				brawler("ash_revenant", "abyss", false),
				new Mob_("coffin_guard", "sand_big", true, SoundClientTest.<Bulwark>does(Brawler::attack, Bulwark::brace), "sand_big.attack.tell", "sand_big.attack.blow", "coffin_guard.slam.tell", "coffin_guard.slam.blow"),
				new Mob_("resin_hulk", "plant_big", true, SoundClientTest.<Bulwark>does(Brawler::attack, Bulwark::brace), "plant_big.attack.tell", "plant_big.attack.blow", "resin_hulk.splash.tell", "resin_hulk.splash.blow"));
	}

	/** Each is heard idle, at what it does, walking if it is big, wounded and falling. */
	private static void mobs(ClientGameTestContext context, TestServerContext server, List<Mob_> mobs) {
		List<String> missing = new ArrayList<>();
		for (Mob_ kind : mobs) {
			server.runCommand("kill @e[type=!player]");
			server.runCommand("tp @p -1.0 -58.6 3.0 -10 16");
			context.waitTicks(10);
			begin();
			DungeonMonster[] mob = new DungeonMonster[1];
			server.runOnServer(s -> {
				var husk = net.minecraft.world.entity.EntityType.HUSK.create(s.overworld(), EntitySpawnReason.COMMAND);
				husk.snapTo(1.0, -60.0, 4.5);
				husk.setNoAi(true);
				husk.setSilent(true);
				husk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
				husk.setHealth(1000.0f);
				s.overworld().addFreshEntity(husk);
				mob[0] = summon(s, kind.name(), 0.0, 8.0);
				mob[0].setTarget(husk);
				mob[0].playAmbientSound();
			});
			pass(context, 20);
			for (Consumer<DungeonMonster> one : kind.does()) {
				server.runOnServer(s -> one.accept(mob[0]));
				pass(context, 55);
			}
			if (mob[0] instanceof BloodSeraph seraph) { // struck while its wings are closed about it
				server.runOnServer(s -> seraph.bloom());
				pass(context, 16);
				server.runOnServer(s -> seraph.hurtServer(s.overworld(), s.overworld().damageSources().magic(), 1.0f));
				pass(context, 40);
			}
			if (kind.walks()) {
				server.runOnServer(s -> {
					mob[0].setTarget(null);
					mob[0].setNoAi(false);
				});
				pass(context, 5);
				server.runOnServer(s -> mob[0].getNavigation().moveTo(3.0, -60.0, 14.0, 1.0));
				pass(context, 45);
			}
			server.runOnServer(s -> mob[0].hurtServer(s.overworld(), s.overworld().damageSources().magic(), 1.0f));
			pass(context, 20);
			server.runOnServer(s -> mob[0].kill(s.overworld()));
			pass(context, 70);
			end("mob_" + kind.name());
			List<String> wanted = new ArrayList<>(List.of(kind.heard()));
			wanted.add(kind.family() + ".idle");
			if (!kind.name().equals("tomb_scarab") && !kind.name().equals("strayfire")) { // they burst themselves, and are gone
				wanted.add(kind.family() + ".hurt");
				wanted.add(kind.family() + ".death");
			}
			if (kind.walks()) {
				wanted.add(kind.family() + ".step");
			}
			wanted.stream().filter(what -> !NAMES.contains("monster." + what)).forEach(what -> missing.add(kind.name() + ": " + what));
		}
		check(missing.isEmpty(), "not heard: " + missing);
	}

	private static void stone(ClientGameTestContext context, TestServerContext server) {
		for (String name : new String[] {"ruin_soldier", "moss_sentinel", "ruin_archer", "moss_arbalist", "ruin_golem", "ruin_colossus"}) {
			boolean big = name.equals("ruin_golem") || name.equals("ruin_colossus");
			server.runCommand(name.equals("ruin_colossus") ? "tp @p -1.2 -58.4 4.6 -14 14" : big ? "tp @p -1.0 -59.0 6.0 -14 18" : "tp @p -0.8 -59.2 5.2 -14 18");
			context.waitTicks(15);
			begin();
			DungeonMonster[] mob = new DungeonMonster[1];
			boolean shoots = name.equals("ruin_archer") || name.equals("moss_arbalist");
			server.runOnServer(s -> {
				mob[0] = summon(s, name, 0.0, big ? 9.5 : 8.0);
				mob[0].playAmbientSound();
			});
			pass(context, 30);
			if (shoots) {
				server.runOnServer(s -> {
					var husk = net.minecraft.world.entity.EntityType.HUSK.create(s.overworld(), EntitySpawnReason.COMMAND);
					husk.snapTo(-6.0, -60.0, 3.0);
					husk.setNoAi(true);
					husk.setSilent(true);
					s.overworld().addFreshEntity(husk);
					mob[0].setTarget(husk);
					((Archer) mob[0]).draw();
				});
			} else {
				server.runOnServer(s -> ((Brawler) mob[0]).attack());
			}
			pass(context, 50);
			if (mob[0] instanceof RuinColossus colossus) {
				server.runOnServer(s -> colossus.slam());
				pass(context, 60);
			}
			if (big) {
				server.runOnServer(s -> mob[0].setNoAi(false));
				pass(context, 5); // it finds the ground first
				server.runOnServer(s -> mob[0].getNavigation().moveTo(3.0, -60.0, 12.0, 1.0));
				pass(context, 50);
			}
			server.runOnServer(s -> mob[0].hurtServer(s.overworld(), s.overworld().damageSources().magic(), 1.0f));
			pass(context, 25);
			server.runOnServer(s -> mob[0].kill(s.overworld()));
			pass(context, 40);
			end(name);
			String family = "monster.stone" + (big ? "_big" : "") + ".";
			String own = name.equals("moss_arbalist") ? "monster.moss_arbalist." : "monster.bow.";
			for (String what : new String[] {family + "idle", family + "hurt", family + "death", shoots ? own + "shoot.tell" : family + "attack.tell", shoots ? own + "shoot.blow" : family + "attack.blow"}) {
				check(NAMES.contains(what), name + ": " + what + " in " + NAMES);
			}
			check(!big || NAMES.contains(family + "step"), name + " walks: " + NAMES);
			server.runCommand("kill @e[type=!player]");
			context.waitTicks(10);
		}
		check(EVER.containsAll(Set.of("monster.ruin_colossus.slam.tell", "monster.ruin_colossus.slam.blow")), "the slam: " + EVER);
	}

	/** Three who stand there to be struck, and the player with a weapon in front of them, seen from behind. */
	private static void husks(ClientGameTestContext context, TestServerContext server, String weapon) {
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:regeneration infinite 4 true");
		server.runCommand("clear @p");
		context.waitTicks(3);
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
		server.runCommand("tp @p 0.5 -60 -5.5 0 6");
		for (double[] at : new double[][] {{0.5, -2.9}, {2.4, -1.4}, {-1.4, -1.2}}) {
			server.runCommand("summon minecraft:husk " + at[0] + " -60 " + at[1]
					+ " {NoAI:1b,Silent:1b,Rotation:[180f,0f],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
		}
		context.runOnClient(client -> {
			client.player.getInventory().setSelectedSlot(0);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			client.options.fov().set(75);
		});
		context.waitTicks(30);
	}

	/** From the lightest to the heaviest. */
	private static final List<String> OTHERS = List.of("sand_king_twinblades", "mist_longbow", "verdant_whip", "poseidon_trident", "umbral_scythe", "sun_greatsword", "withered_king_axe", "prism_hammer");

	private static void weight(ClientGameTestContext context, TestServerContext server) {
		husks(context, server, "sand_king_twinblades");
		for (String name : OTHERS) {
			server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + name);
			// the whip is hardest at its tip
			server.runCommand("tp @p 0.5 -60 " + (name.equals("verdant_whip") ? -8.3 : -5.5) + " 0 6");
			context.waitTicks(20);
			begin();
			context.getInput().holdKey(options -> options.keyAttack);
			pass(context, 50);
			context.getInput().releaseKey(options -> options.keyAttack);
			pass(context, 25);
			if (name.equals("prism_hammer")) {
				context.getInput().pressKey(SECOND);
				pass(context, 50);
			}
			end("weight_" + name);
			check(NAMES.containsAll(Set.of("weapon." + name + ".swing", "weapon." + name + ".hit")), name + ": " + NAMES);
			check(HEARD.stream().noneMatch(line -> line.contains("player.attack.sweep") || line.contains("player.attack.strong") || line.contains("player.attack.weak")), "and nothing else: " + HEARD);
			// it is loudest when the blow lands: so long before that it has to begin
			int lead = ModSounds.find("weapon." + name + ".swing").ticks();
			int swing = first(name + ".swing"), hit = first(name + ".hit");
			check(Math.abs(hit - swing - lead) <= 1, name + " swings at " + swing + " and strikes at " + hit + ", not after " + lead);
		}
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	// ------------------------------------------------------------------ every technique of the other weapons

	private static void skillsA(ClientGameTestContext context, TestServerContext server) {
		husks(context, server, "sun_greatsword[delversrealm:sun_charge=5]");
		film(context, server, "sun_greatsword", () -> {
			click(context, 40); // fills the gauge
			key(context, GLFW.GLFW_KEY_R, 1, 45); // sets it alight
			use(context, 40, 40);
			key(context, SECOND, 1, 70);
			key(context, THIRD, 45, 55);
		});
		weapon(context, server, "umbral_scythe", -5.5);
		film(context, server, "umbral_scythe", () -> {
			click(context, 25);
			use(context, 1, 35);
			key(context, SECOND, 75, 60);
			key(context, THIRD, 45, 55);
			// a soul is drunk only by who is hurt and kills
			server.runCommand("effect clear @p");
			server.runCommand("damage @p 6");
			server.runCommand("summon minecraft:husk 0.5 -60 -3.6 {NoAI:1b,Silent:1b,Health:1f}");
			context.waitTicks(5);
			click(context, 30);
		});
		weapon(context, server, "poseidon_trident", -5.5);
		film(context, server, "poseidon_trident", () -> {
			use(context, 1, 60);
			key(context, GLFW.GLFW_KEY_R, 1, 45);
		});
	}

	private static void skillsB(ClientGameTestContext context, TestServerContext server) {
		husks(context, server, "verdant_whip");
		film(context, server, "verdant_whip", () -> {
			use(context, 1, 45); // pulls who is aimed at
			server.runCommand("tp @p 0.5 -60 -8.3 0 6");
			context.waitTicks(30);
			click(context, 35);
			key(context, GLFW.GLFW_KEY_R, 1, 60);
		});
		weapon(context, server, "prism_hammer", -5.5);
		film(context, server, "prism_hammer", () -> {
			use(context, 14, 100);
			use(context, 45, 55);
			key(context, GLFW.GLFW_KEY_R, 1, 60);
		});
		weapon(context, server, "sand_king_twinblades", -5.5);
		film(context, server, "sand_king_twinblades", () -> {
			use(context, 1, 45);
			server.runCommand("tp @p 0.5 -60 -5.5 0 6");
			context.waitTicks(20);
			key(context, GLFW.GLFW_KEY_R, 1, 50);
			key(context, SECOND, 1, 60);
			key(context, THIRD, 1, 60);
		});
	}

	private static void skillsC(ClientGameTestContext context, TestServerContext server) {
		husks(context, server, "mist_longbow");
		film(context, server, "mist_longbow", () -> {
			use(context, 30, 30);
			server.runCommand("tp @p 0.5 -60 -5.5 180 30"); // into the floor behind
			context.waitTicks(5);
			use(context, 30, 30);
			server.runCommand("tp @p 0.5 -60 -5.5 0 6");
			context.waitTicks(15);
			key(context, GLFW.GLFW_KEY_R, 1, 70);
			key(context, THIRD, 1, 50);
			key(context, SECOND, 1, 40);
		});
		weapon(context, server, "withered_king_axe", -5.5);
		film(context, server, "withered_king_axe", () -> {
			use(context, 45, 30);
			key(context, GLFW.GLFW_KEY_R, 1, 50);
			key(context, SECOND, 1, 40);
			server.runCommand("tp @p 0.5 -60 -5.5 180 6");
			context.waitTicks(10);
			key(context, SECOND, 1, 40);
			context.waitTicks(130); // the same blow again only after a while
			key(context, SECOND, 1, 40);
			server.runCommand("tp @p 0.5 -60 -5.5 0 6");
			context.waitTicks(10);
			key(context, THIRD, 1, 60);
		});
		weapon(context, server, "soulfire_staff", -6.5);
		film(context, server, "soulfire_staff", () -> {
			click(context, 40);
			use(context, 1, 70);
			key(context, GLFW.GLFW_KEY_R, 1, 45);
			key(context, SECOND, 1, 45);
			key(context, THIRD, 1, 50);
		});
	}

	/** Another weapon in the hand, and back to where one stands for it. */
	private static void weapon(ClientGameTestContext context, TestServerContext server, String weapon, double z) {
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
		server.runCommand("tp @p 0.5 -60 " + z + " 0 6");
		context.waitTicks(30);
	}

	/** What one does with a weapon, as one scene; everything of its own has to be heard in the suite, none of the game's blows. */
	private static void film(ClientGameTestContext context, TestServerContext server, String weapon, Runnable does) {
		begin();
		does.run();
		end("skills_" + weapon);
		check(HEARD.stream().noneMatch(line -> line.contains("player.attack.")), weapon + " and nothing of the game's: " + HEARD);
	}

	private static void click(ClientGameTestContext context, int then) {
		context.getInput().holdKey(options -> options.keyAttack);
		pass(context, 2);
		context.getInput().releaseKey(options -> options.keyAttack);
		pass(context, then);
	}

	private static void use(ClientGameTestContext context, int held, int then) {
		context.getInput().holdKey(options -> options.keyUse);
		pass(context, held);
		context.getInput().releaseKey(options -> options.keyUse);
		pass(context, then);
	}

	private static void key(ClientGameTestContext context, int key, int held, int then) {
		context.getInput().holdKey(key);
		pass(context, held);
		context.getInput().releaseKey(key);
		pass(context, then);
	}

	private static int first(String name) {
		return HEARD.stream().map(line -> line.split("\t")).filter(line -> line[1].endsWith(name)).mapToInt(line -> Integer.parseInt(line[0])).findFirst().orElseThrow();
	}

	private static void thunder(ClientGameTestContext context, TestServerContext server) {
		husks(context, server, "thunder_sword");
		begin();
		context.getInput().holdKey(options -> options.keyAttack);
		pass(context, 58);
		context.getInput().releaseKey(options -> options.keyAttack);
		pass(context, 20);
		end("thunder_swings");
		check(NAMES.containsAll(Set.of("weapon.thunder_sword.swing", "weapon.thunder_sword.hit", "weapon.thunder_sword.chain")), "swings: " + NAMES);
		check(HEARD.stream().noneMatch(line -> line.contains("player.attack.sweep") || line.contains("player.attack.strong") || line.contains("player.attack.weak")), "and nothing else: " + HEARD);

		server.runCommand("tp @p 0.5 -60 -7.8 0 6");
		context.waitTicks(20);
		begin();
		context.getInput().holdKey(options -> options.keyUse);
		pass(context, 2);
		context.getInput().releaseKey(options -> options.keyUse);
		pass(context, 38);
		end("thunder_dash");
		check(NAMES.containsAll(Set.of("weapon.thunder_sword.dash", "weapon.thunder_sword.blink", "weapon.thunder_sword.hit")), "the dash: " + NAMES);

		server.runCommand("tp @p 0.5 -60 -5.5 0 6");
		context.waitTicks(20);
		begin();
		context.getInput().pressKey(SECOND);
		pass(context, 65);
		end("thunder_storm");
		check(NAMES.containsAll(Set.of("weapon.thunder_sword.storm_cut", "weapon.thunder_sword.storm_finish")), "the storm: " + NAMES);

		begin();
		context.getInput().pressKey(THIRD);
		pass(context, ThunderStorm.SURGE_TICKS + 12);
		for (int i = 0; i < 3; i++) {
			context.getInput().pressKey(THIRD);
			pass(context, 9);
		}
		pass(context, 20);
		end("thunder_surge");
		check(NAMES.containsAll(Set.of("weapon.thunder_sword.surge_raise", "weapon.thunder_sword.surge", "weapon.thunder_sword.blink")), "the surge: " + NAMES);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}

	// ------------------------------------------------------------------ how they are recorded

	private static void begin() {
		HEARD.clear();
		NAMES.clear();
		PICTURES.clear();
		started = -1;
	}

	/** The time of the world, as taking a picture takes time as well. */
	private static int now() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return 0;
		}
		if (started < 0) {
			started = client.level.getGameTime();
		}
		return (int) (client.level.getGameTime() - started);
	}

	private static void pass(ClientGameTestContext context, int ticks) {
		int until = context.computeOnClient(client -> now()) + ticks;
		while (context.computeOnClient(client -> now()) < until) {
			if (FRAMES) {
				String name = "film_" + String.format("%05d", taken++);
				PICTURES.add(name + "\t" + context.computeOnClient(client -> now()));
				context.takeScreenshot(name);
			} else {
				context.waitTick();
			}
		}
		context.runOnClient(client -> EAR[0] = client.gameRenderer.getMainCamera().position());
	}

	private static final List<String> PICTURES = new ArrayList<>();
	private static int taken;
	private static long started;
	private static final Vec3[] EAR = {Vec3.ZERO};

	/** Writes the scene down: its first line is its name and where it was heard from, then the pictures and the sounds, each with its tick. */
	private static void end(String scene, String... regent) {
		Path file = Path.of("sounds_" + scene + ".tsv");
		List<String> lines = new ArrayList<>();
		lines.add(String.format(Locale.ROOT, "%s\t%.2f\t%.2f\t%.2f", scene, EAR[0].x, EAR[0].y, EAR[0].z));
		lines.addAll(PICTURES);
		lines.addAll(HEARD);
		try {
			Files.write(file, lines);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		DelversRealm.LOGGER.info("[sounds] {}: {}", scene, NAMES);
		for (String what : regent) {
			check(NAMES.contains("monster.clockwork_regent." + what), scene + " without " + what + ": " + HEARD);
		}
	}

	@SuppressWarnings("unchecked")
	private static <T extends DungeonMonster> T summon(MinecraftServer s, String name, double x, double z) {
		T mob = (T) BuiltInRegistries.ENTITY_TYPE.getValue(DelversRealm.id(name)).create(s.overworld(), EntitySpawnReason.COMMAND);
		mob.snapTo(x, -60.0, z, 170.0f, 0.0f);
		mob.setYBodyRot(170.0f);
		mob.setYHeadRot(170.0f);
		mob.setPersistenceRequired();
		mob.setNoAi(true);
		s.overworld().addFreshEntity(mob);
		return mob;
	}
}
