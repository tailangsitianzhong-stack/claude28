package com.chaos.test;

import com.chaos.client.Arrows;
import com.chaos.client.Director;
import com.chaos.client.Domain;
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
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.level.Level;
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
		if (System.getenv("CHAOS_FILM") == null) {
			return;
		}
		this.context = context;
		folder = Path.of(System.getenv("CHAOS_FILM"));
		Map<String, Runnable> takes = new LinkedHashMap<>();
		takes.put("village", this::village);
		takes.put("cave", this::cave);
		takes.put("domain", this::domain);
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
				client.options.gamma().set(0.7);
				client.options.fov().set(75);
				client.options.guiScale().set(Math.max(1, Film.WIDTH / 480));
				client.options.tutorialStep = TutorialSteps.NONE;
				client.getTutorial().setStep(TutorialSteps.NONE);
				client.options.broadcastOptions();
				client.resizeGui();
			});
			for (var take : takes.entrySet()) {
				if (only == null || List.of(only.split(",")).contains(take.getKey())) {
					run("clear @p", "kill @e[tag=stage]", "kill @e[type=item]");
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

	private Film film(String name, Film.Look look) {
		return new Film(context, folder.resolve(name), look);
	}

	private void stand(Place place, double a, double c) {
		run("tp @p " + place.at(a, 0, c) + " " + place.yaw() + " 0");
	}

	/** From one value to the next: time, value, time, value. */
	private static double keys(double t, double... all) {
		if (t <= all[0]) {
			return all[1];
		}
		for (int i = 2; i < all.length; i += 2) {
			if (t < all[i]) {
				return Mth.lerp(Shot.smooth(all[i - 2], all[i], t), all[i - 1], all[i + 1]);
			}
		}
		return all[all.length - 1];
	}

	private static Vec3 mix(Vec3 a, Vec3 b, double part) {
		return a.add(b.subtract(a).scale(part));
	}

	// ---------------------------------------------------------------- the village

	private void village() {
		Place p = Place.VILLAGE;
		double heliFrom = 3.0;
		double heliHits = 8.0;
		double planeFrom = 8.7;
		double planeHits = 11.7;
		double theyCome = 13.4;
		Vec3 heliAt = p.point(2, 0.2, 20);
		Vec3 planeAt = p.point(2.5, 0.2, 14);
		stand(p, 0, -19.5);
		context.waitTicks(60);
		run("fill 583 65 820 588 69 823 air", "fill 597 65 821 599 70 823 air", "fill 602 65 821 604 70 823 air", "fill 608 65 821 610 70 823 air", "kill @e[type=villager]", "kill @e[type=iron_golem]", "kill @e[type=cat]", "kill @e[type=item]");
		double[][] people = {{-2.4, -10, 1}, {2.6, -5.5, 2}, {-1.8, 3.5, 3}, {1.0, 9, 4}, {-3, 12, 5}, {3.4, 14, 1}, {-0.6, 19, 2}};
		String[] works = {"farmer", "librarian", "cleric", "weaponsmith", "butcher"};
		for (double[] one : people) {
			run("summon villager " + p.at(one[0], 0.1, one[1]) + " {Tags:[\"stage\"],PersistenceRequired:1b,VillagerData:{profession:\"minecraft:" + works[(int) one[2] - 1] + "\",level:2,type:\"minecraft:plains\"},Rotation:["
					+ (one[0] < 0 ? 0 : 180) + "f,0f]}");
		}
		Machine heli = new Machine(Machine.helicopter(), t -> {
			double part = Math.clamp((t - heliFrom) / (heliHits - heliFrom), 0, 1);
			double turned = 0.6 + part * part * 13;
			double round = 7 * (1 - part);
			Vec3 middle = mix(p.point(15, 19, 31), heliAt, part).add(0, 7 * Math.sin(part * Math.PI) * (1 - part), 0);
			return new Machine.Pose(middle.add(Math.cos(turned) * round, 0, Math.sin(turned) * round), (float) (60 + Math.toDegrees(turned) * 1.5 + part * part * 500), (float) (8 + 26 * part * part), (float) (12 * Math.sin(t * 5) + 22 * part));
		}, (float) heliFrom, (float) heliHits, new Vec3(0, 3.2, -1), 9);
		Vec3 planeStarts = p.point(46, 47, 104);
		Vec3 along = planeAt.subtract(planeStarts);
		Machine plane = new Machine(Machine.plane(), t -> {
			double part = Math.clamp((t - planeFrom) / (planeHits - planeFrom), 0, 1);
			Vec3 at = mix(planeStarts, planeAt, part).add(0, 7 * Math.sin(part * Math.PI), 0);
			double down = Math.toDegrees(Math.atan2(-along.y - 7 * Math.PI * Math.cos(part * Math.PI), along.horizontalDistance()));
			return new Machine.Pose(at, (float) Math.toDegrees(Math.atan2(-along.x, along.z)), (float) down, (float) (16 + 16 * Math.sin(part * 5)));
		}, (float) planeFrom, (float) planeHits, new Vec3(4.6, 3, 1), 13);
		Director.PROPS.add(heli);
		Director.PROPS.add(plane);
		Director.PROPS.add(new Fireball((float) heliHits, heliAt.add(0, 1, 0), 8, 420, 160, 4.5f));
		Director.PROPS.add(new Fireball((float) planeHits, planeAt.add(0, 1, 0), 13, 800, 320, 5.5f));
		Director.PROPS.add(new Fireball((float) planeHits + 0.35f, planeAt.add(p.point(6, 0, 5).subtract(p.point(0, 0, 0))), 8, 260, 60, 4.5f));

		List<Vec3> chief = new ArrayList<>();
		Film film = film("village", (t, eye) -> {
			Film.View ahead = new Film.View(p.yaw(), 0);
			if (t < 4.0) {
				return ahead.and(keys(t, 0.5, 0, 1.0, -20, 1.8, -20, 2.4, 6, 3.3, 0), keys(t, 0, 2, 1.0, 5, 2.2, 1));
			}
			if (t < heliHits + 0.5) {
				return Film.View.at(eye, heli.at((float) t).add(0, 1.5, 0));
			}
			if (t < planeFrom + 0.35) {
				return Film.View.at(eye, heliAt.add(0, 4, 0));
			}
			if (t < planeHits) {
				return Film.View.at(eye, plane.at((float) t).add(0, 1.5, 0));
			}
			if (t < theyCome + 0.5 || chief.isEmpty()) {
				return ahead.and(keys(t, planeHits, 0, planeHits + 0.25, -6, planeHits + 1.2, 3), keys(t, planeHits, -4, planeHits + 0.18, -30, planeHits + 1.0, 4, planeHits + 1.6, -1));
			}
			Film.View him = Film.View.at(eye, chief.getFirst().add(0, 1.55, 0));
			return him.and(keys(t, 15.6, 0, 16.0, -38, 16.4, -36, 16.9, 36, 17.3, 34, 17.7, 0), keys(t, 15.6, 0, 16.2, 2, 17.7, 0));
		});
		film.lag = 0.11;
		film.walks = p.yaw();
		film.note = t -> String.format(Locale.ROOT, "%.2f\t%.2f", heli.flies((float) t) ? heli.at((float) t).distanceTo(film.eye()) : -1, plane.flies((float) t) ? plane.at((float) t).distanceTo(film.eye()) : -1);
		film.after = client -> {
			double t = film.now();
			Director.lens = 1 - 0.36f * Shot.smooth(4.5, 5.0, t) * (1 - Shot.smooth(6.3, 7.1, t)) - 0.42f * Shot.smooth(planeFrom + 0.6, planeFrom + 1.0, t) * (1 - Shot.smooth(planeHits - 1.1, planeHits - 0.45, t));
		};
		film.shakes(heliHits, 2.6, 1.0).shakes(planeHits - 0.9, 0.5, 2.5).shakes(planeHits, 7, 1.5).shakes(planeHits + 0.35, 3, 1.2);
		var input = context.getInput();
		input.holdKey(options -> options.keyUp);
		context.waitTicks(1);
		film.at(4.4, () -> input.releaseKey(options -> options.keyUp));
		film.at(heliHits, () -> {
			film.mark("heli");
			boom(heliAt.add(0, 1, 0), 5);
			smoke(heliAt, 60, 3);
		});
		film.at(heliHits + 0.4, () -> boom(heliAt.add(2, 0, 2), 3));
		film.at(planeHits - 0.95, () -> input.holdKey(options -> options.keyDown));
		film.at(planeHits, () -> {
			film.mark("plane");
			input.releaseKey(options -> options.keyDown);
			boom(planeAt.add(0, 2, 0), 7);
			boom(planeAt.add(5, 1.5, -3), 5);
			smoke(planeAt, 160, 6);
			run("damage @p 7 minecraft:explosion");
		});
		film.at(planeHits + 0.35, () -> boom(planeAt.add(5, 2, 6), 6));
		film.at(planeHits + 0.9, () -> {
			boom(planeAt.add(11, 1, 1), 4);
			smoke(planeAt, 120, 7);
		});
		film.at(theyCome, () -> {
			String[] looks = {"chief", "fighter_1", "fighter_2", "fighter_1", "fighter_2"};
			for (int i = 0; i < looks.length; i++) {
				run("summon mannequin " + p.at(0, 0, 24 + i) + " {Tags:[\"stage\",\"f" + i + "\"],immovable:1b,hide_description:1b,Invulnerable:1b,NoGravity:1b,profile:{texture:\"chaos:entity/" + looks[i] + "\",model:\"wide\"},"
						+ "equipment:{mainhand:{id:\"minecraft:crossbow\",count:1,components:{\"minecraft:item_model\":\"chaos:rifle\",\"minecraft:charged_projectiles\":[{id:\"minecraft:arrow\",count:1}]}}}}");
			}
		});
		Vec3[] me = {null};
		double[] low = new double[5];
		double[][] ends = {{0.1, 2.5}, {-1.75, 2.3}, {1.85, 2.2}, {-1.15, 4.1}, {1.25, 4.0}};
		double[][] starts = {{0.4, 15}, {-0.8, 16.5}, {1.8, 15.8}, {-0.3, 19}, {1.4, 19.5}};
		for (int tick = 0; tick < 100; tick++) {
			double t = theyCome + 0.05 * (tick + 1);
			film.at(t, () -> {
				if (me[0] == null) {
					me[0] = context.computeOnClient(client -> client.player.position());
				}
				Vec3 mine = me[0];
				List<Vec3> now = server.computeOnServer(s -> {
					List<Vec3> all = new ArrayList<>();
					for (int i = 0; i < 5; i++) {
						String tag = "f" + i;
						double part = Math.clamp((t - theyCome - 0.05 - 0.12 * i) / (2.3 + 0.08 * i), 0, 1);
						part = part < 0.8 ? part * 1.1 : 0.88 + 0.12 * Math.sin((part - 0.8) / 0.2 * Math.PI / 2);
						double a = Mth.lerp(Shot.smooth(0.55, 0.95, part), starts[i][0], ends[i][0]);
						double c = Mth.lerp(part, starts[i][1], ends[i][1]);
						Vec3 at = mine.add(p.point(a, 0, c).subtract(p.point(0, 0, 0)));
						double ground = s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
						low[i] = low[i] == 0 ? ground : low[i] + Math.clamp(ground - low[i], -0.45, 0.45);
						at = new Vec3(at.x, low[i], at.z);
						all.add(at);
						for (Entity one : s.overworld().getEntitiesOfClass(Mannequin.class, AABB.ofSize(mine, 90, 60, 90), e -> e.entityTags().contains(tag))) {
							Film.View to = Film.View.at(at.add(0, 1.5, 0), mine.add(0, 1.55, 0));
							float down = (float) Mth.lerp(Shot.smooth(0.86, 1, part), 32, to.pitch() - 3);
							one.snapTo(at.x, at.y, at.z, (float) to.yaw(), down);
							one.setYHeadRot((float) to.yaw());
							one.setYBodyRot((float) to.yaw());
						}
					}
					return all;
				});
				chief.clear();
				chief.add(now.getFirst());
			});
		}
		film.at(18.4, () -> {});
		film.roll(18.4);
		film.end();
		input.releaseKey(options -> options.keyUp);
		run("tp @e[tag=stage] 0 -200 0");
	}

	private void boom(Vec3 at, float strong) {
		server.runOnServer(s -> s.overworld().explode(null, at.x, at.y, at.z, strong, true, Level.ExplosionInteraction.TNT));
	}

	private void smoke(Vec3 at, int many, double wide) {
		run("particle campfire_signal_smoke " + at.x + " " + (at.y + 2) + " " + at.z + " " + wide + " 1.5 " + wide + " 0.02 " + many + " force", "particle lava " + at.x + " " + (at.y + 1) + " " + at.z + " 2 1 2 1 " + many + " force");
	}

	// ---------------------------------------------------------------- the skeleton

	private void skeleton(Place p, double b, double c, float yaw) {
		run("summon skeleton " + p.at(0, b, c) + " {Tags:[\"stage\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:scale\",base:" + (b > 0 ? 1.9 : 1.0) + "}],Rotation:[" + yaw + "f,0f],equipment:{mainhand:{id:\"minecraft:bow\",count:1},head:{id:\"minecraft:stone_button\",count:1,components:{\"minecraft:item_model\":\"minecraft:air\"}}}}");
	}

	private static void turned(Minecraft client, float head, float body, float pitch) {
		for (Entity one : client.level.entitiesForRendering()) {
			if (one instanceof Skeleton him) {
				him.yHeadRot = him.yHeadRotO = head;
				him.yBodyRot = him.yBodyRotO = body;
				him.setYRot(body);
				him.yRotO = body;
				him.setXRot(pitch);
				him.xRotO = pitch;
			}
		}
	}

	private void cave() {
		Place p = Place.CAVE;
		stand(p, 0, 4);
		context.waitTicks(40);
		server.runOnServer(s -> Sets.cave(s.overworld()));
		run("setblock " + pos(p, -2, 0, 30) + " spawner{SpawnData:{entity:{id:\"minecraft:skeleton\"}},SpawnCount:0s,Delay:20000s,MinSpawnDelay:20000s,MaxSpawnDelay:20000s,RequiredPlayerRange:32s}",
				"setblock " + pos(p, 3, 0, 33) + " chest[facing=north]", "item replace entity @p hotbar.0 with torch 12", "item replace entity @p hotbar.1 with iron_sword", "item replace entity @p hotbar.2 with iron_pickaxe",
				"item replace entity @p hotbar.3 with bread 7", "kill @e[type=item]");
		stand(p, 0, 5);
		skeleton(p, 0, 28.3, 35);
		run("setblock " + pos(p, 1, 3, 26) + " light[level=13]");
		context.waitTicks(40);
		double turns = 5.0;
		double hands = 6.1;
		double dark = 6.75;
		double end = 7.45;
		Vec3 him = p.point(0, 1.0, 28.3);
		Director.PROPS.add(Domain.dark(him, (float) dark, 0.62f, 14));
		Film film = film("cave", (t, eye) -> {
			Film.View ahead = new Film.View(p.yaw(), 0);
			return t < 2.6 ? ahead.and(keys(t, 0, 0, 0.9, 16, 1.5, 12, 2.2, -3), keys(t, 0, 3, 0.8, -4, 1.8, 4)) : Film.View.at(eye, him.add(0, 0.55, 0));
		});
		film.lag = 0.12;
		film.walks = p.yaw();
		film.after = client -> {
			double t = film.now();
			turned(client, (float) keys(t, turns, 35, turns + 0.7, 180), (float) keys(t, turns + 0.35, 35, turns + 0.95, 180), 0);
			Director.hands = Shot.smooth(hands, hands + 0.22, t);
			Director.lens = 1 - 0.5f * Shot.smooth(turns, turns + 0.75, t);
		};
		var input = context.getInput();
		input.holdKey(options -> options.keyUp);
		film.at(3.3, () -> input.releaseKey(options -> options.keyUp));
		film.at(4.1, () -> input.holdKey(options -> options.keyUp));
		film.at(5.1, () -> input.releaseKey(options -> options.keyUp));
		film.at(turns, () -> film.mark("turns"));
		film.at(hands, () -> film.mark("hands"));
		film.at(dark, () -> film.mark("dark"));
		film.shakes(hands + 0.15, 0.9, 0.5).shakes(dark, 1.6, 2);
		film.roll(end);
		film.end();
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
		run("item replace entity @p hotbar.0 with torch 12", "item replace entity @p hotbar.1 with iron_sword", "item replace entity @p hotbar.2 with iron_pickaxe", "item replace entity @p hotbar.3 with bread 7");
		stand(p, 0, 0);
		skeleton(p, 1, 8, 180);
		context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.OFF));
		context.waitTicks(40);
		float shot = 7.9f;
		double end = 8.25;
		Vec3 head = p.point(0, 1.62, 0);
		Vec3 him = p.point(0, 3.2, 8);
		Arrows arrows = new Arrows(head, p.point(0, 0, 1).subtract(p.point(0, 0, 0)), new float[] {1.7f, 2.5f, 3.5f, 4.8f, 6.3f}, 6.95f, shot);
		Director.PROPS.add(Domain.sky(p.point(0, 0, 0), 120));
		Director.PROPS.add(arrows);
		Film film = film("domain", (t, eye) -> {
			Film.View to = Film.View.at(eye, him);
			return to.and(keys(t, 0.1, 0, 0.75, -38, 1.45, 4, 2.5, 0, 2.9, 0, 4.0, 95, 5.4, 235, 6.4, 360), keys(t, 0.1, 6, 0.75, -10, 1.45, 0, 2.9, 0, 3.8, -22, 4.7, -40, 5.6, -14, 6.4, 0));
		});
		film.lag = 0.08;
		film.note = t -> String.valueOf(arrows.many((float) t));
		film.after = client -> {
			double t = film.now();
			turned(client, 180, 180, 8);
			Director.hands = 1 - Shot.smooth(1.3, 1.6, t);
			Director.lens = 1 - 0.5f * Shot.smooth(6.45, 6.8, t) * (1 - Shot.smooth(6.95, 7.2, t));
			Director.arm = t < 6.3 ? 0 : (float) keys(t, 6.3, -0.4, 6.7, -3.05, shot - 0.12, -3.1, shot, -1.5);
		};
		film.at(6.3, () -> film.mark("arm"));
		film.at(6.95, () -> film.mark("turned"));
		film.at(shot, () -> film.mark("shot"));
		film.shakes(shot, 1.4, 3);
		film.roll(end);
		film.end();
		context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.FANCY));
	}

	// ---------------------------------------------------------------- the mine

	private void mine() {
		Place p = Place.MINE;
		stand(p, 0, 0.3);
		context.waitTicks(40);
		server.runOnServer(s -> Sets.mine(s.overworld()));
		run("kill @e[type=item]", "item replace entity @p hotbar.0 with iron_pickaxe", "item replace entity @p hotbar.1 with iron_sword", "item replace entity @p hotbar.2 with torch 9", "item replace entity @p hotbar.3 with bread 5",
				"item replace entity @p hotbar.4 with raw_iron 11", "effect clear @p");
		stand(p, 0, 0.3);
		context.waitTicks(40);
		double first = 2.9;
		double second = 6.7;
		double third = 11.0;
		double pause = 13.7;
		Film film = film("mine", (t, eye) -> new Film.View(
				p.yaw() + keys(t, first, 0, first + 0.38, 178, first + 1.2, 184, first + 1.65, 360, second, 360, second + 0.3, 190, second + 0.75, 160, second + 1.15, 195, second + 1.5, 180, second + 2.0, 360, third, 360, third + 0.85, 540),
				keys(t, 0, 7, 1.3, 9, 1.9, 34, first, 30, first + 0.38, 2, first + 1.2, 0, first + 1.65, 8, 5.4, 10, 6.0, 38, second, 34, second + 0.3, 0, second + 0.75, -5, second + 1.2, 4, second + 2.0, 12, 9.6, 34, third, 30, third + 0.85, -3)));
		film.lag = 0.05;
		var input = context.getInput();
		input.holdMouse(0);
		film.at(first - 0.45, () -> input.releaseMouse(0));
		film.at(first, () -> film.mark("first"));
		film.at(first + 1.75, () -> input.holdMouse(0));
		film.at(second - 0.4, () -> input.releaseMouse(0));
		film.at(second, () -> film.mark("second"));
		film.at(second + 2.1, () -> {
			input.holdMouse(0);
			monsters(p);
			run("setblock " + pos(p, 0, 3, -3) + " light[level=12]", "setblock " + pos(p, 0, 5, -8) + " light[level=13]");
		});
		film.at(third - 0.85, () -> input.releaseMouse(0));
		film.at(third, () -> film.mark("third"));
		film.after = client -> Director.lens = 1 - 0.13f * Shot.smooth(third + 1.0, pause, film.now());
		film.at(third + 0.6, () -> film.mark("seen"));
		film.roll(pause);
		film.mark("pause");
		input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		double[] cursor = {Film.WIDTH * 0.5, Film.HEIGHT * 0.5};
		film.note = t -> String.format(Locale.ROOT, "%.1f\t%.1f", cursor[0] / Film.WIDTH, cursor[1] / Film.HEIGHT);
		moves(film, cursor, "menu.returnToMenu", 0.25, 0.6);
		film.mark("click");
		input.pressMouse(0);
		film.roll(film.now() + 0.45);
		// a world of a test is never done with saving: on to what comes after it
		context.runOnClient(client -> client.setScreen(new TitleScreen(false)));
		context.waitTicks(3);
		film.mark("title");
		moves(film, cursor, "menu.quit", 0.05, 0.65);
		film.mark("click");
		film.roll(film.now() + 0.3);
		film.end();
	}

	/** The hand on the mouse: waits a little, then goes to that button. */
	private void moves(Film film, double[] cursor, String button, double waits, double needs) {
		double from = film.now() + waits;
		double[] start = cursor.clone();
		film.note = t -> {
			double part = Shot.smooth(from, from + needs, t);
			double[] to = where(button);
			if (to != null) {
				cursor[0] = Mth.lerp(part, start[0], to[0]);
				cursor[1] = Mth.lerp(part, start[1], to[1]) - Math.sin(part * Math.PI) * Film.HEIGHT * 0.03;
				context.getInput().setCursorPos(cursor[0], cursor[1]);
			}
			return String.format(Locale.ROOT, "%.4f\t%.4f", cursor[0] / Film.WIDTH, cursor[1] / Film.HEIGHT);
		};
		film.roll(from + needs + 0.25);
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
	private void monsters(Place p) {
		Random random = new Random(5);
		String[] small = {"zombie", "creeper", "skeleton", "husk", "witch", "stray", "drowned", "bogged", "pillager", "vindicator", "creeper", "zombie", "piglin_brute"};
		String[] tall = {"enderman", "wither_skeleton", "zombie", "enderman", "ravager", "husk", "wither_skeleton"};
		List<String> all = new ArrayList<>();
		int next = 0;
		for (int row = 0; row < 15; row++) {
			double c = -2.7 - row * 1.0;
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
