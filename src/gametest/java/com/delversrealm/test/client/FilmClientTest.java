package com.delversrealm.test.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.DungeonAltarBlock;
import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.CourseDevice;
import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.CourseWork;
import com.delversrealm.dungeon.CourseWork.Kind;
import com.delversrealm.dungeon.DungeonAltars;
import com.delversrealm.dungeon.DungeonBuilder;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import com.delversrealm.ruins.RuinType;
import com.delversrealm.test.client.Film.View;
import com.delversrealm.world.ModDimensions;
import java.util.Arrays;
import java.util.function.DoubleFunction;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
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
				context.runOnClient(client -> client.options.bobView().set(false));
				switch (scene) {
					case "glimmer" -> glimmer();
					case "altar" -> altar();
					case "caverns" -> caverns("caverns", "crystal_caverns", 0, 4.3);
					case "moss" -> caverns("moss", "glowmoss_hollow", 0, 4.3);
					case "ruins" -> ruins();
					case "dunes" -> dunes();
					case "castle" -> castle();
					case "arrive" -> arrive();
					case "gaol", "cathedral", "palace", "clocktower", "tomb", "mist", "ocean" -> through(scene);
					case "pendulum" -> pendulum();
					case "flames" -> flames();
					case "ranks" -> ranks();
					case "draw" -> draw();
					case "storm" -> storm();
					case "sun" -> sun();
					case "lights" -> lights();
					case "knight" -> knight();
					case "giant" -> giant();
					case "sunlit" -> sunlit();
					case "abyssal" -> abyssal();
					case "king" -> king();
					case "forge" -> forge();
					case "blinks" -> device(scene, DungeonTheme.CLOCKTOWER, Kind.BLINK, 0.78, 1.7, 70);
					case "rams" -> device(scene, DungeonTheme.CLOCKTOWER, Kind.RAM, 0.8, 1.7, 60);
					case "blades" -> device(scene, DungeonTheme.CLOCKTOWER, Kind.PENDULUM, 0.77, 1.7, 72);
					case "spears" -> device(scene, DungeonTheme.TOMB, Kind.SPEARS, 0.72, 1.6, 66);
					case "boulder" -> device(scene, DungeonTheme.TOMB, Kind.BOULDER, 0.3, 1.6, 70);
					case "bridge" -> device(scene, DungeonTheme.MIST, Kind.BRIDGE, 0.05, 1.6, 74);
					case "regent" -> master(scene, "clockwork_regent", DungeonTheme.CLOCKTOWER, 62, 2.2, new double[] {0.0, 0.0, 1.05, 22.0, 2.2, 42.0}, 1.05, new Orbit(204, 176, 7.2, 6.0, 0.5, 0.9, 3.0, 58));
					case "colossal" -> master(scene, "mausoleum_crystal_golem", DungeonTheme.CRYSTAL, 53, 2.2, new double[] {0.0, 0.0, 1.07, 21.0, 2.2, 40.0}, 1.07, new Orbit(160, 184, 8.0, 6.6, 0.5, 0.8, 2.8, 60));
					case "pharaoh" -> master(scene, "trial_pharaoh", DungeonTheme.TOMB, 50, 2.1, new double[] {0.0, 0.0, 0.97, 16.0, 2.1, 36.0}, 0.97, new Orbit(200, 182, 6.6, 7.0, 0.5, 0.9, 3.1, 60));
					case "reaper" -> master(scene, "blood_reaper", DungeonTheme.BLOOD, 42, 2.0, new double[] {0.0, 0.0, 0.94, 22.0, 2.0, 40.0}, 0.94, new Orbit(218, 232, 7.4, 6.6, 1.0, 1.9, 2.5, 60));
					default -> {
						if (!skill(scene) && !foe(scene)) {
							throw new AssertionError("no scene " + scene);
						}
					}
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
		Film.settled(context, "castle", 3.5, t -> 1.0, t -> {
			double x = 0.75 * t / 3.5 + 0.25 * Film.out(t / 3.5);
			Vec3 eye = Film.way(x, c.add(front.scale(74)).add(side.scale(34)).add(0, 6, 0), c.add(front.scale(58)).add(side.scale(22)).add(0, 13, 0), c.add(front.scale(47)).add(side.scale(12)).add(0, 21, 0));
			return View.at(eye, c.add(0, 21 + 5 * x, 0), 2.0 - 2.0 * x, 66.0);
		}, t -> {});
	}

	private void caverns(String name, String biome, int which, double seconds) {
		String at = server.computeOnServer(s -> CavernsClientTest.viewpoint(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), biome, which));
		double[] p = Arrays.stream(at.split(" ")).mapToDouble(Double::parseDouble).toArray();
		Vec3 eye = new Vec3(p[0] + 0.5, p[1] + 0.5, p[2] + 0.5);
		Vec3 ahead = Vec3.directionFromRotation(0.0f, (float) p[3]);
		Vec3 side = ahead.yRot((float) Math.PI / 2.0f);
		go(ModDimensions.CRYSTAL_CAVERNS, eye, (float) p[3], 7);
		Film.settled(context, name, seconds, t -> 1.0, t -> {
			double x = t / seconds;
			Vec3 from = eye.add(ahead.scale(7.5 * x)).add(side.scale(2.0 - 1.5 * x)).add(0.0, 1.0 - 2.0 * x, 0.0);
			return View.at(from, from.add(ahead.scale(10.0)).add(side.scale(3.0 - 2.0 * x)).add(0.0, 0.6, 0.0), 5.0 - 7.0 * x, 74.0);
		}, t -> {});
	}

	/** Around the tower of the Forgotten Ruins, against the evening sun. */
	private void ruins() {
		GreatRuins.Site site = server.computeOnServer(s -> RuinsClientTest.sites(s).get(RuinType.TOWER));
		Vec3 c = site.centre().getBottomCenter();
		Vec3 sun = new Vec3(-1.0, 0.0, 0.0); // where it stands
		Vec3 side = new Vec3(0.0, 0.0, 1.0);
		go(ModDimensions.FORGOTTEN_RUINS, c.subtract(sun.scale(30.0)).add(0.0, 30.0, 0.0), 90.0f, 9);
		Film.settled(context, "ruins", 3.9, t -> 1.0, t -> {
			double x = t / 3.9;
			Vec3 eye = c.subtract(sun.scale(40.0 - 8.0 * x)).add(side.scale(-20.0 + 22.0 * x)).add(0.0, 13.0 + 6.0 * x, 0.0);
			return View.at(eye, c.add(0.0, 19.0, 0.0).add(side.scale(4.0 - 4.0 * x)), -2.0 + 3.0 * x, 62.0);
		}, t -> {});
	}

	private void dunes() {
		BlockPos at = server.computeOnServer(s -> RuinsClientTest.viewpoint(s.getLevel(ModDimensions.FORGOTTEN_RUINS), "buried_dunes", 0));
		Vec3 c = at.getCenter();
		go(ModDimensions.FORGOTTEN_RUINS, c.add(0.0, 20.0, 0.0), 90.0f, 9);
		Film.settled(context, "dunes", 3.8, t -> 1.0, t -> {
			double x = t / 3.8;
			Vec3 eye = c.add(16.0 - 26.0 * x, 5.0 + 4.0 * x, -5.0 + 5.0 * x);
			return View.at(eye, eye.add(-30.0, 0.5 + 2.5 * x, 7.0 - 5.0 * x), 3.0 - 4.0 * x, 70.0);
		}, t -> {});
	}

	/** The player goes towards the castle. */
	private void arrive() {
		AbyssSites.Site site = server.computeOnServer(s -> AbyssSites.around(s.getLevel(ModDimensions.ABYSSAL_KINGDOM), 0, 0).getFirst());
		Vec3 c = site.centre().getBottomCenter();
		Vec3 front = Vec3.atLowerCornerOf(site.facing().getUnitVec3i());
		Vec3 side = Vec3.atLowerCornerOf(site.facing().getClockWise().getUnitVec3i());
		float yaw = site.facing().getOpposite().toYRot();
		go(ModDimensions.ABYSSAL_KINGDOM, c.add(front.scale(48.0)).add(0.0, 40.0, 0.0), yaw, 8);
		dress("thunder_sword", "thunder", null);
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(ModDimensions.ABYSSAL_KINGDOM);
			// where the ground is flattest on the way to the gate, and before the camera
			Vec3 at = c;
			int y = 0;
			int best = Integer.MAX_VALUE;
			for (int far = 38; far <= 60; far++) {
				for (int aside = -8; aside <= 8; aside++) {
					int own = height(level, c.add(front.scale(far)).add(side.scale(aside)));
					int rough = Math.abs(aside) / 4;
					for (int f = -15; f <= 6; f++) {
						for (int a = -4; a <= 4; a++) {
							int other = height(level, c.add(front.scale(far + f)).add(side.scale(aside + a)));
							rough += Math.min(6, f > 0 ? Math.max(0, other - own) * 4 : Math.abs(other - own) * (a == 0 ? 6 : 1));
						}
					}
					if (rough < best) {
						best = rough;
						at = c.add(front.scale(far)).add(side.scale(aside));
						y = own;
					}
				}
			}
			System.out.println("[film] sets out at " + at + ", rough " + best);
			player(s).teleportTo(level, at.x, y, at.z, Set.of(), yaw, -4.0f, true);
		});
		server.runCommand("gamemode survival @p");
		server.runCommand("effect give @p minecraft:resistance infinite 4 true");
		context.waitTicks(30);
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(12);
		Film.shoot(context, "arrive", 3.4, t -> 0.8, t -> {
			double x = t / 3.4;
			Vec3 hero = Film.hero(context, t);
			return View.at(hero.add(front.scale(2.3 + 1.5 * x)).add(side.scale(0.9 - 0.5 * x)).add(0.0, 0.5 + 0.5 * x, 0.0), hero.subtract(front.scale(8.0)).add(0.0, 5.0 + x, 0.0), 1.5 - 1.5 * x, 72.0);
		}, t -> {});
		context.getInput().releaseKey(options -> options.keyUp);
	}

	private static int height(ServerLevel level, Vec3 at) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
	}

	// ---------------------------------------------------------------- key, altar and gate

	/** A key shines in the dark, and gets nearer. */
	private void glimmer() {
		Hall hall = last(10, DungeonTheme.GAOL);
		go(Dungeons.DUNGEON, hall.at(-6.0, 0.0, 6.0), hall.yaw(), 5);
		dark(hall, r -> true);
		Vec3 key = hall.at(0.0, 0.0, 1.5);
		server.runCommand(String.format(Locale.ROOT, "execute in delversrealm:dungeon run summon minecraft:item_display %.2f %.2f %.2f {item:{id:\"delversrealm:dungeon_key\",count:1},brightness:{sky:15,block:15},transformation:{left_rotation:[0f,0f,-0.3827f,0.9239f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1f,1f,1f]},teleport_duration:1,Tags:[\"key\"]}",
				key.x, key.y, key.z));
		server.runOnServer(s -> s.getLevel(Dungeons.DUNGEON).setBlockAndUpdate(BlockPos.containing(key), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 7)));
		context.waitTicks(40);
		IntConsumer turn = t -> server.runOnServer(s -> {
			for (var e : s.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(Display.ItemDisplay.class, new AABB(key, key).inflate(3.0))) {
				e.snapTo(key.x, key.y + 0.08 * Math.sin(t * 0.09), key.z, hall.yaw() + 150.0f + t * 2.2f, 0.0f);
			}
			double a = t * 0.7;
			s.getLevel(Dungeons.DUNGEON).sendParticles(new DustParticleOptions(0x7fd8ff, 0.35f), key.x + Math.cos(a) * 0.55, key.y - 0.6 + (t % 20) * 0.05, key.z + Math.sin(a) * 0.55, 0, 0.0, 0.05, 0.0, 1.0);
		});
		Film.settled(context, "glimmer", 4.9, t -> 1.0, t -> {
			double x = t / 4.9;
			return View.at(hall.at(-12.5 + 5.5 * x, 0.6 - 0.6 * x, 1.1 + 0.2 * x), key.add(0.0, 0.25, 0.0), 0.0, 40.0);
		}, turn);
		Film.shoot(context, "key", 5.0, t -> 1.0, t -> {
			double x = t / 5.0;
			double a = Math.toRadians(205.0 - 50.0 * x);
			double far = 2.5 - 0.7 * x;
			return View.at(hall.at(Math.cos(a) * far, Math.sin(a) * far, 1.2 + 0.25 * x), key, 3.0 - 6.0 * x, 46.0);
		}, turn);
	}

	/** Puts out what gives light there. */
	private void dark(Hall hall, java.util.function.Predicate<Vec3> where) {
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			AABB box = hall.room().inside(hall.origin()).inflate(4.0);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				if (level.getBlockState(pos).getLightEmission() > 0 && where.test(pos.getCenter())) {
					level.setBlock(pos, (level.getBlockState(pos).isSolidRender() ? Blocks.DEEPSLATE_TILES : Blocks.AIR).defaultBlockState(), 2);
				}
			}
		});
	}

	/** The key is put on the altar in the caverns, the gate opens, and the camera goes through. */
	private void altar() {
		BlockPos block = DungeonClientTest.findAltar(context, world, server);
		var altar = server.computeOnServer(s -> DungeonData.get(s).altars().get(0));
		BlockPos base = altar.base().orElseThrow();
		Direction facing = altar.facing();
		Vec3 front = Vec3.atLowerCornerOf(facing.getUnitVec3i());
		Vec3 right = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
		Vec3 c = base.getBottomCenter();
		Vec3 stone = block.getBottomCenter();
		go(ModDimensions.CRYSTAL_CAVERNS, stone.add(right.scale(1.6)).add(front.scale(0.5)), 0.0f, 6);
		dress(null, "thunder", null);
		server.runCommand("item replace entity @p hotbar.0 with delversrealm:dungeon_key");
		server.runCommand("gamemode adventure @p");
		server.runOnServer(s -> {
			Vec3 at = stone.add(right.scale(1.5)).add(front.scale(0.3));
			Vec3 way = stone.subtract(at);
			player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), at.x, at.y, at.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 28.0f, true);
		});
		Film.look(context, View.at(c.add(front.scale(4.0)).add(0.0, 2.0, 0.0), c, 0.0, 60.0));
		context.waitTicks(20);
		Film.shoot(context, "altar", 4.8, t -> 1.0, t -> {
			double x = Film.ease(t / 4.8);
			Vec3 eye = stone.add(right.scale(0.3 - 0.5 * x)).add(front.scale(2.4 - 0.3 * x)).add(0.0, 1.55 + 0.05 * x, 0.0);
			return View.at(eye, stone.add(right.scale(0.85 - 0.45 * x)).add(0.0, 1.35 - 0.2 * x, 0.0), 2.0 - 2.0 * x, 72.0 - 8.0 * x);
		}, t -> {
			if (t == 44) {
				context.runOnClient(client -> client.player.swing(InteractionHand.MAIN_HAND));
			} else if (t == 47) {
				server.runCommand("item replace entity @p hotbar.0 with minecraft:air");
				sound("weapon.soulfire_staff.mark", stone, 1.0, 0.8);
				server.runOnServer(s -> {
					ServerLevel level = s.getLevel(ModDimensions.CRYSTAL_CAVERNS);
					level.setBlockAndUpdate(block, level.getBlockState(block).setValue(DungeonAltarBlock.LIT, true));
					level.sendParticles(ParticleTypes.END_ROD, stone.x, stone.y + 1.1, stone.z, 14, 0.25, 0.1, 0.25, 0.08);
				});
			}
		});
		server.runCommand("gamemode spectator @p");
		server.runOnServer(s -> player(s).teleportTo(s.getLevel(ModDimensions.CRYSTAL_CAVERNS), c.x, c.y + 6.0, c.z, Set.of(), 0.0f, 0.0f, true));
		context.waitTicks(20);
		Vec3 gate = c.subtract(front.scale(2.0)).add(right.scale(0.5));
		Film.shoot(context, "gate", 4.4, t -> 1.0, t -> {
			double x = t < 2.0 ? 0.35 * t / 2.0 : 0.35 + 0.65 * Math.pow((t - 2.0) / 2.4, 2.2);
			return View.at(gate.add(front.scale(7.4 - 7.1 * x)).add(right.scale(1.4 * (1.0 - x))).add(0.0, 1.0 + 0.5 * x, 0.0), gate.subtract(front.scale(3.0)).add(0.0, 1.6, 0.0), -2.0 + 2.0 * x, 66.0 + 14.0 * x * x);
		}, t -> {
			if (t == 5) {
				sound("weapon.soulfire_staff.heal", gate, 1.0, 0.7);
				server.runOnServer(s -> {
					ServerLevel level = s.getLevel(ModDimensions.CRYSTAL_CAVERNS);
					open(level, base, facing);
					level.sendParticles(ParticleTypes.END_ROD, gate.x, gate.y + 1.5, gate.z, 45, 0.6, 1.0, 0.2, 0.16);
				});
			}
		});
	}

	private static void open(ServerLevel level, BlockPos base, Direction facing) {
		try {
			var open = DungeonAltars.class.getDeclaredMethod("setOpen", ServerLevel.class, BlockPos.class, Direction.class, boolean.class);
			open.setAccessible(true);
			open.invoke(null, level, base, facing, true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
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
		DungeonLayout plan = plan(theme, 700);
		return hall(place, plan, plan.last());
	}

	private static DungeonLayout plan(DungeonTheme theme, long seed) {
		switch (theme) {
			case ABYSS:
				return DungeonLayout.castle(seed);
			case CLOCKTOWER, TOMB, MIST:
				return DungeonLayout.forgotten(seed, theme);
			case GAOL, CATHEDRAL, PALACE:
				return DungeonLayout.deep(seed, theme);
			default:
				while (DungeonLayout.generate(seed).theme != theme) {
					seed++;
				}
				return DungeonLayout.generate(seed);
		}
	}

	private void summon(String what, Vec3 at, double yaw, String more) {
		server.runCommand(String.format(Locale.ROOT, "execute in delversrealm:dungeon run summon delversrealm:%s %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Rotation:[%.1ff,0f]%s}",
				what, at.x, at.y, at.z, yaw, more));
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
		double most = blade.angle(now + wait);
		long begins = context.computeOnClient(client -> client.level.getGameTime());
		Vec3 right = along.yRot((float) -Math.PI / 2.0f);
		Film.shoot(context, "pendulum", 1.6, t -> 1.2, t -> {
			double x = t / 1.6;
			double swung = blade.angle(begins + (long) (t * 1.2 * 20.0)) / most;
			Vec3 eye = low.subtract(along.scale(3.3 - 1.3 * x)).add(aside.scale(0.6 - 0.4 * x)).add(0.0, -0.3, 0.0);
			return View.at(eye, low.add(right.scale(1.5 * swung)).add(along.scale(1.0)).add(0.0, 0.9, 0.0), 6.0 * swung, 74.0).shaken(t, 0.08);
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

	// ---------------------------------------------------------------- over the chasms

	/** A work of a course to look at, from one of its sides, beginning at such a time. */
	private record Sight(DungeonLayout plan, Room room, CourseWork work, int side, int time, double score) {}

	private static final int ALL = CourseWork.ALL_CYCLES;

	/** From where one sees best what such a work does, x going from 0 to 1; both in blocks from the middle of the room. */
	private static Vec3[] sight(Course course, CourseWork w, int side, double x) {
		Vec3 way = Vec3.atLowerCornerOf(w.facing().getUnitVec3i());
		Vec3 right = way.yRot((float) -Math.PI / 2.0f).scale(side);
		return switch (w.kind()) {
			case RAM, SPEARS -> new Vec3[] {
					w.place().add(way.scale(w.length() + 1.6 - 0.4 * x)).add(right.scale(2.6 - 0.7 * x)).add(0.0, 0.7 + 0.5 * x, 0.0), w.place().add(way.scale(w.length() * 0.45)).add(0.0, 1.0, 0.0)};
			case PENDULUM -> { // across the way it swings, so that it goes from one side of the picture to the other
				Vec3 through = Vec3.directionFromRotation(0.0f, (float) w.yaw()).scale(side);
				Vec3 low = w.place().subtract(0.0, w.length(), 0.0);
				yield new Vec3[] {low.subtract(through.scale(4.4 - 2.2 * x)).add(0.0, 0.5 - 0.3 * x, 0.0), low.add(through.scale(3.0)).add(0.0, 0.6, 0.0)};
			}
			case BOULDER -> {
				Vec3 end = w.place().add(way.scale(w.length() / 2.0));
				yield new Vec3[] {end.add(way.scale(2.4 - 0.5 * x)).add(right.scale(0.9)).add(0.0, 0.7 + 0.5 * x, 0.0), end.subtract(way.scale(w.length() * 0.6)).add(0.0, 2.2 - 1.2 * x, 0.0)};
			}
			case BRIDGE -> {
				Stone stone = course.way().get(w.at());
				Vec3 middle = new Vec3(stone.middleX(), stone.y(), stone.middleZ());
				double half = Math.max(stone.wx(), stone.wz()) / 2.0;
				yield new Vec3[] {middle.subtract(way.scale(half + 2.0 - 3.0 * x)).add(right.scale(1.5 - 0.7 * x)).add(0.0, 2.1 - 0.3 * x, 0.0), middle.add(way.scale(half * 0.5 + 2.0 * x))};
			}
			default -> { // over the stones that come and go
				List<Vec3> all = course.works.stream().filter(o -> o.kind() == w.kind()).map(o -> course.way().get(o.at())).map(o -> new Vec3(o.middleX(), o.y(), o.middleZ())).toList();
				Vec3 middle = all.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0 / all.size());
				double a = Math.toRadians(w.at() * 40.0 + side * (20.0 - 26.0 * x));
				Stone own = course.way().get(w.at());
				middle = middle.lerp(new Vec3(own.middleX(), own.y(), own.middleZ()), 0.6);
				yield new Vec3[] {middle.add(Math.cos(a) * (5.2 - 1.0 * x), 2.3 - 0.7 * x, Math.sin(a) * (5.2 - 1.0 * x)), middle.add(0.0, -0.3, 0.0)};
			}
		};
	}

	/** What happens around a time, for the pictures from there: how well it fits, less than 0 if not at all. */
	private static double shows(Course course, CourseWork w, int time, int beat, int ticks) {
		return switch (w.kind()) {
			case RAM, SPEARS, BOULDER -> w.starts(time + beat) ? 1.0 : -1.0;
			case PENDULUM -> Math.signum(w.angle(time + beat)) != Math.signum(w.angle(time + beat - 1)) ? 1.0 : -1.0;
			case BRIDGE -> w.phase(0, time + beat) == CourseWork.SOLID && w.phase(0, time + beat - 1) == CourseWork.GONE ? 1.0 : -1.0;
			default -> {
				double changes = 0.0;
				for (CourseWork o : course.works) {
					for (int t = 2; o.kind() == Kind.BLINK && t < ticks - 4; t++) {
						changes += o.phase(0, time + t) != CourseWork.FADING && o.phase(0, time + t) != o.phase(0, time + t - 1) ? Math.abs(t - beat) < 2 ? 1.5 : 1.0 : 0.0;
					}
				}
				yield changes;
			}
		};
	}

	/** Lets one of the works that make a course hard run, with nobody there; what it does is seen at that second. */
	private void device(String name, DungeonTheme theme, Kind kind, double beat, double seconds, double fov) {
		Sight best = null;
		for (long seed = 1; seed <= 30; seed++) {
			DungeonLayout plan = DungeonLayout.forgotten(seed, theme);
			for (Room room : plan.rooms) {
				if (room.type() != Type.COURSE) {
					continue;
				}
				Course course = Course.of(plan, room);
				List<AABB> things = new ArrayList<>(course.works.stream().filter(CourseWork::hasPillar).map(CourseWork::pillar).toList());
				course.way().forEach(s -> things.add(new AABB(s.x(), s.y() - 9, s.z(), s.x() + s.wx(), s.y(), s.z() + s.wz())));
				for (CourseWork w : course.works) {
					for (int side = -1; side <= 1 && w.kind() == kind; side += 2) {
						double score = 0.0;
						for (int i = 0; i <= 5; i++) {
							Vec3[] sight = sight(course, w, side, i / 5.0);
							Vec3 eye = sight[0];
							Vec3 look = sight[1].subtract(eye).normalize();
							boolean bad = Math.max(Math.abs(eye.x - 0.5), Math.abs(eye.z - 0.5)) > 10.2 || things.stream().anyMatch(box -> box.inflate(0.5).contains(eye));
							if (kind == Kind.PENDULUM || kind == Kind.BRIDGE) { // others may stand behind it, but not before it
								Vec3 to = kind == Kind.PENDULUM ? w.place().subtract(0.0, w.length() - 0.4, 0.0) : sight[1].add(0.0, 0.6, 0.0);
								bad |= things.stream().anyMatch(box -> box.clip(eye, to).isPresent());
							} else if (kind != Kind.BLINK) {
								AABB own = w.hasPillar() ? w.pillar() : null;
								bad |= things.stream().anyMatch(box -> box != own && !box.equals(own) && box.clip(eye, sight[1].add(0.0, 0.5, 0.0)).isPresent());
							}
							score -= bad ? 5.0 : 0.0;
							for (CourseWork o : course.works) { // more of what moves in the same picture
								Vec3 to = o.place().subtract(eye).subtract(0.0, o.kind() == Kind.PENDULUM ? o.length() : 0.0, 0.0);
								score += o != w && o.moves() && to.length() < 14.0 && to.normalize().dot(look) > 0.82 ? 0.25 : 0.0;
							}
						}
						for (int time = 0; time < ALL; time++) {
							double shows = shows(course, w, time, (int) Math.round(beat * 20.0), (int) (seconds * 20.0));
							if (shows >= 0.0 && (best == null || score + shows > best.score)) {
								best = new Sight(plan, room, w, side, time, score + shows);
							}
						}
					}
				}
			}
		}
		Sight seen = best;
		Course course = Course.of(seen.plan, seen.room);
		System.out.println("[film] " + name + ": seed " + seen.plan.seed + ", room " + seen.room.index() + ", at " + seen.time + ", score " + seen.score + ", " + course.works.stream().map(w -> w.kind() + "@" + w.at()).toList());
		Object dungeon = dungeon(9000 + Math.floorMod(name.hashCode(), 500), seen.plan.seed, theme);
		BlockPos origin = ((DungeonData.Dungeon) dungeon).origin();
		server.runOnServer(s -> DungeonBuilder.build(s.getLevel(Dungeons.DUNGEON), seen.plan, origin, seen.room));
		Vec3 corner = Vec3.atLowerCornerOf(origin.offset(seen.room.floor()));
		DoubleFunction<View> camera = t -> {
			Vec3[] sight = sight(course, seen.work, seen.side, t / seconds);
			return View.at(sight[0].add(corner), sight[1].add(corner), seen.side * (3.0 - 4.0 * t / seconds), fov).shaken(t, kind == Kind.BOULDER ? 0.1 + 0.25 * t : 0.08);
		};
		go(Dungeons.DUNGEON, camera.apply(0.0).eye(), 0.0f, 5);
		IntConsumer works = t -> server.runOnServer(s -> tick(s.getLevel(Dungeons.DUNGEON), dungeon, seen.room));
		Film.look(context, camera.apply(0.0));
		for (int i = 0; i < 60 || context.computeOnClient(client -> Math.floorMod(client.level.getGameTime(), (long) ALL)) != seen.time; i++) {
			works.accept(0);
			context.waitTick();
			if (i > 400) {
				throw new AssertionError("the time never comes");
			}
		}
		Film.shoot(context, name, seconds, t -> 1.0, camera, works);
	}

	/** A dungeon that nobody has opened, so that its works can run: all its rooms are won. */
	private static Object dungeon(int id, long seed, DungeonTheme theme) {
		try {
			var make = Arrays.stream(DungeonData.Dungeon.class.getDeclaredConstructors()).filter(c -> c.getParameterCount() == 16).findFirst().orElseThrow();
			make.setAccessible(true);
			return make.newInstance(id, seed, DungeonLayout.VERSION, BlockPos.ZERO, Direction.NORTH, DungeonData.Phase.OPEN, 0, java.util.Collections.nCopies(20, 2), List.of(), 0L, false, false, java.util.Optional.of(theme.id), false, false, 0);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void tick(ServerLevel level, Object dungeon, Room room) {
		try {
			var tick = Class.forName("com.delversrealm.dungeon.CourseWorks").getDeclaredMethod("tick", ServerLevel.class, DungeonData.Dungeon.class, Room.class, boolean.class);
			tick.setAccessible(true);
			tick.invoke(null, level, dungeon, room, true);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** Gives the player a weapon and a whole set, with the power of sun or abyss in both if wanted. */
	private void dress(String weapon, String set, String power) {
		String more = power == null ? "" : "[delversrealm:" + power + "={}]";
		server.runCommand("clear @p");
		if (weapon != null) {
			server.runCommand("item replace entity @p hotbar.0 with delversrealm:" + weapon + more);
		}
		for (String[] piece : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
			server.runCommand("item replace entity @p armor." + piece[0] + " with delversrealm:" + set + "_" + piece[1] + more);
		}
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
	}

	private Hall fight(int place, DungeonTheme theme, String weapon, String set, String[] foes, double from, double to) {
		return fight(place, theme, weapon, set, null, foes, from, to, 3.6);
	}

	/** The player in armour in the middle, and monsters all around. */
	private Hall fight(int place, DungeonTheme theme, String weapon, String set, String power, String[] foes, double from, double to, double away) {
		Hall hall = last(place, theme);
		server.runCommand("gamemode creative @p");
		go(Dungeons.DUNGEON, hall.at(0.0, 0.0, 0.0), hall.yaw(), 5);
		dress(weapon, set, power);
		for (int i = 0; i < foes.length; i++) {
			double around = Math.toRadians(from + (to - from) * i / Math.max(1, foes.length - 1));
			double far = away + i % 2 * 0.9;
			Vec3 at = hall.at(Math.cos(around) * far, Math.sin(around) * far, 0.0);
			Vec3 back = hall.middle().subtract(at);
			summon(foes[i], at, Math.toDegrees(Math.atan2(-back.x, back.z)), ",Silent:1b");
		}
		context.waitTicks(30);
		return hall;
	}

	/** From one place around somebody to another: degrees from the way onward, blocks away, blocks up; and how high it looks. */
	private record Orbit(double fromAngle, double toAngle, double fromFar, double toFar, double fromUp, double toUp, double look, double fov) {
		View at(Hall hall, Vec3 around, double x) {
			double a = Math.toRadians(fromAngle + (toAngle - fromAngle) * x);
			double far = fromFar + (toFar - fromFar) * x;
			Vec3 eye = around.add(hall.in().scale(Math.cos(a) * far)).add(hall.right().scale(Math.sin(a) * far)).add(0.0, fromUp + (toUp - fromUp) * x, 0.0);
			return View.at(eye, around.add(0.0, look, 0.0), 4.0 - 6.0 * x, fov);
		}
	}

	/** One technique for one beat: what is pressed, how long it is held, and how many ticks go by before the camera runs. */
	private boolean skill(String name) {
		return switch (name) {
			case "whip" -> skill(name, "verdant_whip", "verdant_king", DungeonTheme.RUINS, GLFW.GLFW_KEY_R, 0, 5, new Orbit(28, 48, 3.6, 3.0, 0.5, 0.9, 1.2, 66), "ruin_soldier", "moss_sentinel", "ruin_soldier");
			case "hammer" -> skill(name, "prism_hammer", "prism", DungeonTheme.CRYSTAL, USE, 34, 33, new Orbit(104, 84, 5.0, 4.6, 0.7, 1.1, 1.0, 68), "crystal_soldier", "crystal_soldier", "crystal_archer");
			case "bow" -> skill(name, "mist_longbow", "mist", DungeonTheme.MIST, GLFW.GLFW_KEY_R, 0, 9, new Orbit(200, 170, 2.9, 3.6, 0.5, 1.4, 1.9, 70), "mist_stalker", "lamp_archer", "mist_stalker");
			case "scythe" -> skill(name, "umbral_scythe", "umbral", DungeonTheme.BLOOD, GLFW.GLFW_KEY_Z, 60, 20, new Orbit(24, -10, 3.7, 3.3, 0.7, 1.2, 1.1, 64), "blood_soldier", "blood_archer", "blood_soldier");
			case "axe" -> skill(name, "withered_king_axe", "withered_king", DungeonTheme.CATHEDRAL, USE, 60, 16, new Orbit(-100, -72, 4.4, 3.6, 0.5, 0.9, 1.15, 64), "glass_templar", "prism_cantor", "glass_templar");
			case "twin" -> skill(name, "sand_king_twinblades", "sand_king", DungeonTheme.TOMB, GLFW.GLFW_KEY_R, 0, 8, new Orbit(35, 60, 3.4, 2.7, 0.8, 1.0, 1.2, 60), "tomb_blade", "spear_warden", "tomb_blade");
			case "staff" -> skill(name, "soulfire_staff", "soulfire", DungeonTheme.ABYSS, GLFW.GLFW_KEY_B, 0, 14, new Orbit(-140, -110, 4.6, 5.6, 0.7, 1.6, 1.0, 66), "abyss_soldier", "abyss_knight", "abyss_soldier");
			case "trident" -> skill(name, "poseidon_trident", "sea_king", DungeonTheme.OCEAN, USE, 0, 3, new Orbit(195, 170, 3.2, 3.8, 0.8, 1.4, 1.5, 70), "ocean_soldier", "ocean_golem", "ocean_soldier");
			default -> false;
		};
	}

	private static final int USE = -1;

	private void press(int key, boolean down) {
		if (key == USE && down) {
			context.getInput().holdKey(options -> options.keyUse);
		} else if (key == USE) {
			context.getInput().releaseKey(options -> options.keyUse);
		} else if (down) {
			context.getInput().holdKey(key);
		} else {
			context.getInput().releaseKey(key);
		}
	}

	private boolean skill(String name, String weapon, String set, DungeonTheme theme, int key, int held, int before, Orbit orbit, String... foes) {
		String[] both = new String[] {foes[0], foes[1], foes[2], foes[0], foes[1]};
		Hall hall = fight(20 + name.hashCode() % 7, theme, weapon, set, null, both, -48.0, 48.0, 4.2);
		Film.look(context, orbit.at(hall, hall.middle(), 0.0));
		press(key, true);
		if (held == 0) {
			context.waitTick();
			press(key, false);
		}
		int gone = held == 0 ? 1 : 0;
		context.waitTicks(Math.max(1, before - gone));
		Film.shoot(context, name, 1.3, t -> 1.0, t -> orbit.at(hall, Film.hero(context, t).lerp(hall.middle(), 0.4), t / 1.6).shaken(t, 0.12), t -> {
			if (held > 0 && t == held - before) {
				press(key, false);
			}
		});
		if (held > 0) {
			press(key, false);
		}
		context.waitTicks(3);
		return true;
	}

	/** One blow of a monster for one beat, towards the camera. */
	private boolean foe(String name) {
		return switch (name) {
			case "beast" -> foe(name, "ember_siege_beast", "gore", DungeonTheme.EMBER, 3, new Orbit(172, 184, 7.4, 6.2, 0.6, 0.9, 1.9, 66), "ember_soldier");
			case "executioner" -> foe(name, "jackal_executioner", "chop", DungeonTheme.TOMB, 4, new Orbit(195, 180, 4.4, 3.4, 0.5, 0.6, 1.9, 62), "tomb_blade");
			case "antler" -> foe(name, "antler_keeper", "smash", DungeonTheme.MIST, 4, new Orbit(165, 180, 5.0, 4.0, 0.5, 0.7, 1.8, 62), "mist_dancer");
			case "brute" -> foe(name, "piston_brute", "brace", DungeonTheme.CLOCKTOWER, 8, new Orbit(204, 192, 4.2, 3.4, 0.5, 0.7, 1.4, 64), "gear_footman");
			case "marchioness" -> foe(name, "mirror_marchioness", "cut", DungeonTheme.PALACE, 4, new Orbit(196, 180, 4.4, 3.5, 0.4, 0.6, 1.8, 64), "masked_duelist");
			case "canon" -> foe(name, "censer_canon", "cut", DungeonTheme.CATHEDRAL, 4, new Orbit(164, 180, 4.4, 3.5, 0.4, 0.6, 1.8, 64), "glass_templar");
			case "brawn" -> foe(name, "gaol_brute", "brace", DungeonTheme.GAOL, 14, new Orbit(196, 182, 4.4, 3.5, 0.4, 0.6, 1.5, 64), "gaol_warder");
			case "captain" -> foe(name, "gaol_captain", "cut", DungeonTheme.GAOL, 4, new Orbit(162, 178, 3.9, 3.1, 0.4, 0.5, 1.7, 64), "gaol_warder");
			case "colossus" -> foe(name, "rose_colossus", "brace", DungeonTheme.CATHEDRAL, 14, new Orbit(196, 182, 4.2, 3.4, 0.4, 0.6, 1.6, 64), "glass_templar");
			case "chandelier" -> foe(name, "fallen_chandelier", "brace", DungeonTheme.PALACE, 14, new Orbit(168, 180, 4.6, 3.6, 0.5, 0.7, 1.6, 64), "masked_duelist");
			case "duelist" -> foe(name, "masked_duelist", "attack", DungeonTheme.PALACE, 4, new Orbit(158, 176, 3.4, 2.6, 0.7, 0.9, 1.4, 62), "silhouette_archer");
			case "guard" -> foe(name, "abyss_royal_guard", "slash", DungeonTheme.ABYSS, 3, new Orbit(192, 180, 5.4, 4.4, 0.5, 0.7, 1.9, 62), "abyss_soldier");
			default -> false;
		};
	}

	private boolean foe(String name, String what, String does, DungeonTheme theme, int before, Orbit orbit, String behind) {
		Hall hall = last(30 + Math.floorMod(name.hashCode(), 17), theme);
		go(Dungeons.DUNGEON, hall.at(-9.0, 0.0, 5.0), hall.yaw(), 5);
		float back = hall.yaw() + 180.0f;
		summon(what, hall.at(0.0, 0.0, 0.0), back, "");
		for (int i = 0; i < 4; i++) {
			summon(behind, hall.at(3.2 + i % 2, -4.2 + 2.8 * i, 0.0), back + 8.0f * (i - 1.5f), ",Silent:1b");
		}
		Film.look(context, orbit.at(hall, hall.middle(), 0.0));
		context.waitTicks(20);
		act(hall, does, what);
		context.waitTicks(before);
		Film.shoot(context, name, name.equals("guard") ? 1.6 : 1.3, t -> 1.0, t -> orbit.at(hall, hall.middle(), t / 1.6).shaken(t, 0.12), t -> {});
		return true;
	}

	/** Lets those of a kind do something, by the name of the method. */
	private void act(Hall hall, String does, String who) {
		server.runOnServer(s -> {
			for (DungeonMonster m : s.getLevel(Dungeons.DUNGEON).getEntitiesOfClass(DungeonMonster.class, new AABB(hall.middle(), hall.middle()).inflate(40.0))) {
				if (BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath().equals(who)) {
					try {
						m.getClass().getMethod(does).invoke(m);
					} catch (ReflectiveOperationException e) {
						throw new AssertionError(who + " cannot " + does, e);
					}
				}
			}
		});
	}

	/** Along the middle of the last hall of a dungeon. */
	private void through(String name) {
		Hall hall = last(50 + Math.floorMod(name.hashCode(), 13), DungeonTheme.valueOf(name.toUpperCase(Locale.ROOT)));
		go(Dungeons.DUNGEON, hall.at(-6.0, 0.0, 5.0), hall.yaw(), 5);
		Film.settled(context, name, 1.8, t -> 1.0, t -> {
			double x = t / 1.8;
			Vec3 eye = hall.at(-11.0 + 7.5 * x, 2.2 - 2.6 * x, 1.3 + 1.6 * x);
			return View.at(eye, hall.at(8.0, -1.0 + 1.0 * x, 4.6 - 0.4 * x), 5.0 - 7.0 * x, 78.0);
		}, t -> {});
	}

	/** Through a corridor whose floor breathes fire. */
	private void flames() {
		Hall hall = last(64, DungeonTheme.EMBER);
		go(Dungeons.DUNGEON, hall.at(-9.0, 0.0, 5.0), hall.yaw(), 5);
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			for (int row = -1; row < 4; row++) {
				for (int side = -5; side <= 5; side++) {
					level.setBlock(BlockPos.containing(hall.at(-4.0 + row * 3.0, side, 0.0)).below(), ModBlocks.FLAME_VENT.defaultBlockState(), 2);
				}
			}
		});
		context.waitTicks(10);
		Film.settled(context, "flames", 1.8, t -> 1.0, t -> {
			double x = t / 1.8;
			return View.at(hall.at(-11.0 + 7.0 * x, 0.9 - 1.4 * x, 0.9 + 0.3 * x), hall.at(6.0, 0.0, 2.0), -4.0 + 6.0 * x, 74.0).shaken(t, 0.12);
		}, t -> {
			server.runOnServer(s -> {
				ServerLevel level = s.getLevel(Dungeons.DUNGEON);
				int row = t / 5;
				if (t % 5 == 0 && row < 5) {
					for (int side = -5; side <= 5; side++) {
						BlockPos pos = BlockPos.containing(hall.at(8.0 - row * 3.0, side, 0.0)).below();
						level.setBlock(pos, ModBlocks.FLAME_VENT.defaultBlockState().setValue(DungeonTrapBlock.PHASE, 2), 2);
					}
				}
				for (int r = 0; r <= Math.min(row, 4); r++) {
					for (int side = -5; side <= 5; side++) {
						Vec3 at = hall.at(8.0 - r * 3.0, side, 0.1);
						if ((t + side) % 2 == 0) {
							level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 0, 0.0, 0.3, 0.0, 1.0);
						}
					}
				}
			});
		});
	}

	/** Past the faces of the soldiers of the abyss. */
	private void ranks() {
		Hall hall = last(65, DungeonTheme.ABYSS);
		go(Dungeons.DUNGEON, hall.at(-9.0, 0.0, 6.0), hall.yaw(), 5);
		String[] who = {"abyss_soldier", "soulfire_archer", "abyss_knight", "abyss_soldier", "abyss_soldier"};
		for (int row = 0; row < 3; row++) {
			for (int i = 0; i < 7; i++) {
				summon(who[(i + row * 2) % 5], hall.at(1.0 + 2.2 * row, -6.0 + 2.0 * i, 0.0), hall.yaw() + 180.0f, ",Silent:1b");
			}
		}
		Film.look(context, View.at(hall.at(-3.0, 0.0, 1.6), hall.at(2.0, 0.0, 1.4), 0.0, 60.0));
		context.waitTicks(20);
		Film.shoot(context, "ranks", 1.8, t -> 1.0, t -> {
			double x = t / 1.8;
			return View.at(hall.at(-1.5, -5.5 + 7.0 * x, 1.0 + 0.2 * x), hall.at(1.6, -2.4 + 6.0 * x, 1.55), 4.0 - 4.0 * x, 56.0);
		}, t -> {});
	}

	/** The player before them all, and draws the bow of a breath: the blade is lifted. */
	private void draw() {
		Hall hall = fight(66, DungeonTheme.ABYSS, "thunder_sword", "thunder", null, new String[] {"abyss_soldier", "abyss_knight", "abyss_soldier", "abyss_royal_guard", "abyss_soldier", "abyss_knight", "abyss_soldier"}, -42.0, 42.0, 6.5);
		Film.look(context, View.at(hall.at(-3.0, 0.6, 0.4), hall.at(3.0, 0.0, 1.7), 0.0, 60.0));
		Film.shoot(context, "draw", 1.8, t -> 1.0, t -> {
			double x = Film.out(t / 1.8);
			return View.at(hall.at(-1.7 - 1.2 * x, 1.5 - 0.5 * x, 0.25 + 0.5 * x), hall.at(3.0, -0.4, 1.9 - 0.3 * x), -5.0 + 5.0 * x, 62.0);
		}, t -> {});
	}

	// ---------------------------------------------------------------- the quiet and the masters

	/** One lamp after the other goes out, and then something looks back. */
	private void lights() {
		Hall hall = last(67, DungeonTheme.PALACE);
		go(Dungeons.DUNGEON, hall.at(-10.0, 0.0, 6.0), hall.yaw(), 5);
		Film.look(context, View.at(hall.at(-9.0, 0.0, 1.7), hall.at(6.0, 0.0, 2.2), 0.0, 60.0));
		Film.shoot(context, "lights", 4.6, t -> 1.0, t -> {
			double x = t / 4.6;
			return View.at(hall.at(-9.5 + 2.6 * x, 0.0, 1.7), hall.at(6.0, 0.0, 2.6), 0.0, 62.0 - 8.0 * x);
		}, t -> {
			if (t % 9 == 1 && t < 56) {
				double from = 13.0 - t / 9 * 4.5;
				dark(hall, at -> at.subtract(hall.middle()).dot(hall.in()) > from);
				sound(t == 1 ? "monster.light_eater.snuff.tell" : "boss_floor.souls", hall.middle(), 1.0, 0.8 - 0.03 * t / 9);
			}
			if (t == 50) {
				sound("monster.light_eater.appear.tell", hall.middle(), 1.0, 0.8);
				summon("light_eater", hall.at(5.0, 0.0, 0.0), hall.yaw() + 180.0f, "");
			}
		});
	}

	private void sound(String what, Vec3 at, double loud, double high) {
		server.runCommand(String.format(Locale.ROOT, "execute at @p run playsound delversrealm:%s block @a %.1f %.1f %.1f %.2f %.2f", what, at.x, at.y, at.z, loud, high));
	}

	private void appear(Hall hall, String what) {
		server.runOnServer(s -> {
			ServerLevel level = s.getLevel(Dungeons.DUNGEON);
			Boss boss = (Boss) BuiltInRegistries.ENTITY_TYPE.getValue(DelversRealm.id(what)).create(level, EntitySpawnReason.COMMAND);
			Vec3 at = hall.middle();
			boss.snapTo(at.x, at.y, at.z, hall.yaw() + 180.0f, 0.0f);
			boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), EntitySpawnReason.COMMAND, null);
			boss.setPersistenceRequired();
			boss.setNoAi(true);
			level.addFreshEntity(boss);
		});
	}

	/** The king of the mossy ruins comes: his sword at 61.20, his eyes at 63.29, his cry at 64.38, his blow at 65.36, and one towards us at 69.29. */
	private void knight() {
		Hall hall = last(68, DungeonTheme.RUINS);
		go(Dungeons.DUNGEON, hall.at(-10.0, 0.0, 6.0), hall.yaw(), 5);
		Film.look(context, View.at(hall.at(-8.0, 0.0, 1.2), hall.at(0.0, 0.0, 2.6), 0.0, 60.0));
		appear(hall, "ruin_knight_lord");
		context.waitTicks(10);
		Film.shoot(context, "knight", 8.4, Film.through(0.0, 0.0, 0.25, 5.0, 2.34, 39.0, 3.43, 50.0, 4.41, 70.0, 6.4, 96.0, 8.4, 128.0), t -> {
			Vec3 eye = Film.way(t / 8.4, hall.at(-7.9, 2.8, 0.6), hall.at(-7.4, 2.2, 0.7), hall.at(-6.8, 1.0, 0.8), hall.at(-6.5, -0.6, 0.7), hall.at(-7.4, -1.8, 0.7), hall.at(-7.6, -1.2, 0.8), hall.at(-6.8, 0.0, 0.9));
			double blow = t < 4.41 ? Math.exp(-Math.max(0.0, t - 0.25) * 2.2) * (t > 0.25 ? 0.7 : 0.0) : 1.1 * Math.exp(-(t - 4.41) * 1.9);
			return View.at(eye, hall.at(0.0, 0.0, 1.7 + 1.0 * Film.ease((t - 1.0) / 1.6)), 2.0 * Math.cos(t * 0.6), 62.0).shaken(t, 0.05 + blow);
		}, t -> {
			if (t == 104) {
				act(hall, "sweep", "ruin_knight_lord");
			}
		});
	}

	/** In the dark something glows and climbs out of the fire; its crown catches fire at 4.55 and lights the hall. */
	private void forge() {
		Hall hall = last(72, DungeonTheme.EMBER);
		go(Dungeons.DUNGEON, hall.at(-10.0, 0.0, 6.0), hall.yaw(), 5);
		dark(hall, at -> true);
		Film.look(context, View.at(hall.at(-8.0, 0.0, 1.2), hall.at(0.0, 0.0, 2.6), 0.0, 60.0));
		appear(hall, "ember_forge_master");
		context.waitTicks(3);
		Film.shoot(context, "forge", 7.2, Film.through(0.0, 0.0, 4.55, 46.0, 5.8, 66.0, 7.2, 92.0), t -> {
			double x = Film.ease(t / 4.5);
			double y = Film.out((t - 4.55) / 2.4);
			double blow = t < 4.55 ? 0.04 + 0.03 * t : 1.4 * Math.exp(-(t - 4.55) * 1.5) + 0.06;
			return View.at(hall.at(-5.0 - 0.6 * x - 0.8 * y, 2.0 + 2.2 * x - 0.6 * y, 0.35 + 1.7 * x + 0.2 * y), hall.at(0.0, 0.0, 0.9 + 1.9 * x + 0.3 * y), -3.0 + 4.0 * x, 52.0 + 8.0 * y).shaken(t, blow);
		}, t -> {
			if (t == 14 || t == 44) { // a little of him is seen before, and all of him when the crown burns
				int bright = t == 14 ? 4 : 15;
				server.runOnServer(s -> {
					ServerLevel level = s.getLevel(Dungeons.DUNGEON);
					for (double[] at : new double[][] {{0.0, 0.0, 7.0}, {-3.5, 3.5, 2.0}, {-3.5, -3.5, 2.0}, {-3.0, 0.0, 5.0}, {4.0, 6.0, 4.0}, {4.0, -6.0, 4.0}, {7.0, 0.0, 3.0}}) {
						level.setBlockAndUpdate(BlockPos.containing(hall.at(at[0], at[1], at[2])), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright));
					}
				});
			}
		});
	}

	/**
	 * A few beats of how a master appears.
	 *
	 * @param from  how many ticks of that go by before
	 * @param marks the pace, as for {@link Film#through}
	 * @param hit   when it strikes
	 */
	private void master(String name, String who, DungeonTheme theme, int from, double seconds, double[] marks, double hit, Orbit orbit) {
		Hall hall = last(73 + Math.floorMod(name.hashCode(), 11), theme);
		go(Dungeons.DUNGEON, hall.at(-10.0, 0.0, 6.0), hall.yaw(), 5);
		Film.look(context, orbit.at(hall, hall.middle(), 0.0));
		context.waitTicks(20);
		appear(hall, who);
		context.waitTicks(from);
		Film.shoot(context, name, seconds, Film.through(marks), t -> orbit.at(hall, hall.middle(), Film.ease(t / seconds * 0.8 + 0.1)).shaken(t, t < hit ? 0.06 : 0.05 + 1.2 * Math.exp(-(t - hit) * 2.2)), t -> {});
	}

	/** The gaoler king is gone; then the wall breaks at 72.25, and he looks in. */
	private void giant() {
		GaolerClientTest.meet(context, server);
		for (int i = 0; server.computeOnServer(s -> GaolerClientTest.king(s).isAppearing()); i++) {
			context.waitTick();
		}
		dress("sun_greatsword", "sun_iron", null);
		server.runOnServer(s -> {
			GaolerClientTest.well(s);
			GaolerClientTest.strike(s, GaolerClientTest.king(s), 100_000.0f);
		});
		GaolerClientTest.stand(context, server, -3.6, 1.1, 12.0, 0.0, 4.0);
		context.runOnClient(client -> client.options.renderDistance().set(5));
		for (int i = 0; i < 200 && !server.computeOnServer(s -> GaolerClientTest.king(s).isGrown()); i++) {
			context.waitTick();
		}
		GaolerClientTest.stand(context, server, -3.6, 1.1, 12.0, 0.0, 4.0);
		var walls = server.computeOnServer(GaolerClientTest::breach);
		Direction f = walls.forward();
		context.waitTicks(13); // until the smoke of its fall is gone
		Film.shoot(context, "giant", 7.6, Film.through(0.0, 0.0, 2.99, 40.0, 4.64, 67.0, 5.6, 83.0, 7.6, 113.0), t -> {
			double x = Film.ease(t / 3.1);
			double y = Film.ease((t - 3.6) / 4.0);
			double blow = t < 2.99 ? 0.05 + 0.1 * t : t < 5.5 ? 1.3 * Math.exp(-(t - 2.99) * 1.7) + 0.06 : 0.9 * Math.exp(-(t - 5.5) * 0.9) + 0.06;
			return View.at(walls.at(f, -8.0 + 1.0 * x + 6.4 * y, -1.5 + 0.5 * x + 0.3 * y, 0.5 + 0.2 * x + 1.2 * y), walls.at(f, 12.0, 0.4 - 0.4 * y, 3.4 + 0.7 * y), 3.0 - 3.0 * x, 56.0).shaken(t, blow);
		}, t -> {});
		server.runCommand("gamemode spectator @p");
	}

	/** The king of the abyss, no more than a shadow with a crown of fire. */
	private void king() {
		Hall hall = last(69, DungeonTheme.ABYSS);
		go(Dungeons.DUNGEON, hall.at(-10.0, 0.0, 6.0), hall.yaw(), 5);
		dark(hall, at -> at.subtract(hall.middle()).dot(hall.in()) < 5.0);
		Film.look(context, View.at(hall.at(-8.0, 0.0, 1.2), hall.at(0.0, 0.0, 2.6), 0.0, 60.0));
		appear(hall, "abyss_king");
		context.waitTicks(14);
		Film.shoot(context, "king", 5.0, Film.through(0.0, 0.0, 2.38, 42.0, 4.03, 59.0, 5.0, 74.0), t -> {
			double x = t / 5.0;
			double blow = t < 2.38 ? 0.05 : t < 4.03 ? 0.05 + 0.5 * Math.exp(-(t - 2.38) * 2.5) : 1.2 * Math.exp(-(t - 4.03) * 1.5);
			return View.at(hall.at(-9.2 + 1.8 * x, -2.0 + 2.0 * x, 0.6 + 0.3 * x), hall.at(0.0, 0.0, 2.1 + 1.1 * x), -3.0 + 3.0 * x, 56.0).shaken(t, blow);
		}, t -> {});
	}

	/** The golden twin blades and all their cuts, one after the other. */
	private void sunlit() {
		Hall hall = fight(70, DungeonTheme.TOMB, "sand_king_twinblades", "sand_king", "sunlit", new String[] {"tomb_blade", "spear_warden", "tomb_warrior", "spear_warden", "tomb_blade"}, -62.0, 14.0, 3.4);
		Film.look(context, View.at(hall.at(2.6, 2.6, 0.6), hall.at(0.0, 0.0, 1.2), 0.0, 60.0));
		context.getInput().pressKey(GLFW.GLFW_KEY_R);
		Film.shoot(context, "sunlit", 4.2, Film.through(0.0, 0.0, 0.77, 5.0, 3.14, 24.0, 4.2, 34.0), t -> {
			double x = t / 4.2;
			Vec3 hero = Film.hero(context, t).lerp(hall.middle(), 0.3);
			return new Orbit(66, 112, 3.6, 2.9, 0.5, 1.0, 1.15, 62).at(hall, hero, x).shaken(t, t > 3.14 ? 0.05 + 0.7 * Math.exp(-(t - 3.14) * 2.0) : 0.1);
		}, t -> {});
	}

	/** The violet hammer, and what it lets run through the floor. */
	private void abyssal() {
		Hall hall = fight(71, DungeonTheme.CATHEDRAL, "prism_hammer", "prism", "abyssal", new String[] {"glass_templar", "prism_cantor", "rose_colossus", "glass_templar", "candle_deacon"}, -24.0, 24.0, 5.6);
		Film.look(context, View.at(hall.at(-3.0, 2.0, 0.6), hall.at(0.0, 0.0, 1.4), 0.0, 60.0));
		press(USE, true);
		context.waitTicks(20);
		Film.shoot(context, "abyssal", 4.0, Film.through(0.0, 0.0, 1.42, 22.0, 2.98, 36.0, 4.0, 52.0), t -> {
			double x = Film.ease(t / 1.5);
			double y = Film.out((t - 1.42) / 2.4);
			return View.at(hall.at(-2.5 + 0.6 * x + 2.4 * y, 2.4 + 0.5 * x + 1.7 * y, 0.4 + 0.3 * x + 0.5 * y), hall.at(0.3 * x + 2.9 * y, 0.0, 1.5 - 0.5 * y), -4.0 + 5.0 * x, 60.0 + 8.0 * y)
					.shaken(t, t > 1.42 ? 0.9 * Math.exp(-(t - 1.42) * 1.6) + 0.05 : 0.04 + 0.08 * x);
		}, t -> {
			if (t == 15) {
				press(USE, false);
			}
		});
	}

	/** The thunder sword's technique; slow while the lightning comes down. */
	private void storm() {
		Hall hall = fight(2, DungeonTheme.STORM, "thunder_sword", "thunder", new String[] {"storm_soldier", "storm_archer", "storm_soldier", "storm_golem", "storm_soldier", "storm_archer"}, -125.0, 125.0);
		Film.look(context, View.at(hall.at(-5.4, 1.8, 1.0), hall.at(0.0, 0.0, 1.4), 0.0, 60.0));
		context.getInput().pressKey(GLFW.GLFW_KEY_Z);
		Film.shoot(context, "storm", 4.2, Film.through(0.0, 0.0, 0.78, 4.0, 2.91, 20.0, 4.2, 38.0), t -> {
			Vec3 hero = Film.hero(context, t);
			double x = t / 4.2;
			Vec3 eye = hall.at(-4.3 + 1.4 * x, 2.1 - 3.8 * x, 0.6 + 0.8 * x);
			return View.at(eye, hero.lerp(hall.middle(), 0.35).add(0.0, 1.35, 0.0), 4.0 - 6.0 * x, 54.0).shaken(t, t < 0.78 ? 0.05 : t < 2.91 ? 0.22 : 0.05 + 0.9 * Math.exp(-(t - 2.91) * 2.0));
		}, t -> {});
	}

	/** The greatsword gathers its force and breaks the floor at 72.28; then all is slow. */
	private void sun() {
		Hall hall = fight(3, DungeonTheme.EMBER, "sun_greatsword", "sun_iron", new String[] {"ember_soldier", "ember_archer", "ember_golem", "ember_soldier", "ember_archer"}, -34.0, 34.0);
		Film.look(context, View.at(hall.at(-2.4, 2.4, 0.4), hall.at(0.0, 0.0, 1.6), 0.0, 58.0));
		press(GLFW.GLFW_KEY_B, true);
		Film.shoot(context, "sun", 7.7, Film.through(0.0, 0.0, 2.99, 47.0, 4.4, 50.0, 6.2, 53.2, 7.7, 56.5), t -> {
			double x = Film.ease(t / 2.9);
			double y = Film.out((t - 2.94) / 4.2);
			double z = Film.ease((t - 3.6) / 4.1); // after what flies away
			Vec3 eye = hall.at(-0.6 - 1.7 * x - 0.5 * y + 1.7 * z, 2.7 - 0.5 * x + 0.2 * y + 0.4 * z, 0.3 + 0.35 * x + 0.7 * y);
			return View.at(eye, hall.at(0.4 * x + 3.0 * y + 2.0 * z, 0.0, 1.8 - 0.4 * y + 0.3 * z), -6.0 + 6.0 * x, 56.0 + 10.0 * y).shaken(t, t > 2.99 ? 1.1 * Math.exp(-(t - 2.99) * 1.2) + 0.05 : 0.03 + 0.14 * x);
		}, t -> {
			if (t == 39) {
				press(GLFW.GLFW_KEY_B, false);
			}
		});
	}
}
