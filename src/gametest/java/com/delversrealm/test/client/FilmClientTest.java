package com.delversrealm.test.client;

import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.CourseDevice;
import com.delversrealm.dungeon.CourseWork;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.test.client.Film.View;
import com.delversrealm.world.ModDimensions;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/**
 * Films the scenes of the trailer; never runs by itself.
 *
 *   DR_CLIENT_TEST=film DR_FILM=castle,storm DR_FILM_OUT=/some/folder xvfb-run -a ./gradlew runClientGameTest
 */
public class FilmClientTest implements FabricClientGameTest {
	private ClientGameTestContext context;
	private TestSingleplayerContext world;
	private TestServerContext server;

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!"film".equals(System.getenv("DR_CLIENT_TEST"))) {
			return;
		}
		List<String> scenes = Arrays.asList(System.getenv("DR_FILM").split(","));
		context = ctx;
		try (TestSingleplayerContext made = context.worldBuilder().create()) {
			world = made;
			server = made.getServer();
			for (String cmd : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "time set 14000", "difficulty normal", "gamemode spectator @p"}) {
				server.runCommand(cmd);
			}
			world.getClientLevel().waitForChunksRender();
			for (String scene : scenes) {
				switch (scene) {
					case "castle" -> castle();
					case "caverns" -> caverns();
					case "company" -> company();
					case "pendulum" -> pendulum();
					case "storm" -> storm();
					case "sun" -> sun();
					default -> throw new AssertionError("no scene " + scene);
				}
				server.runCommand("gamemode spectator @p");
				server.runCommand("execute as @e[type=!minecraft:player] run tp @s 0 -400 0");
				context.waitTicks(5);
			}
		}
	}

	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	/** The player goes there, and everything around is drawn. */
	private void go(ResourceKey<Level> where, Vec3 at, float yaw, int chunks) {
		context.runOnClient(client -> {
			System.out.println("[film] sees " + client.options.renderDistance().get() + " chunks far, now " + chunks);
			client.options.renderDistance().set(chunks);
		});
		server.runOnServer(s -> player(s).teleportTo(s.getLevel(where), at.x, at.y, at.z, Set.of(), yaw, 0.0f, true));
		for (int i = 0; !context.computeOnClient(client -> client.level != null && client.level.dimension() == where && client.screen == null); i++) {
			if (i % 100 == 0) {
				System.out.println("[film] on the way: " + context.computeOnClient(client -> client.level.dimension().identifier() + ", " + client.screen + ", " + client.player.position())
						+ ", for the server " + server.computeOnServer(s -> player(s).level().dimension().identifier() + " " + player(s).position()));
			}
			if (i > 600) {
				throw new AssertionError("does not arrive in " + where);
			}
			context.waitTick();
		}
		context.waitTicks(40);
		int sees = server.computeOnServer(s -> {
			s.getPlayerList().setViewDistance(chunks);
			return s.getPlayerList().getViewDistance();
		});
		long since = System.currentTimeMillis();
		int waited = 0;
		while (waited < 100 || System.currentTimeMillis() - since < 60_000 && !context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections() && client.level.getChunkSource().getLoadedChunksCount() >= Math.pow(2 * chunks + 1, 2) * 0.8)) {
			context.waitTick();
			waited++;
		}
		System.out.println("[film] server sees " + sees + ", waited " + waited + " ticks, " + (System.currentTimeMillis() - since) + " ms, "
				+ context.computeOnClient(client -> client.level.getChunkSource().getLoadedChunksCount() + " chunks, drawn " + client.levelRenderer.hasRenderedAllSections()));
		context.waitTicks(40); // until the titles of the place are gone
	}

	// ---------------------------------------------------------------- places

	/** From low behind the crystals up to the castle of the abyss. */
	private void castle() {
		AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.around(s.getLevel(ModDimensions.ABYSSAL_KINGDOM), 0, 0).getFirst());
		Vec3 c = site.centre().getBottomCenter();
		Vec3 front = Vec3.atLowerCornerOf(site.facing().getUnitVec3i());
		Vec3 side = Vec3.atLowerCornerOf(site.facing().getClockWise().getUnitVec3i());
		go(ModDimensions.ABYSSAL_KINGDOM, c.add(front.scale(50)).add(0, 24, 0), 0.0f, 8);
		Film.shoot(context, "castle", 1.6, t -> 1.0, t -> {
			double x = Film.out(t / 1.9);
			Vec3 eye = Film.way(x, c.add(front.scale(74)).add(side.scale(34)).add(0, 6, 0), c.add(front.scale(58)).add(side.scale(22)).add(0, 13, 0), c.add(front.scale(47)).add(side.scale(12)).add(0, 21, 0));
			return View.at(eye, c.add(0, 21 + 5 * x, 0), 2.0 - 2.0 * x, 66.0);
		}, t -> {});
	}

	private void caverns() {
		String at = server.computeOnServer(s -> CavernsClientTest.viewpoint(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), "crystal_caverns", 0));
		double[] p = Arrays.stream(at.split(" ")).mapToDouble(Double::parseDouble).toArray();
		Vec3 eye = new Vec3(p[0] + 0.5, p[1] + 0.5, p[2] + 0.5);
		Vec3 ahead = Vec3.directionFromRotation(0.0f, (float) p[3]);
		Vec3 side = ahead.yRot((float) Math.PI / 2.0f);
		go(ModDimensions.CRYSTAL_CAVERNS, eye, (float) p[3], 7);
		Film.shoot(context, "caverns", 1.6, t -> 1.0, t -> {
			double x = Film.out(t / 1.9);
			Vec3 from = eye.add(ahead.scale(11.0 * x)).add(side.scale(2.0 - 3.0 * x)).add(0.0, 1.0 - 2.0 * x, 0.0);
			return View.at(from, from.add(ahead.scale(10.0)).add(side.scale(3.0 - 5.0 * x)).add(0.0, 0.6, 0.0), 5.0 - 7.0 * x, 74.0);
		}, t -> {});
	}

	// ---------------------------------------------------------------- the dungeons

	private record Hall(DungeonLayout plan, Room room, BlockPos origin) {
		Vec3 middle() {
			return origin.offset(room.floor()).getBottomCenter();
		}

		Vec3 in() {
			return Vec3.atLowerCornerOf(room.fromParent().getUnitVec3i());
		}

		Vec3 right() {
			return Vec3.atLowerCornerOf(room.fromParent().getClockWise().getUnitVec3i());
		}

		/** So far onward from the middle, to the right of it, above the floor. */
		Vec3 at(double onward, double right, double up) {
			return middle().add(in().scale(onward)).add(right().scale(right)).add(0.0, up, 0.0);
		}

		float yaw() {
			return room.fromParent().toYRot();
		}
	}

	private Hall hall(int place, DungeonLayout plan, Room room) {
		BlockPos origin = new BlockPos(-900_000 - place * 1000, 0, 0);
		server.runOnServer(s -> DungeonBuilder.build(s.getLevel(Dungeons.DUNGEON), plan, origin, room));
		return new Hall(plan, room, origin);
	}

	private Hall last(int place, DungeonTheme theme) {
		long seed = 700;
		while (DungeonLayout.generate(seed).theme != theme) {
			seed++;
		}
		DungeonLayout plan = DungeonLayout.generate(seed);
		return hall(place, plan, plan.last());
	}

	private void summon(String what, Vec3 at, double yaw, String more) {
		server.runCommand(String.format(Locale.ROOT, "execute in delversrealm:dungeon run summon delversrealm:%s %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[%.1ff,0f]%s}",
				what, at.x, at.y, at.z, yaw, more));
	}

	/** Three companions come through a hall, side by side. */
	private void company() {
		Hall hall = last(0, DungeonTheme.CRYSTAL);
		server.runCommand("gamemode creative @p");
		go(Dungeons.DUNGEON, hall.at(-8.0, 0.0, 0.0), hall.yaw(), 5);
		server.runCommand("gamemode spectator @p");
		String owner = context.computeOnClient(client -> client.player.getStringUUID());
		double[][] places = {{-1.9, 0.0}, {-3.0, 1.6}, {-3.0, -1.6}};
		for (int job = 0; job < 3; job++) {
			summon("companion", hall.at(places[job][0], places[job][1], 0.0), hall.yaw(), ",CompanionJob:" + job + ",CompanionMode:1,CustomNameVisible:0b,Owner:\"" + owner + "\"");
		}
		context.waitTicks(20);
		Film.shoot(context, "company", 1.6, t -> 1.0, t -> {
			double x = Film.ease(t / 1.6);
			return View.at(hall.at(1.5 + 1.3 * x, 2.6 - 3.4 * x, 0.4 + 0.35 * x), hall.at(-1.9 + 1.6 * t, 0.0, 0.95), -4.0 + 6.0 * x, 52.0);
		}, t -> {
			Vec3 step = hall.in().scale(0.085);
			server.runCommand(String.format(Locale.ROOT, "execute as @e[type=delversrealm:companion] at @s run tp @s ~%.3f ~ ~%.3f", step.x, step.z));
		});
	}

	/** The blades of the clock tower, from between them. */
	private void pendulum() {
		DungeonLayout plan = null;
		Room room = null;
		CourseWork work = null;
		for (long seed = 3000; work == null; seed++) {
			plan = DungeonLayout.forgotten(seed, DungeonTheme.CLOCKTOWER);
			for (Room r : plan.rooms) {
				if (r.type() == Type.COURSE && work == null) {
					work = Course.of(plan, r).works.stream().filter(w -> w.kind() == CourseWork.Kind.PENDULUM).findFirst().orElse(null);
					room = r;
				}
			}
		}
		Hall hall = hall(1, plan, room);
		CourseWork blade = work;
		BlockPos centre = hall.origin().offset(room.floor());
		Course course = Course.of(plan, room);
		DungeonTheme theme = plan.theme;
		Vec3 corner = Vec3.atLowerCornerOf(centre);
		Vec3 pivot = corner.add(blade.place());
		Vec3 low = pivot.subtract(0.0, blade.length(), 0.0);
		Vec3 along = Vec3.directionFromRotation(0.0f, (float) blade.yaw()); // the way it swings across
		Vec3 aside = along.yRot((float) Math.PI / 2.0f);
		go(Dungeons.DUNGEON, low.subtract(along.scale(5.0)), 0.0f, 5);
		server.runOnServer(s -> course.works.stream().filter(CourseWork::moves).forEach(w -> put(s, centre, w, theme)));
		context.waitTicks(20);
		Film.look(context, View.at(low.subtract(along.scale(4.6)), low, 0.0, 66.0));
		long now = context.computeOnClient(client -> client.level.getGameTime());
		int wait = 0;
		for (int i = 0; i < blade.cycle(); i++) { // until it is as high as it goes
			wait = blade.angle(now + i) > blade.angle(now + wait) ? i : wait;
		}
		context.waitTicks(Math.max(1, wait));
		Film.shoot(context, "pendulum", 1.5, t -> 1.35, t -> {
			double x = t / 1.5;
			Vec3 eye = low.subtract(along.scale(3.7 - 1.9 * x)).add(aside.scale(0.9 - 0.9 * x)).add(0.0, 0.1 - 0.2 * x, 0.0);
			return View.at(eye, low.add(along.scale(1.5)).add(0.0, 0.7 - 0.3 * x, 0.0), 5.0 - 8.0 * x, 70.0).shaken(t, 0.08);
		}, t -> {});
	}

	private static void put(MinecraftServer s, BlockPos centre, CourseWork work, DungeonTheme theme) {
		try {
			var put = CourseDevice.class.getDeclaredMethod("put", ServerLevel.class, BlockPos.class, CourseWork.class, BlockState.class);
			put.setAccessible(true);
			put.invoke(null, s.getLevel(Dungeons.DUNGEON), centre, work, theme.accent.get().defaultBlockState());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** The player in armour in the middle, and monsters all around. */
	private Hall fight(int place, DungeonTheme theme, String weapon, String set, String[] foes, double from, double to) {
		Hall hall = last(place, theme);
		server.runCommand("gamemode creative @p");
		go(Dungeons.DUNGEON, hall.at(0.0, 0.0, 0.0), hall.yaw(), 5);
		server.runCommand("clear @p");
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon);
		for (String[] piece : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
			server.runCommand("item replace entity @p armor." + piece[0] + " with delversrealm:" + set + "_" + piece[1]);
		}
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		for (int i = 0; i < foes.length; i++) {
			double around = Math.toRadians(from + (to - from) * i / Math.max(1, foes.length - 1));
			double far = 3.6 + i % 2 * 0.9;
			Vec3 at = hall.at(Math.cos(around) * far, Math.sin(around) * far, 0.0);
			Vec3 back = hall.middle().subtract(at);
			summon(foes[i], at, Math.toDegrees(Math.atan2(-back.x, back.z)), "");
		}
		context.waitTicks(30);
		return hall;
	}

	/** The thunder sword's technique among the soldiers of the ruins; slow while the lightning comes down. */
	private void storm() {
		Hall hall = fight(2, DungeonTheme.STORM, "thunder_sword", "thunder", new String[] {"ruin_soldier", "moss_sentinel", "ruin_soldier", "ruin_golem", "ruin_soldier", "moss_sentinel"}, -125.0, 125.0);
		Film.look(context, View.at(hall.at(-5.4, 1.8, 1.0), hall.at(0.0, 0.0, 1.4), 0.0, 60.0));
		context.getInput().pressKey(GLFW.GLFW_KEY_Z);
		Film.shoot(context, "storm", 1.6, t -> t < 0.9 ? 1.25 : 0.7, t -> {
			Vec3 hero = Film.hero(context, t);
			Vec3 eye = hall.at(-4.7 + 0.8 * t, 1.8 - 2.4 * t, 0.8 + 0.7 * t);
			return View.at(eye, hero.lerp(hall.middle(), 0.35).add(0.0, 1.25, 0.0), 4.0 - 5.0 * t, 50.0).shaken(t, t > 0.3 ? 0.45 : 0.05);
		}, t -> {});
	}

	/** The greatsword is gathered and breaks the floor. */
	private void sun() {
		Hall hall = fight(3, DungeonTheme.EMBER, "sun_greatsword", "sun_iron", new String[] {"ruin_soldier", "moss_sentinel", "ruin_golem", "ruin_soldier", "ruin_soldier"}, -40.0, 40.0);
		Film.look(context, View.at(hall.at(-2.4, 2.4, 0.4), hall.at(0.0, 0.0, 1.6), 0.0, 58.0));
		context.getInput().holdKey(GLFW.GLFW_KEY_B);
		context.waitTicks(24);
		boolean[] let = new boolean[1];
		Film.shoot(context, "sun", 3.3, t -> t < 1.3 ? 1.0 : t < 2.1 ? 0.4 : 0.8, t -> {
			double x = Film.ease(t / 1.2);
			double y = Film.out((t - 1.25) / 1.6);
			Vec3 eye = hall.at(-1.2 - 0.9 * x - 0.5 * y, 2.5 - 0.3 * x + 0.1 * y, 0.35 + 0.3 * x + 0.9 * y);
			return View.at(eye, hall.at(0.4 * x + 2.4 * y, 0.0, 1.7 - 0.5 * y), -5.0 + 5.0 * x, 58.0 + 8.0 * y).shaken(t, t > 1.27 ? 0.9 * Math.exp(-(t - 1.27) * 1.7) + 0.05 : 0.04 + 0.12 * x);
		}, t -> {
			if (t == 17 && !let[0]) {
				let[0] = true;
				context.getInput().releaseKey(GLFW.GLFW_KEY_B);
			}
		});
	}
}
