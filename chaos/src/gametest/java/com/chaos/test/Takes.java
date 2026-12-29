package com.chaos.test;

import com.chaos.client.Arrows;
import com.chaos.client.Bones;
import com.chaos.client.Director;
import com.chaos.client.Domain;
import com.chaos.client.Ender;
import com.chaos.client.Fireball;
import com.chaos.client.Machine;
import com.chaos.client.Shot;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The scenes. CHAOS_FILM=folder [CHAOS_TAKES=village,cave] [CHAOS_WIDE=480] [CHAOS_EVERY=6] */
public class Takes implements FabricClientGameTest {
	private ClientGameTestContext context;
	private TestServerContext server;
	private Path folder;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("CHAOS_FILM") == null || System.getenv("CHAOS_LOOK") != null || System.getenv("CHAOS_TNT") != null) {
			return;
		}
		this.context = context;
		folder = Path.of(System.getenv("CHAOS_FILM"));
		Map<String, Runnable> takes = new LinkedHashMap<>();
		takes.put("village", this::village);
		takes.put("cave", this::cave);
		takes.put("domain", this::domain);
		takes.put("plains", this::plains);
		takes.put("dusk", this::dusk);
		takes.put("mine", this::mine);
		String only = System.getenv("CHAOS_TAKES");
		context.getInput().resizeWindow(Film.WIDTH, Film.HEIGHT);
		try {
			play(only, takes);
		} catch (IllegalStateException e) {
			if (!e.getMessage().startsWith("Exited the world")) { // which is just what the last scene is about
				throw e;
			}
		}
	}

	private void play(String only, Map<String, Runnable> takes) {
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			server = world.getServer();
			run("gamemode survival @p", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule block_drops false", "gamerule send_command_feedback false",
					"gamerule show_advancement_messages false", "time set 3000", "weather clear");
			context.runOnClient(client -> {
				client.options.hideGui = false;
				client.options.renderDistance().set(12);
				client.options.cloudStatus().set(CloudStatus.FANCY);
				client.options.gamma().set(1.0);
				client.options.fov().set(75);
				client.options.guiScale().set(Math.max(1, Film.WIDTH / 480));
				client.options.tutorialStep = TutorialSteps.NONE;
				client.getTutorial().setStep(TutorialSteps.NONE);
				client.options.broadcastOptions();
				client.resizeGui();
				steve(client);
			});
			for (var take : takes.entrySet()) {
				if (only == null || List.of(only.split(",")).contains(take.getKey())) {
					run("clear @p", "kill @e[tag=stage]", "kill @e[type=item]");
					iron(take.getKey().equals("mine") ? "iron_pickaxe" : "iron_sword");
					take.getValue().run();
				}
			}
		}
	}

	private void run(String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	/** All of iron, and what one carries. */
	private void iron(String hand) {
		run("item replace entity @p armor.head with iron_helmet", "item replace entity @p armor.chest with iron_chestplate", "item replace entity @p armor.legs with iron_leggings", "item replace entity @p armor.feet with iron_boots",
				"item replace entity @p hotbar.0 with " + hand, "item replace entity @p hotbar.1 with " + (hand.equals("iron_sword") ? "iron_pickaxe" : "iron_sword"), "item replace entity @p hotbar.2 with iron_axe",
				"item replace entity @p hotbar.3 with torch 23", "item replace entity @p hotbar.4 with bread 7", "item replace entity @p hotbar.5 with cobblestone 41", "item replace entity @p hotbar.6 with raw_iron 11");
	}

	/** Steve, whatever the account has. */
	private static void steve(Minecraft client) {
		try {
			var all = net.minecraft.client.resources.DefaultPlayerSkin.class.getDeclaredField("DEFAULT_SKINS");
			all.setAccessible(true);
			for (var skin : (net.minecraft.world.entity.player.PlayerSkin[]) all.get(null)) {
				if (skin.body().texturePath().getPath().endsWith("wide/steve.png")) {
					var info = client.getConnection().getPlayerInfo(client.player.getUUID());
					var looks = info.getClass().getDeclaredField("skinLookup");
					looks.setAccessible(true);
					looks.set(info, (java.util.function.Supplier<?>) () -> skin);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private Film film(String name, Film.Look look) {
		return new Film(context, folder.resolve(name), look);
	}

	/** There, once the land there really is, on both sides; not before. */
	private void arrive(Place place) {
		int x = Mth.floor(place.x()) >> 4;
		int z = Mth.floor(place.z()) >> 4;
		run("forceload add " + (x - 2) * 16 + " " + (z - 2) * 16 + " " + ((x + 2) * 16 + 15) + " " + ((z + 2) * 16 + 15));
		stand(place, 0, 0);
		boolean there = false;
		for (int i = 0; i < 1200 && !there; i++) {
			context.waitTick();
			there = server.computeOnServer(s -> all(x, z, (a, b) -> s.overworld().getChunkSource().getChunkNow(a, b) != null)) && context.computeOnClient(client -> all(x, z, (a, b) -> client.level.getChunkSource().hasChunk(a, b)));
		}
		if (!there) {
			throw new AssertionError("no land at " + place);
		}
		stand(place, 0, 0);
		run("effect give @p instant_health 1 5");
		context.waitTicks(20);
	}

	private static boolean all(int x, int z, java.util.function.BiPredicate<Integer, Integer> is) {
		for (int a = x - 2; a <= x + 2; a++) {
			for (int b = z - 2; b <= z + 2; b++) {
				if (!is.test(a, b)) {
					return false;
				}
			}
		}
		return true;
	}

	private void stand(Place place, double a, double c) {
		run("tp @p " + place.at(a, 0, c) + " " + place.yaw() + " 0");
	}

	private static Vec3 mix(Vec3 a, Vec3 b, double part) {
		return a.add(b.subtract(a).scale(part));
	}

	// ---------------------------------------------------------------- the village

	/** One of those that come down: a helicopter or a plane, from where to where, and when it hits. */
	private record Falls(boolean plane, Vec3 from, Vec3 to, double hits) {
		private static final double LASTS = 3.5;

		double starts() {
			return hits - LASTS;
		}

		Machine machine(int i) {
			double wild = i * 1.7;
			if (!plane) {
				return new Machine(Machine.helicopter(), t -> {
					double part = Math.clamp((t - starts()) / LASTS, 0, 1);
					double turned = wild + part * part * 11;
					double round = 6 * (1 - part);
					Vec3 middle = mix(from, to, part).add(0, 7 * Math.sin(part * Math.PI) * (1 - part), 0);
					return new Machine.Pose(middle.add(Math.cos(turned) * round, 0, Math.sin(turned) * round), (float) (60 + Math.toDegrees(turned) * 1.5 + part * part * 420), (float) (8 + 26 * part * part), (float) (12 * Math.sin(t * 5 + wild) + 24 * part));
				}, (float) starts(), (float) hits, new Vec3(0, 3.2, -1), 9, i + 9);
			}
			Vec3 along = to.subtract(from);
			double side = i % 2 == 0 ? 1 : -1;
			return new Machine(Machine.plane(), t -> {
				double part = Math.clamp((t - starts()) / LASTS, 0, 1);
				double down = Math.toDegrees(Math.atan2(-along.y - 7 * Math.PI * Math.cos(part * Math.PI), along.horizontalDistance()));
				return new Machine.Pose(mix(from, to, part).add(0, 7 * Math.sin(part * Math.PI), 0), (float) Math.toDegrees(Math.atan2(-along.x, along.z)), (float) down, (float) (side * (14 + 30 * part * Math.sin(part * 4 + wild))));
			}, (float) starts(), (float) hits, new Vec3(side * 4.6, 3, 1), 13, i + 9);
		}
	}

	private void village() {
		Place p = Place.VILLAGE;
		List<Falls> all = List.of(
				new Falls(false, p.point(12, 20, 40), p.point(6, 0.2, 13), 4.55),
				new Falls(true, p.point(34, 46, 104), p.point(3, 0.2, 21), 4.7),
				new Falls(false, p.point(-16, 27, 50), p.point(-9, 0.2, 23), 4.6),
				new Falls(true, p.point(84, 44, 84), p.point(18, 0.2, 31), 4.65),
				new Falls(false, p.point(25, 24, 42), p.point(16, 0.2, 17), 4.8),
				new Falls(true, p.point(-10, 36, -66), p.point(-1, 0.2, 29), 4.85),
				new Falls(false, p.point(36, 30, 62), p.point(26, 0.2, 32), 4.75),
				new Falls(true, p.point(6, 60, 128), p.point(9, 0.2, 42), 4.9),
				new Falls(true, p.point(-52, 50, 116), p.point(-6, 0.2, 37), 4.95),
				new Falls(false, p.point(-6, 29, 34), p.point(-4, 4.5, 6), 5.05));
		double last = 5.05;
		double theyCome = 6.0;
		stand(p, 0, -18.5);
		context.waitTicks(60);
		run("fill 583 65 820 588 69 823 air", "fill 597 65 821 599 70 823 air", "fill 602 65 821 604 70 823 air", "fill 608 65 821 610 70 823 air", "kill @e[type=villager]", "kill @e[type=iron_golem]", "kill @e[type=cat]", "kill @e[type=item]");
		double[][] people = {{-2.4, -8, 1}, {2.6, -5.5, 2}, {-1.8, 1.0, 3}, {1.6, 6, 4}, {-1.0, 12, 5}, {3.4, 0, 1}, {-0.6, 17, 2}, {2.0, 14, 3}};
		String[] works = {"farmer", "librarian", "cleric", "weaponsmith", "butcher"};
		for (double[] one : people) {
			run("summon villager " + p.at(one[0], 0.1, one[1]) + " {Tags:[\"stage\"],PersistenceRequired:1b,VillagerData:{profession:\"minecraft:" + works[(int) one[2] - 1] + "\",level:2,type:\"minecraft:plains\"},Rotation:["
					+ (one[0] < 0 ? 0 : 180) + "f,0f]}");
		}
		List<Machine> machines = new ArrayList<>();
		for (int i = 0; i < all.size(); i++) {
			Falls one = all.get(i);
			machines.add(one.machine(i));
			Director.PROPS.add(new Fireball((float) one.hits, one.to.add(0, 1, 0), one.plane ? 10.5 : 7.5, one.plane ? 480 : 300, one.plane ? 120 : 80, 3.4f + i % 3 * 0.4f, i));
		}
		Director.PROPS.addAll(machines);

		List<Vec3> men = new ArrayList<>();
		// what catches the eye, one after the other
		double[][] looks = {{1.75, 0}, {2.25, 1}, {2.7, 9}, {3.05, 4}, {3.4, 5}, {3.75, 1}, {4.15, 0}};
		Film film = film("village", (t, eye) -> {
			Film.View ahead = new Film.View(p.yaw(), 0);
			if (t < looks[0][0]) {
				return t < 0.95 ? ahead.and(0, 2) : t < 1.4 ? ahead.and(-15, 5) : ahead.and(4, 2);
			}
			if (t < 4.6) {
				int which = 0;
				for (double[] look : looks) {
					which = t >= look[0] ? (int) look[1] : which;
				}
				return Film.View.at(eye, machines.get(which).at((float) t + 0.08f).add(0, 1.5, 0));
			}
			if (t < last) {
				return ahead.and(3, -9);
			}
			if (t < theyCome + 0.55 || men.size() < 5) {
				return t < last + 0.3 ? ahead.and(16, -34) : t < last + 0.7 ? ahead.and(-7, 9) : ahead.and(2, -1);
			}
			int who = t < theyCome + 1.45 ? 0 : t < theyCome + 1.8 ? 1 : t < theyCome + 2.2 ? 2 : 0;
			return Film.View.at(eye, men.get(who).add(0, 1.5, 0));
		});
		film.note = t -> {
			StringBuilder far = new StringBuilder();
			for (int i = 0; i < machines.size(); i++) {
				far.append(String.format(Locale.ROOT, "%s%.2f", i == 0 ? "" : "\t", machines.get(i).flies((float) t) ? machines.get(i).at((float) t).distanceTo(film.eye()) : -1));
			}
			return far.toString();
		};
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT)); // F5: that is who it is
		film.feet.go(true, List.of(p.point(0.1, 0, -14), p.point(0.35, 0, -10), p.point(-0.2, 0, -5.6)));
		film.at(0.75, () -> {
			film.mark("eyes");
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		});
		film.at(1.0, film.feet::jump);
		film.shakes(3.0, 0.35, 5);
		for (int i = 0; i < all.size(); i++) {
			Falls one = all.get(i);
			film.shakes(one.hits, i == all.size() - 1 ? 5 : one.plane ? 2.4 : 1.4, 1.3);
		}
		all.stream().sorted(java.util.Comparator.comparingDouble(Falls::hits)).forEach(one -> film.at(one.hits, () -> {
			film.mark(one.plane ? "plane" : "heli");
			boom(one.to.add(0, one.to.y > 66 ? 0 : 1.5, 0), one.plane ? 6 : 5);
			smoke(one.to, one.plane ? 60 : 30, 4);
			if (one.hits == last) {
				run("damage @p 14 minecraft:explosion", "execute at @p run tp @e[type=villager,distance=..15] 0 -200 0"); // nobody of them is left to stand in the way
				Vec3 back = p.point(0, 0, -1).subtract(p.point(0, 0, 0));
				context.runOnClient(client -> client.player.setDeltaMovement(back.x * 0.75, 0.36, back.z * 0.75));
			}
		}));
		film.at(3.9, () -> film.feet.go(false, List.of(p.point(0.3, 0, -7.0)))); // away from here, but they cannot take their eyes off it
		film.at(4.9, film.feet::stop);
		film.at(theyCome, () -> {
			String[] skins = {"chief", "fighter_1", "fighter_2", "fighter_1", "fighter_2"};
			for (int i = 0; i < skins.length; i++) {
				run("summon mannequin " + p.at(0, 0, 24 + i) + " {Tags:[\"stage\",\"f" + i + "\"],immovable:1b,hide_description:1b,Invulnerable:1b,NoGravity:1b,profile:{texture:\"chaos:entity/" + skins[i] + "\",model:\"wide\"},"
						+ "equipment:{mainhand:{id:\"minecraft:crossbow\",count:1,components:{\"minecraft:item_model\":\"chaos:rifle\",\"minecraft:charged_projectiles\":[{id:\"minecraft:arrow\",count:1}]}}}}");
			}
		});
		Vec3[] me = {null};
		double[] low = new double[5];
		double[][] ends = {{0.1, 2.5}, {-1.75, 2.3}, {1.85, 2.2}, {-1.15, 4.1}, {1.25, 4.0}};
		double[][] starts = {{0.4, 12.5}, {-0.8, 13.6}, {1.8, 13.0}, {-0.3, 15.5}, {1.4, 15.8}};
		double end = 8.7;
		for (int tick = 0; tick < (end - theyCome) * 20 - 1; tick++) {
			double t = theyCome + 0.05 * (tick + 1);
			film.at(t, () -> {
				if (me[0] == null) {
					me[0] = context.computeOnClient(client -> client.player.position());
				}
				Vec3 mine = me[0];
				List<Vec3> now = server.computeOnServer(s -> {
					List<Vec3> places = new ArrayList<>();
					for (int i = 0; i < 5; i++) {
						String tag = "f" + i;
						double part = Math.clamp((t - theyCome - 0.05 - 0.07 * i) / (1.55 + 0.07 * i), 0, 1);
						part = part < 0.8 ? part * 1.1 : 0.88 + 0.12 * Math.sin((part - 0.8) / 0.2 * Math.PI / 2);
						double a = Mth.lerp(Shot.smooth(0.55, 0.95, part), starts[i][0], ends[i][0]);
						double c = Mth.lerp(part, starts[i][1], ends[i][1]);
						Vec3 at = mine.add(p.point(a, 0, c).subtract(p.point(0, 0, 0)));
						double ground = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
						low[i] = low[i] == 0 ? ground : low[i] + Math.clamp(ground - low[i], -0.45, 0.45);
						at = new Vec3(at.x, low[i], at.z);
						places.add(at);
						for (Entity one : s.overworld().getEntitiesOfClass(Mannequin.class, AABB.ofSize(mine, 90, 60, 90), e -> e.entityTags().contains(tag))) {
							Film.View to = Film.View.at(at.add(0, 1.5, 0), mine.add(0, 1.55, 0));
							float down = (float) Mth.lerp(Shot.smooth(0.86, 1, part), 32, to.pitch() - 3);
							one.snapTo(at.x, at.y, at.z, (float) to.yaw(), down);
							one.setYHeadRot((float) to.yaw());
							one.setYBodyRot((float) to.yaw());
						}
					}
					return places;
				});
				men.clear();
				men.addAll(now);
			});
			if (tick == 34) { // hands off, slowly back
				film.at(t, () -> film.feet.go(false, List.of(p.point(0.2, 0, -30))));
			}
			if (tick == 38) {
				film.at(t, film.feet::stop);
			}
		}
		film.roll(end);
		film.end();
		run("tp @e[tag=stage] 0 -200 0");
	}

	private void boom(Vec3 at, float strong) {
		server.runOnServer(s -> s.overworld().explode(null, at.x, at.y, at.z, strong, true, Level.ExplosionInteraction.TNT));
	}

	private void smoke(Vec3 at, int many, double wide) {
		run("particle campfire_signal_smoke " + at.x + " " + (at.y + 2) + " " + at.z + " " + wide + " 1.5 " + wide + " 0.02 " + many + " force", "particle lava " + at.x + " " + (at.y + 1) + " " + at.z + " 2 1 2 1 " + many + " force");
	}

	// ---------------------------------------------------------------- the skeleton

	/** Somebody has been here before: a torch on the wall next to that place, if there is one. */
	private static void torch(ServerLevel level, BlockPos near) {
		for (int far = 0; far < 5; far++) {
			for (Direction side : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
				BlockPos at = near.relative(side, far);
				if (level.getBlockState(at).isAir() && level.getBlockState(at.relative(side)).isFaceSturdy(level, at.relative(side), side.getOpposite())) {
					level.setBlock(at, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, side.getOpposite()), 3);
					return;
				}
			}
		}
	}

	private void cave() {
		Place p = Place.CAVE;
		arrive(p);
		server.runOnServer(s -> {
			torch(s.overworld(), new BlockPos(966, -32, 747));
			torch(s.overworld(), new BlockPos(974, -31, 749));
			int[][] glows = {{969, -30, 744, 10}, {963, -30, 740, 9}, {968, -29, 751, 9}, {979, -31, 747, 11}, {980, -30, 743, 9}};
			for (int[] one : glows) { // no eye would find anything in what a cave really is
				BlockPos at = new BlockPos(one[0], one[1], one[2]);
				if (s.overworld().getBlockState(at).isAir()) {
					s.overworld().setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, one[3]), 3);
				}
			}
		});
		run("fill 976 -33 745 976 -31 747 air", "data merge block 979 -33 745 {Delay:32000s}", "kill @e[type=!player,distance=..60]", "item replace entity @p weapon.offhand with torch 9"); // it works, and would send more of them
		stand(p, 0, 0);
		Vec3 feet = new Vec3(978.2, -33, 743.8);
		context.waitTicks(40);
		double turns = 2.95;
		double hands = 3.4;
		double claps = hands + 0.42;
		double dark = 4.55;
		Vec3 him = feet.add(0, 1.0, 0);
		Vec3 fingers = feet.add(0, 1.3, 0.55);
		Director.PROPS.add(new Bones(feet, 1 / 16.0, LightCoordsUtil.pack(12, 0), t -> Mth.lerp(Shot.smooth(turns + 0.16, turns + 0.5, t), 172, 3), t -> {
			float head = -150 * Shot.smooth(turns, turns + 0.26, t) * (1 - Shot.smooth(turns + 0.16, turns + 0.5, t)); // the head is there first
			Bones.Pose stands = Bones.STANDING.looking(-Math.max(-75, head), 3 * (float) Math.sin(t * 1.3));
			return stands.to(Bones.WINDS_UP, Shot.smooth(hands, hands + 0.3, t)).to(Bones.SIGNS, Shot.smooth(claps - 0.09, claps, t));
		}, (float) hands));
		Vec3 spawner = new Vec3(979.5, -32.5, 745.5);
		Director.PROPS.add(Domain.dark(fingers, (float) dark, 0.5f, 14));
		Film film = film("cave", (t, eye) -> {
			Film.View ahead = new Film.View(p.yaw(), 0);
			if (t < 1.75) {
				return t < 0.4 ? ahead.and(4, 8) : t < 0.8 ? ahead.and(-34, -13) : t < 1.2 ? ahead.and(2, 9) : ahead.and(-3, 3);
			}
			if (t < 2.3) {
				return Film.View.at(eye, new Vec3(978, -31.9, 748.2)); // light behind a broken wall
			}
			return t < 2.6 ? Film.View.at(eye, spawner) : Film.View.at(eye, him.add(0, 0.5, 0));
		});
		film.feet.go(true, List.of(p.point(0.2, 0, 3), p.point(-0.15, 0, 8), p.point(0.1, 0, 11.6), p.point(0.15, 0, 13.3), p.point(-1.1, 0, 13.65), p.point(-2.1, 0, 13.75)));
		film.at(2.75, film.feet::slower);
		film.at(hands + 0.35, film.feet::stop);
		film.after = client -> Director.lens = 1 - 0.5f * Shot.smooth(claps - 0.05, claps + 0.18, film.now());
		film.at(turns, () -> film.mark("turns"));
		film.at(hands, () -> film.mark("hands"));
		film.at(claps, () -> film.mark("claps"));
		film.at(dark, () -> film.mark("dark"));
		film.shakes(claps, 1.3, 0.6).shakes(dark, 1.6, 2);
		film.roll(5.1);
		film.end();
		Director.lens = 1;
		run("item replace entity @p weapon.offhand with air");
	}

	private static String pos(Place p, double a, double b, double c) {
		var at = p.block(a, b, c);
		return at.getX() + " " + at.getY() + " " + at.getZ();
	}

	private void domain() {
		Place p = Place.DOMAIN;
		run("effect give @p slow_falling 30 0 true", "effect give @p resistance infinite 4 true");
		run("setblock " + pos(p, 0, -1, 0) + " blackstone");
		stand(p, 0, 0);
		context.waitTicks(40);
		server.runOnServer(s -> Sets.domain(s.overworld()));
		stand(p, 0, 0);
		run("item replace entity @p weapon.offhand with torch 9");
		context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.OFF));
		context.waitTicks(40);
		float turn = 2.15f;
		float shot = 2.9f;
		Vec3 head = p.point(0, 1.62, 0);
		Vec3 him = p.point(0, 3.75, 9);
		double pixel = 0.17;
		Vec3 seat = p.point(0, 1 + 8 * pixel, 9.4);
		Director.PROPS.add(Bones.throne(seat, pixel, p.yaw() + 180));
		Director.PROPS.add(new Bones(seat, pixel, LightCoordsUtil.pack(14, 14), t -> p.yaw() + 180,
				t -> Bones.SITS.to(Bones.LIFTS, Shot.smooth(1.62, 1.9, t)).to(Bones.POINTS, Shot.smooth(shot - 0.12, shot - 0.02, t)), -1));
		Director.PROPS.add(Domain.sky(p.point(0, 0, 0), 120));
		Director.PROPS.add(new Arrows(head, p.point(0, 0, 1).subtract(p.point(0, 0, 0)), turn, shot));
		Film film = film("domain", (t, eye) -> {
			Film.View to = Film.View.at(eye, him);
			return t < 0.35 ? to : t < 0.75 ? to.and(62, -8) : t < 1.15 ? to.and(150, -20) : t < 1.5 ? to.and(235, -4) : to.and(360, 0);
		});
		film.at(0.45, () -> film.feet.go(false, List.of(p.point(0.3, 0, -0.55)))); // half a step back
		film.at(0.8, film.feet::stop);
		film.at(1.65, () -> film.mark("arm"));
		film.at(turn, () -> film.mark("turned"));
		film.at(shot, () -> film.mark("shot"));
		film.shakes(shot, 1.4, 3);
		film.roll(3.25);
		film.end();
		run("item replace entity @p weapon.offhand with air");
		context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.FANCY));
	}

	// ---------------------------------------------------------------- the plains at night

	private static final int EACH_TICK = 8; // arrows: 160 in a second

	private void plains() {
		Place p = Place.PLAINS;
		run("time set 14400");
		arrive(p);
		run("item replace entity @p weapon.offhand with shield", "effect clear @p");
		for (String tree : new String[] {"#minecraft:leaves", "#minecraft:logs"}) { // none in the way
			run("fill " + pos(p, -9, -2, -6) + " " + pos(p, 9, 14, 40) + " air replace " + tree);
		}
		run("gamerule keep_inventory true", "kill @e[type=item]");
		land(p, 0, 0);
		context.waitTicks(40);
		Track track = Track.of("plains"); // somebody who runs, looks to the side, and then has seen something
		double seen = 1.35;
		double shield = (track.many("keys") - 1) / 20.0;
		double shot = shield + 0.35; // one arrow, as it should be
		double burst = shield + 0.85;
		double breaks = burst + 1.35;
		double dead = breaks + 0.2;
		double end = dead + 1.5;
		Film film = film("plains", (t, eye) -> {
			double[] look = track.at("look", (int) Math.round(t * Film.FPS));
			return new Film.View(p.yaw() + look[0], look[1]);
		});
		film.track = track;
		film.note = t -> {
			Vec3 me = film.eye();
			return String.format(Locale.ROOT, "%.2f\t%.2f\t%.2f", me.x - p.x(), me.y - p.y(), me.z - p.z());
		};
		var input = context.getInput();
		double[] him = {2.75, 30.0}; // five or six steps from where they stop
		film.at(seen, () -> {
			film.mark("rattle");
			double y = server.computeOnServer(s -> high(s.overworld(), p.point(him[0], 0, him[1])));
			run("fill " + pos(p, 0, -3, 27) + " " + pos(p, 5, 6, 33) + " air replace #minecraft:replaceable_by_trees", "setblock " + pos(p, 3, (int) Math.round(y - p.y()) + 3, 28) + " light[level=8]"); // to be seen
			run("summon skeleton " + p.at(him[0], y - p.y(), him[1]) + " {Tags:[\"stage\",\"him\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,equipment:{mainhand:{id:\"bow\"}},Rotation:[" + (p.yaw() + 180) + "f,0f]}");
		});
		film.at(shield - 0.8, () -> server.runOnServer(s -> {
			him(s.overworld()).setAggressive(true);
			him(s.overworld()).startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
		}));
		film.at(shield, () -> {
			film.mark("shield");
			input.holdMouse(1);
		});
		film.at(shot, () -> {
			film.mark("shot");
			server.runOnServer(s -> shoot(s.overworld(), 1, 0.3f, 2, new Random(1)));
		});
		film.shakes(shot + 0.15, 0.7, 0.4);
		film.at(burst, () -> film.mark("burst"));
		Random random = new Random(7);
		for (int i = 0; burst + i * 0.05 < end - 0.3; i++) {
			double now = burst + i * 0.05;
			int tick = i;
			film.at(now, () -> server.runOnServer(s -> {
				shoot(s.overworld(), EACH_TICK, 3.2f, now < breaks + 0.05 ? 1 : now < dead ? 3 : 90, random);
				var shieldNow = s.getPlayerList().getPlayers().getFirst().getOffhandItem();
				if (now < breaks - 0.03) { // as good as new, and then it is not
					shieldNow.setDamageValue((int) (330 * Math.min(1, (now - burst) / (breaks - burst))));
				}
			}));
			if (now < dead) {
				film.shakes(now + 0.12, 0.35 + 0.05 * (tick % 3), 0.35);
			}
			film.at(now + 0.12, () -> {
				if (now < dead) { // it pushes them back
					Vec3 back = p.point(0, 0, -1).subtract(p.point(0, 0, 0));
					context.runOnClient(client -> client.player.setDeltaMovement(client.player.getDeltaMovement().add(back.x * 0.035, 0, back.z * 0.035)));
				}
			});
		}
		film.at(breaks, () -> {
			film.mark("breaks");
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				player.getOffhandItem().hurtAndBreak(9999, player, net.minecraft.world.entity.EquipmentSlot.OFFHAND);
			});
		});
		film.at(dead, () -> film.mark("dead"));
		film.shakes(dead, 4, 1);
		film.at(dead + 0.3, () -> input.releaseMouse(1));
		film.roll(end);
		film.end();
		context.runOnClient(client -> client.player.respawn());
		context.waitTicks(40);
		context.runOnClient(client -> client.setScreen(null));
		run("time set 3000", "kill @e[type=arrow]");
	}

	private static net.minecraft.world.entity.Mob him(ServerLevel level) {
		for (Entity one : level.getAllEntities()) {
			if (one.entityTags().contains("him")) {
				return (net.minecraft.world.entity.Mob) one;
			}
		}
		throw new AssertionError("nobody there");
	}

	/** That many arrows in one twentieth of a second, one behind the other, from his bow at whoever plays. */
	private static void shoot(ServerLevel level, int many, float wide, double hurts, Random random) {
		var him = him(level);
		var player = level.getServer().getPlayerList().getPlayers().getFirst();
		Vec3 bow = him.position().add(0, 1.45, 0);
		Vec3 way = player.position().add(0, 1.35, 0).subtract(bow);
		bow = bow.add(way.normalize().scale(0.7));
		for (int i = 0; i < many; i++) {
			var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(level, him, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), him.getMainHandItem());
			arrow.setPos(bow.add(way.normalize().scale(2.6 * i / many)).add((random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2));
			arrow.shoot(way.x, way.y + way.length() * 0.03, way.z, 2.6f, wide);
			arrow.setBaseDamage(hurts);
			arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
			level.addFreshEntity(arrow);
		}
		him.setYRot(him.getYRot() + (many > 1 ? (random.nextFloat() - 0.5f) * 5 : 0));
	}

	private static double high(ServerLevel level, Vec3 at) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
	}

	/** On the ground there. */
	private void land(Place p, double a, double c) {
		double y = server.computeOnServer(s -> high(s.overworld(), p.point(a, 0, c)));
		run("tp @p " + p.at(a, y - p.y(), c) + " " + p.yaw() + " 0");
	}

	// ---------------------------------------------------------------- the enderman at dusk

	/** Of the places on the way from one to the next, where it is now. */
	private static double[] between(double[][] all, double t) {
		int i = 0;
		while (i < all.length - 2 && t >= all[i + 1][0]) {
			i++;
		}
		double part = Shot.smooth(all[i][0], all[i + 1][0], t);
		double[] now = new double[all[i].length];
		for (int k = 1; k < now.length; k++) {
			now[k] = Mth.lerp(part, all[i][k], all[i + 1][k]);
		}
		return now;
	}

	private void dusk() {
		Place p = Place.DUSK;
		run("time set 12600");
		arrive(p);
		run("effect clear @p", "gamerule keep_inventory true");
		for (String tree : new String[] {"#minecraft:leaves", "#minecraft:logs"}) {
			run("fill " + pos(p, -12, -2, -20) + " " + pos(p, 12, 12, 30) + " air replace " + tree);
		}
		run("kill @e[type=item]");
		land(p, 0, 0);
		context.waitTicks(40);
		Track track = Track.of("dusk"); // somebody who comes running, strikes, and looks where it has gone
		double strike = track.turn(0);
		double cut = strike + 0.5;
		// from here on in seconds since the cut
		double comes = 0.32;
		double seizes = 1.35;
		double lifts = 1.6;
		double screams = 2.6;
		double snaps = 3.65;
		double dead = 3.95;
		double goes = 5.2;
		double end = cut + 5.45;
		float back = p.yaw() + 180;

		double[] at = {14.4, -4.3}; // where it stands first: ahead, and to the right
		double y = server.computeOnServer(s -> high(s.overworld(), p.point(at[1], 0, at[0])));
		Vec3 first = p.point(at[1], y - p.y(), at[0]);
		Vec3[] stands = {p.point(0, 0, 0)}; // where they are when it happens
		Vec3 ahead = p.point(0, 0, 1).subtract(p.point(0, 0, 0));
		Vec3 right = p.point(1, 0, 0).subtract(p.point(0, 0, 0));
		double[] look = {0};
		int light = LightCoordsUtil.pack(0, 13);
		Director.PROPS.add(new Ender(light, t -> {
			double b = t - cut;
			if (b < 0) {
				float turned = Shot.smooth(strike - 1.25, strike - 0.75, t);
				float headTurned = Shot.smooth(strike - 1.6, strike - 1.2, t);
				Ender.Pose pose = Ender.IDLE.to(Ender.WAITS, turned);
				pose = pose.head(65 * headTurned * (1 - turned), pose.nod(), pose.cock());
				float gone = Shot.smooth(strike + 0.05, strike + 0.15, t);
				return new Ender.Now(first, p.yaw() - 70 + (back - p.yaw() + 70) * turned, pose, 1 - gone, 1 + 0.6f * gone);
			}
			Ender.Pose pose = Ender.KNEELS.to(Ender.TOWERS, Shot.smooth(comes + 0.2, 1.15, b)).to(Ender.SEIZES, Shot.smooth(seizes, seizes + 0.11, b)).to(Ender.LIFTS, Shot.smooth(lifts, lifts + 0.4, b))
					.to(Ender.SCREAMS, Shot.smooth(screams, screams + 0.2, b)).to(Ender.SNAPS, Shot.smooth(snaps, snaps + 0.06, b)).to(Ender.STARES, Shot.smooth(dead + 0.05, dead + 0.55, b));
			double shivers = b > seizes && b < snaps ? 0.004 + 0.008 * Shot.smooth(screams, screams + 0.2, b) : 0;
			double behind = Mth.lerp(Shot.smooth(comes + 0.2, 1.15, b), 1.5, 0.46) + 0.25 * Shot.smooth(dead + 0.05, dead + 0.5, b);
			float here = Shot.smooth(comes, comes + 0.08, b) - Shot.smooth(goes, goes + 0.09, b);
			return new Ender.Now(stands[0].add(ahead.scale(-behind)).add(right.scale(shivers * Math.sin(t * 97))).add(0, shivers * Math.sin(t * 71), 0), p.yaw(), pose, here, 2 - here);
		}));
		Director.PROPS.add(Ender.light(first.add(0, 1.4, 0), t -> new float[] {1.3f, 2.4f, t < strike + 0.04 ? 0 : (float) Math.exp(-(t - strike - 0.04) * 9)}));
		Director.PROPS.add((poses, nodes, eye, t) -> {
			float b = (float) (t - cut);
			float strong = b < comes ? 0 : (float) (0.9 * Math.exp(-(b - comes) * 4) + 0.28 * Shot.smooth(comes, 1.2, b) + (b > goes ? Math.exp(-(b - goes) * 8) : 0));
			Ender.light(stands[0].add(ahead.scale(-1.7)).add(0, 1.6, 0), s -> new float[] {2.4f, 3.0f, strong}).submit(poses, nodes, eye, t);
		});

		Film film = film("dusk", (t, eye) -> {
			double[] l = track.at("look", (int) Math.round(t * Film.FPS));
			look[0] = l[0];
			Director.lift = 0.5f * (Shot.smooth(cut + lifts, cut + lifts + 0.4, t) - Shot.smooth(cut + dead, cut + dead + 0.22, t));
			return new Film.View(p.yaw() + l[0], l[1]);
		});
		film.track = track;
		film.note = t -> {
			Vec3 me = film.eye();
			return String.format(Locale.ROOT, "%.2f\t%.2f\t%.2f", me.x - p.x(), me.y - p.y(), me.z - p.z());
		};
		film.at(strike, () -> film.mark("strike"));
		String there = first.x + " " + (first.y + 1.4) + " " + first.z;
		film.at(strike + 0.05, () -> run("particle portal " + there + " 0.2 0.7 0.2 0.4 26 force", "particle reverse_portal " + there + " 0.2 0.7 0.2 0.04 30 force"));
		film.at(cut, () -> {
			film.mark("cut");
			stands[0] = context.computeOnClient(client -> client.player.position());
			Vec3 o = stands[0];
			// ahead of them, to the right, how high, and how high it looks; and how wide
			double[][] ways = {{0, 3.3, -2.1, 0.85, 1.35}, {1.3, 2.9, -1.0, 0.95, 1.75}, {2.5, 2.35, -0.45, 1.45, 2.05}, {snaps, 2.1, -0.1, 1.65, 2.2}, {dead + 0.35, 3.3, 0.6, 0.75, 1.75}, {5.5, 3.0, 0.7, 0.8, 1.85}};
			Director.camera = t -> {
				double[] w = between(ways, t - cut);
				Vec3 from = o.add(ahead.scale(w[1])).add(right.scale(w[2])).add(0, w[3], 0);
				Film.View view = Film.View.at(from, o.add(ahead.scale(-0.2)).add(0, w[4], 0));
				return new Director.Eye(from, (float) view.yaw(), (float) view.pitch());
			};
			Director.lens = 0.85f;
			Director.faces = p.yaw();
			Director.acts = (model, t) -> struggles(model, t - cut, look[0], seizes, lifts, snaps);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			run("summon enderman " + p.at(0, -12, -40) + " {Tags:[\"stage\",\"killer\"],NoAI:1b,Silent:1b,Invulnerable:1b,PersistenceRequired:1b}");
		});
		film.at(cut + comes, () -> {
			film.mark("comes");
			Vec3 o = stands[0].add(ahead.scale(-1.3));
			run("particle reverse_portal " + o.x + " " + (o.y + 0.8) + " " + o.z + " 0.5 0.7 0.5 0.10 80 force", "particle portal " + o.x + " " + (o.y + 1) + " " + o.z + " 0.6 0.9 0.6 0.7 45 force");
		});
		for (double t = 0.6; t < goes; t += 0.2) {
			film.at(cut + t, () -> {
				Vec3 o = stands[0].add(ahead.scale(-0.9));
				run("particle portal " + o.x + " " + (o.y + 1.4) + " " + o.z + " 0.6 1.0 0.6 0.5 8 force");
			});
		}
		film.at(cut + seizes, () -> film.mark("seizes"));
		film.shakes(cut + seizes + 0.08, 2.2, 0.5);
		film.at(cut + seizes + 0.15, () -> {
			Vec3 o = stands[0].add(ahead.scale(0.3)).add(right.scale(0.4));
			run("item replace entity @p weapon.mainhand with air", "summon item " + o.x + " " + (o.y + 1) + " " + o.z + " {Tags:[\"stage\"],Item:{id:\"iron_sword\",count:1},PickupDelay:32767,Motion:[0.09,0.16,0.06]}");
		});
		for (double t : new double[] {1.95, 2.46, 2.97, 3.48}) {
			film.at(cut + t, () -> run("damage @p 5 minecraft:out_of_world"));
			film.shakes(cut + t, 0.6, 0.3);
		}
		film.at(cut + lifts, () -> film.mark("lifts"));
		film.at(cut + screams, () -> film.mark("screams"));
		film.shakes(cut + screams + 0.1, 1.0, 1.4);
		film.at(cut + snaps, () -> film.mark("snaps"));
		film.shakes(cut + snaps + 0.04, 3.5, 0.5);
		film.at(cut + dead, () -> {
			film.mark("dead");
			context.runOnClient(client -> client.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL)); // they do not go up in smoke
			run("damage @p 1000 minecraft:mob_attack by @e[tag=killer,limit=1]");
		});
		film.at(cut + goes, () -> {
			film.mark("goes");
			Vec3 o = stands[0].add(ahead.scale(-0.7));
			run("particle portal " + o.x + " " + (o.y + 1.4) + " " + o.z + " 0.4 0.9 0.4 0.8 120 force");
		});
		film.roll(end);
		film.end();
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.particles().set(net.minecraft.server.level.ParticleStatus.ALL);
			client.player.respawn();
		});
		context.waitTicks(40);
		context.runOnClient(client -> client.setScreen(null));
		run("time set 3000");
	}

	/** Steve: looks about, has an arm round his neck, tears at it and kicks, and then does not any more. */
	private static void struggles(net.minecraft.client.model.HumanoidModel<?> steve, double b, double look, double seizes, double lifts, double snaps) {
		float held = Shot.smooth(seizes + 0.03, seizes + 0.16, b);
		float hangs = Shot.smooth(lifts, lifts + 0.3, b);
		float limp = Shot.smooth(snaps + 0.03, snaps + 0.2, b);
		float fights = held * (1 - limp);
		float t = (float) b;
		steve.head.yRot = Mth.lerp(held, (float) Math.toRadians(Mth.clamp(look, -68, 68)), 0.10f * Mth.sin(t * 13) + 0.9f * Shot.smooth(snaps, snaps + 0.05, b) * (1 - 0.4f * limp));
		steve.head.xRot = held * Mth.lerp(limp, -0.42f + 0.10f * Mth.sin(t * 17), 0.45f);
		steve.head.zRot = 0.55f * Shot.smooth(snaps, snaps + 0.05, b);
		float tears = 0.16f * Mth.sin(t * 23);
		steve.rightArm.xRot = Mth.lerp(fights, steve.rightArm.xRot * (1 - limp), -2.62f + tears);
		steve.rightArm.yRot = Mth.lerp(fights, steve.rightArm.yRot * (1 - limp), -0.16f + 0.10f * Mth.sin(t * 19));
		steve.rightArm.zRot = Mth.lerp(fights, 0.08f, 0);
		steve.leftArm.xRot = Mth.lerp(fights, steve.leftArm.xRot * (1 - limp), -2.55f - tears);
		steve.leftArm.yRot = Mth.lerp(fights, steve.leftArm.yRot * (1 - limp), 0.16f + 0.10f * Mth.sin(t * 21));
		steve.leftArm.zRot = Mth.lerp(fights, -0.08f, 0);
		float kicks = hangs * (1 - limp) * (0.75f - 0.25f * Shot.smooth(lifts + 1, snaps, b));
		steve.rightLeg.xRot = kicks * Mth.sin(t * 15) - 0.15f * hangs * (1 - limp);
		steve.leftLeg.xRot = -kicks * Mth.sin(t * 15 + 0.5f) - 0.15f * hangs * (1 - limp);
	}

	// ---------------------------------------------------------------- the mine

	private void mine() {
		Place p = Place.MINE;
		stand(p, 0, 0.3);
		context.waitTicks(40);
		server.runOnServer(s -> Sets.mine(s.overworld()));
		run("kill @e[type=item]", "effect clear @p");
		stand(p, -0.42, 0.3);
		context.waitTicks(40);
		Track track = Track.of("mine"); // somebody who digs, and looks behind them three times
		double first = track.turn(0);
		double second = track.turn(1);
		double third = track.turn(2);
		double pause = third + 1.75;
		Film film = film("mine", (t, eye) -> {
			double[] look = track.at("look", (int) Math.round(t * Film.FPS));
			return new Film.View(p.yaw() + look[0], look[1]);
		});
		film.track = track;
		var input = context.getInput();
		film.note = t -> {
			Vec3 me = film.eye();
			Vec3 o = p.point(0, 0, 0);
			Vec3 c = p.point(0, 0, 1).subtract(o);
			return String.format(Locale.ROOT, "%.2f\t%.2f", me.subtract(o).dot(c), me.subtract(o).cross(c).y);
		};
		film.at(first, () -> film.mark("first"));
		film.at(first + 0.5, () -> film.mark("nobody"));
		film.at(second, () -> film.mark("second"));
		film.at(second + 0.5, () -> film.mark("nobody"));
		film.at(third - 1.0, () -> {
			monsters(p, 1.5);
			run("setblock " + pos(p, 0, 3, -3) + " light[level=12]", "setblock " + pos(p, 0, 5, -8) + " light[level=13]");
		});
		film.at(third, () -> film.mark("third"));
		film.at(third + 0.35, () -> film.mark("seen"));
		film.at(third + 0.8, () -> film.feet.go(false, List.of(p.point(0, 0, 4)))); // back, as far as the wall lets them
		film.at(third + 0.95, film.feet::stop);
		film.roll(pause);
		film.mark("pause");
		input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		double[] cursor = {Film.WIDTH * 0.5, Film.HEIGHT * 0.5};
		film.note = t -> String.format(Locale.ROOT, "%.1f\t%.1f", cursor[0] / Film.WIDTH, cursor[1] / Film.HEIGHT);
		moves(film, cursor, "menu.returnToMenu", 0.15, track, "click");
		film.mark("click");
		// what the game shows then, but without leaving: the threads of a test wait for one another for ever if the world ends inside it
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.setScreen(new net.minecraft.client.gui.screens.GenericMessageScreen(net.minecraft.network.chat.Component.translatable("menu.savingLevel")));
		});
		film.roll(film.now() + 0.3);
		context.runOnClient(client -> client.setScreen(new TitleScreen(false)));
		context.waitTicks(3);
		film.mark("title");
		moves(film, cursor, "menu.quit", 0.1, track, "quit");
		film.mark("click");
		film.roll(film.now() + 0.2);
		film.end();
		context.runOnClient(client -> client.setScreen(null));
	}

	/** The hand on the mouse: waits a little, then goes to that button, the way somebody once went to one. */
	private void moves(Film film, double[] cursor, String button, double waits, Track track, String way) {
		double from = film.now() + waits;
		double[] start = cursor.clone();
		film.note = t -> {
			double[] part = track.at(way, (int) Math.max(0, Math.round((t - from) * Film.FPS)));
			double[] to = where(button);
			if (to != null) {
				double x = to[0] - start[0];
				double y = to[1] - start[1];
				cursor[0] = start[0] + x * part[0] - y * part[1];
				cursor[1] = start[1] + y * part[0] + x * part[1];
				context.getInput().setCursorPos(cursor[0], cursor[1]);
			}
			return String.format(Locale.ROOT, "%.4f\t%.4f", cursor[0] / Film.WIDTH, cursor[1] / Film.HEIGHT);
		};
		film.roll(from + (track.many(way) - 1) / (double) Film.FPS + 0.05);
	}

	private double[] where(String button) {
		return context.computeOnClient(client -> {
			if (client.screen == null) {
				return null;
			}
			String says = Component.translatable(button).getString();
			for (var child : client.screen.children()) {
				if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(says)) {
					double scale = client.getWindow().getGuiScale();
					return new double[] {(widget.getX() + widget.getWidth() * 0.6) * scale, (widget.getY() + widget.getHeight() * 0.6) * scale};
				}
			}
			return null;
		});
	}

	/** All of them, as close as they will stand, looking at one and the same. */
	private void monsters(Place p, double nearer) {
		Random random = new Random(5);
		String[] small = {"zombie", "creeper", "skeleton", "husk", "witch", "stray", "drowned", "bogged", "pillager", "vindicator", "creeper", "zombie", "piglin_brute"};
		String[] tall = {"enderman", "wither_skeleton", "zombie", "enderman", "ravager", "husk", "wither_skeleton"};
		List<String> all = new ArrayList<>();
		int next = 0;
		for (int row = 0; row < 15; row++) {
			double c = -2.7 + nearer - row * 1.0;
			double wide = Sets.wide((int) Math.ceil(-c)) - 0.1;
			int many = (int) Math.round(wide * 2 / 1.05) + 1;
			for (int i = 0; i < many; i++) {
				double a = -wide + 2 * wide * i / (many - 1.0);
				String kind = row == 0 ? new String[] {"creeper", "zombie", "skeleton", "creeper"}[i % 4] : row == 11 && i == many / 2 ? "warden" : row > 7 && random.nextInt(3) == 0 ? tall[random.nextInt(tall.length)] : small[next++ % small.length];
				if (kind.equals("ravager") && (i == 0 || i == many - 1)) {
					kind = "enderman";
				}
				all.add(summon(p, kind, a + (random.nextDouble() - 0.5) * 0.2, Sets.step((int) Math.ceil(-c - 0.5)), c + (random.nextDouble() - 0.5) * 0.3));
			}
		}
		for (double[] spider : new double[][] {{-2.0, 2.4, -4.5}, {2.1, 2.6, -5.5}, {-3.4, 4.0, -8.6}, {3.4, 4.4, -9}, {-1.9, 5.6, -11}, {1.6, 5.9, -12}}) {
			all.add(summon(p, spider[2] < -8 && spider[0] > 0 ? "cave_spider" : "spider", spider[0], spider[1], spider[2]));
		}
		for (double[] high : new double[][] {{-1.3, 4.9, -9.5}, {1.7, 5.3, -10.5}, {0.2, 4.4, -8.4}}) {
			all.add(summon(p, high[0] == 0.2 ? "phantom" : "blaze", high[0], high[1], high[2]));
		}
		System.out.println("[film] " + all.size() + " monsters");
		run(all.toArray(String[]::new));
	}

	private static String summon(Place p, String kind, double a, double b, double c) {
		Film.View to = Film.View.at(p.point(a, b + 1.5, c), p.point(0, 1.6, 0.3));
		return String.format(Locale.ROOT, "summon %s %s {Tags:[\"stage\"],NoAI:1b,Silent:1b,NoGravity:1b,PersistenceRequired:1b,IsBaby:0b,IsImmuneToZombification:1b,Rotation:[%.1ff,%.1ff]}", kind, p.at(a, b, c), to.yaw(), to.pitch());
	}
}
