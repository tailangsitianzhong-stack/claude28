package com.chaos.test;

import com.chaos.client.Director;
import com.chaos.client.Fireball;
import com.chaos.client.Flight;
import com.chaos.client.Puppet;
import com.chaos.client.Shot;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * How far TNT throws a villager: 1, 100, 1,000, 10,000 and 1,000,000 of it. CHAOS_FILM=folder CHAOS_TNT=all or one,launch100,...
 * How he flies is what Measure got out of the game; where he comes down is really so far away from the cannon.
 */
public class Cannon implements FabricClientGameTest {
	/** Where he stands: even ground, 504 blocks from a village, which is where 100 TNT throw him. */
	private static final int X = 878;
	private static final int Z = 398;
	/** Blocks a tick that one TNT gives him, ahead and up. */
	private static final double AHEAD = 0.7136;
	private static final double UP = 0.3996;
	private static final Vec3 VILLAGE = new Vec3(604, 0, 821);
	private static final int NOBODY_IS_TOLD = 2 | 16 | 32;

	private ClientGameTestContext context;
	private TestServerContext server;
	private Path folder;
	private int y;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("CHAOS_TNT") == null || System.getenv("CHAOS_FILM") == null) {
			return;
		}
		this.context = context;
		folder = Path.of(System.getenv("CHAOS_FILM"));
		Map<String, Runnable> takes = new LinkedHashMap<>();
		takes.put("one", this::one);
		takes.put("launch100", () -> launch("launch100", 5, 4, 5, new Vec3(6.6, 3.0, 6.0), new Vec3(-0.2, 1.9, -1.0), 7));
		takes.put("fly100", this::overLand);
		takes.put("land100", this::house);
		takes.put("launch1000", () -> launch("launch1000", 10, 10, 10, new Vec3(-10.5, 4.2, 11.5), new Vec3(0, 4.4, -3.0), 15));
		takes.put("fly1000", this::throughClouds);
		takes.put("land1000", this::mountain);
		takes.put("launch10000", () -> launch("launch10000", 20, 20, 25, new Vec3(19, 5, 25), new Vec3(-1, 9.0, -7), 30));
		takes.put("fly10000", this::highUp);
		takes.put("land10000", this::sea);
		takes.put("million", this::million);
		takes.put("burns", this::burns);
		takes.put("after", this::after);
		List<String> only = List.of(System.getenv("CHAOS_TNT").split(","));
		context.getInput().resizeWindow(Film.WIDTH, Film.HEIGHT);
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			server = world.getServer();
			run("gamemode spectator @p", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule block_drops false", "gamerule send_command_feedback false", "time set 3500", "weather clear");
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.options.renderDistance().set(16);
				client.options.cloudStatus().set(CloudStatus.FANCY);
				client.options.gamma().set(0.8);
				client.options.fov().set(75);
				client.options.broadcastOptions();
			});
			y = server.computeOnServer(s -> {
				s.overworld().getChunk(X >> 4, Z >> 4);
				return s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, X, Z);
			});
			for (var take : takes.entrySet()) {
				if (only.contains("all") || only.contains(take.getKey())) {
					run("kill @e[tag=stage]");
					take.getValue().run();
				}
			}
			server.runOnServer(s -> s.getAllLevels().forEach(level -> level.noSave = true)); // nobody comes back to it
		}
	}

	private void run(String... commands) {
		for (String command : commands) {
			server.runCommand(command);
		}
	}

	/** From where he stands: to the left as he looks (east), up, and ahead (south). */
	private Vec3 at(double a, double b, double c) {
		return new Vec3(X + 0.5 + a, y + b, Z + 0.5 + c);
	}

	private Film film(String name) {
		Director.PROPS.clear();
		return new Film(context, folder.resolve(name), (t, eye) -> new Film.View(0, 0));
	}

	/** Once all there is to be seen from where the camera begins is there. */
	private void roll(Film film, double seconds) {
		Worlds.land(context);
		film.roll(seconds);
		film.end();
	}

	/** The one who watches stands there, and has all the land round it. */
	private void watch(double x, double high, double z) {
		run("fill " + (int) (x - 12) + " " + (int) Math.max(high - 24, 40) + " " + (int) (z - 12) + " " + (int) (x + 12) + " " + (int) (high + 10) + " " + (int) (z + 12) + " air replace short_grass");
		run("tp @p " + x + " " + high + " " + z + " 0 0");
		int cx = Mth.floor(x) >> 4;
		int cz = Mth.floor(z) >> 4;
		int many = 0;
		for (int i = 0; i < 200 && many < 517; i++) {
			context.waitTicks(5);
			many = context.computeOnClient(client -> {
				int there = 0;
				for (int a = -14; a <= 14; a++) {
					for (int b = -14; b <= 14; b++) {
						there += a * a + b * b < 169 && client.level.getChunkSource().hasChunk(cx + a, cz + b) ? 1 : 0;
					}
				}
				return there;
			});
		}
	}

	private static void camera(DoubleFunction<Vec3> from, DoubleFunction<Vec3> to) {
		Director.camera = t -> {
			Vec3 eye = from.apply(t);
			Film.View view = Film.View.at(eye, to.apply(t));
			return new Director.Eye(eye, (float) view.yaw(), (float) view.pitch());
		};
	}

	private static Vec3 mix(Vec3 a, Vec3 b, double part) {
		return a.add(b.subtract(a).scale(part));
	}

	// ---------------------------------------------------------------- the cannon

	/** Even ground, and a groove of obsidian with him in it. */
	private void cannon(int wide, int deep, int ahead) {
		server.runOnServer(s -> {
			ServerLevel level = s.overworld();
			for (int a = -wide; a <= wide; a++) {
				for (int c = -deep; c <= ahead; c++) {
					for (int b = -8; b < 40; b++) {
						BlockPos at = new BlockPos(X + a, y + b, Z + c);
						BlockState now = level.getBlockState(at);
						BlockState then = b >= 0 ? Blocks.AIR.defaultBlockState() : b == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : now.isAir() || !now.getFluidState().isEmpty() || now.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : now;
						if (now != then) {
							level.setBlock(at, then, NOBODY_IS_TOLD);
						}
					}
				}
			}
			for (int a = -1; a <= 1; a++) {
				for (int c = -1; c <= 2; c++) {
					level.setBlock(new BlockPos(X + a, y - 1, Z + c), Blocks.OBSIDIAN.defaultBlockState(), NOBODY_IS_TOLD);
					if (a != 0) {
						level.setBlock(new BlockPos(X + a, y, Z + c), (c < 0 ? Blocks.OBSIDIAN : Blocks.POLISHED_BLACKSTONE_SLAB).defaultBlockState(), NOBODY_IS_TOLD);
					}
				}
			}
			level.setBlock(new BlockPos(X, y, Z - 1), Blocks.OBSIDIAN.defaultBlockState(), NOBODY_IS_TOLD);
		});
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState what) {
		server.runOnServer(s -> {
			for (int b = y0; b <= y1; b++) {
				for (int c = z0; c <= z1; c++) {
					for (int a = x0; a <= x1; a++) {
						s.overworld().setBlock(new BlockPos(X + a, y + b, Z + c), what, NOBODY_IS_TOLD);
					}
				}
			}
		});
	}

	private void one() {
		cannon(14, 16, 14);
		fill(0, 1, -1, 0, 1, -1, Blocks.TNT.defaultBlockState());
		watch(X, y + 12, Z + 6);
		// what the game does with him, tick by tick, on even ground
		List<Vec3> way = new ArrayList<>(List.of(at(0, 0, 0)));
		double v = AHEAD;
		double up = UP;
		double c = 0;
		double b = 0;
		for (int i = 0; i < 40; i++) {
			boolean stood = b <= 0;
			c += v;
			b = Math.max(0, b + up);
			up = b <= 0 ? 0 : (up - 0.08) * 0.98;
			v *= stood ? 0.546 : 0.91;
			way.add(at(0, b, c));
		}
		System.out.printf(Locale.ROOT, "[tnt] one: %.2f blocks%n", c);
		double lit = 0.45;
		double boom = 1.2;
		Film film = film("one");
		DoubleFunction<Vec3> him = t -> {
			double tick = Math.clamp((t - boom) * 20, 0, way.size() - 1.001);
			return mix(way.get((int) tick), way.get((int) tick + 1), tick % 1);
		};
		Director.PROPS.add(new Puppet(t -> {
			boolean flies = t > boom && t < boom + 0.55;
			double turns = Shot.smooth(0.15, 0.4, t) - Shot.smooth(0.7, 0.9, t);
			Vec3 is = him.apply(t);
			if (flies) {
				return Puppet.Now.flies(is, 0, (float) (18 * Math.sin((t - boom) / 0.55 * Math.PI)), 0).hurt(t < boom + 0.45, false, false);
			}
			double after = Shot.smooth(boom + 0.8, boom + 1.05, t);
			return Puppet.Now.stands(is, 0, (float) (-60 * turns - 62 * after), (float) (10 * turns)).hurt(t > boom && t < boom + 0.45, false, false);
		}));
		camera(t -> at(4.5 - 0.3 * t, 1.9, 3.3 + 0.8 * t), t -> at(0, 1.25, 0.3 + 1.6 * Shot.smooth(boom, boom + 0.6, t)));
		Director.lens = 0.72f;
		film.at(lit, () -> {
			film.mark("lit");
			fill(0, 1, -1, 0, 1, -1, Blocks.AIR.defaultBlockState());
			server.runOnServer(s -> {
				PrimedTnt tnt = new PrimedTnt(s.overworld(), X + 0.5, y + 1, Z - 0.5, null);
				tnt.setDeltaMovement(Vec3.ZERO);
				tnt.setNoGravity(true);
				tnt.setFuse((int) Math.round((boom - lit) * 20) + 1);
				s.overworld().addFreshEntity(tnt);
			});
		});
		film.at(boom, () -> film.mark("boom"));
		film.shakes(boom, 1.2, 0.4);
		roll(film, 2.6);
	}

	/** So many blocks of TNT, as wide, high and deep as that, and all of them at once. */
	private void launch(String name, int wide, int high, int deep, Vec3 from, Vec3 to, double blast) {
		cannon(wide / 2 + 14, deep + 12, 12 + deep);
		int left = -(wide / 2);
		fill(left, 0, -deep, left + wide - 1, high - 1, -1, Blocks.TNT.defaultBlockState());
		int tnt = server.computeOnServer(s -> {
			int found = 0;
			for (BlockPos at : BlockPos.betweenClosed(X - 40, y, Z - 60, X + 40, y + 40, Z + 5)) {
				found += s.overworld().getBlockState(at).is(Blocks.TNT) ? 1 : 0;
			}
			return found;
		});
		System.out.println("[tnt] " + name + ": " + tnt + " blocks of TNT");
		watch(X, y + 25, Z + 10);
		double lit = 0.6;
		double boom = 1.45;
		Film film = film(name);
		Vec3 low = at(left - 0.5, 0, -deep - 0.5);
		Vec3 top = low.add(wide, high, deep);
		Director.PROPS.add(Flight.lit(low, top, (float) lit, (float) boom));
		Director.PROPS.add(new Puppet(t -> t > boom + 0.03 ? null : Puppet.Now.stands(at(0, 0, 0), 0, (float) (150 * Shot.smooth(0.55, 0.75, t) * (1 - Shot.smooth(1.0, 1.15, t)) * 0.45), 0)));
		Vec3 middle = at(0, high * 0.35, -deep * 0.5);
		Director.PROPS.add(new Fireball((float) boom, middle, blast, 1100, 160, 2.2f, wide, 0.55f));
		Director.PROPS.add(Flight.glow(t -> middle, new double[] {1, 0.75, 0.4}, t -> new float[] {(float) (blast * 2.4), t < boom ? 0 : (float) Math.exp(-(t - boom) * 6)}));
		camera(t -> {
			double near = 0.62 + 0.38 * Shot.smooth(-0.1, 0.5, t);
			return at(from.x * near, 1.4 + (from.y - 1.4) * near, from.z * near);
		}, t -> {
			double near = 0.45 + 0.55 * Shot.smooth(-0.1, 0.5, t);
			return at(to.x, 1.2 + (to.y - 1.2) * near, to.z * near);
		});
		Director.lens = 0.8f;
		film.at(lit, () -> film.mark("lit"));
		film.at(boom, () -> {
			film.mark("boom");
			fill(left, 0, -deep, left + wide - 1, high - 1, -1, Blocks.AIR.defaultBlockState());
			crater(0, -deep / 2, wide * 0.5 + 3, Math.min(9, wide * 0.4 + 1));
		});
		film.shakes(boom, 4, 0.8);
		roll(film, 1.95);
	}

	/** What the blast leaves of the ground. */
	private void crater(int ma, int mc, double wide, double deep) {
		server.runOnServer(s -> {
			ServerLevel level = s.overworld();
			Random random = new Random(2);
			int far = (int) wide + 1;
			for (int a = -far; a <= far; a++) {
				for (int c = -far; c <= far; c++) {
					double part = (Math.hypot(a, c) + random.nextDouble() * Math.min(1.3, wide * 0.05)) / wide;
					if (part >= 1) {
						continue;
					}
					int down = (int) Math.round(-deep * Math.sqrt(1 - part * part));
					for (int b = 110; b >= down; b--) {
						BlockPos at = new BlockPos(X + ma + a, y + b, Z + mc + c);
						if (!level.getBlockState(at).isAir()) {
							level.setBlock(at, Blocks.AIR.defaultBlockState(), NOBODY_IS_TOLD);
						}
					}
					double chance = random.nextDouble();
					BlockState ground = chance < 0.10 * (1 - part) + 0.015 ? Blocks.MAGMA_BLOCK.defaultBlockState() : chance < 0.55 ? Blocks.BLACKSTONE.defaultBlockState() : chance < 0.75 ? Blocks.COARSE_DIRT.defaultBlockState() : null;
					if (ground != null) {
						level.setBlock(new BlockPos(X + ma + a, y + down - 1, Z + mc + c), ground, NOBODY_IS_TOLD);
					}
				}
			}
		});
	}

	// ---------------------------------------------------------------- in the air

	private void overLand() {
		Vec3 from = at(0, 0, 0);
		Vec3 to = new Vec3(VILLAGE.x, y, VILLAGE.z);
		context.runOnClient(client -> {
			client.options.renderDistance().set(20);
			client.options.broadcastOptions();
		});
		watch((from.x + to.x) / 2, y + 60, (from.z + to.z) / 2);
		double lasts = 1.25;
		Vec3 way = to.subtract(from).normalize();
		Vec3 side = new Vec3(-way.z, 0, way.x);
		float yaw = (float) Film.View.at(from, to).yaw();
		DoubleFunction<Vec3> him = t -> {
			double part = 0.14 + 0.74 * t / lasts;
			return mix(from, to, part).add(0, 22 + 34 * Math.sin(Math.PI * Math.min(1, part * 1.05)), 0);
		};
		Film film = film("fly100");
		Director.PROPS.add(new Puppet(t -> Puppet.Now.flies(him.apply(t), yaw, (float) (t * 560 - 30), (float) (18 * Math.sin(t * 7)))));
		Director.PROPS.add(Flight.wind(90, t -> him.apply(t), way, 170, 0.55));
		camera(t -> him.apply(t).subtract(way.scale(3.5)).add(side.scale(1.0 * Math.cos(t * 2))).add(0, 2.0, 0), t -> him.apply(t).add(way.scale(3)).add(0, 0.3 - 0.4 * t, 0));
		Director.lens = 1.12f;
		film.shakes(0, 0.7, 6);
		roll(film, lasts);
		context.runOnClient(client -> {
			client.options.renderDistance().set(16);
			client.options.broadcastOptions();
		});
	}

	private void throughClouds() {
		watch(X - 30, y + 40, Z + 40);
		double lasts = 1.35;
		Vec3 way = new Vec3(-0.30, 0.85, 0.42).normalize();
		DoubleFunction<Vec3> him = t -> at(0, 14, 0).add(way.scale(430 * Math.pow(t / lasts, 1.15)));
		Film film = film("fly1000");
		Director.PROPS.add(new Fireball(-0.35f, at(0, 2, -5), 24, 1100, 0, 3.4f, 5, 0.6f));
		Director.PROPS.add(new Puppet(t -> Puppet.Now.flies(him.apply(t), 160, (float) (-35 + 22 * Math.sin(t * 9)), (float) (t * 260))));
		Director.PROPS.add(Flight.wind(110, t -> him.apply(t), way, 240, 0.55));
		camera(t -> him.apply(t).add(way.scale(2.3)).add(1.3 - 0.6 * t, 0.8, 1.1), t -> him.apply(t).add(0, 0.6, 0).subtract(way.scale(1.5)));
		Director.lens = 1.1f;
		film.shakes(0, 0.9, 6);
		roll(film, lasts);
	}

	private static final Vec3 SPACE = new Vec3(X + 0.5, 2000, Z + 0.5);

	private void highUp() {
		watch(X, y + 40, Z);
		double lasts = 1.5;
		Vec3 way = new Vec3(0.9, 0.38, -0.2).normalize();
		Film film = film("fly10000");
		Director.PROPS.add(Flight.space(t -> new Flight.High(0.12 + 0.42 * t / lasts, 0.035 + 0.05 * t / lasts)));
		Function<Float, Vec3> him = t -> SPACE;
		Director.PROPS.add(new Puppet(t -> Puppet.Now.flies(SPACE, 10, (float) (14 * Math.sin(t * 8)), (float) (-60 - t * 300)).hurt(false, false, true)));
		Director.PROPS.add(Flight.wind(130, him, way, 420, 0.5));
		camera(t -> SPACE.add(-0.8 + 1.2 * t, 1.8 - 0.3 * t, 3.4), t -> SPACE.add(0.2, 0.55, 0));
		Director.lens = 0.95f;
		film.shakes(0, 1.0, 8);
		roll(film, lasts);
	}

	// ---------------------------------------------------------------- where he comes down

	/** From where nothing is in the way. */
	private Vec3 sight(Vec3 what, double far, double up, double first) {
		return server.computeOnServer(s -> {
			for (double higher : new double[] {up, up + 3, up + 7}) {
				for (int i = 0; i < 24; i++) {
					double turned = first + (i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * Math.PI / 12;
					Vec3 eye = what.add(Math.sin(turned) * far, higher, Math.cos(turned) * far);
					boolean free = true;
					for (Vec3 more : new Vec3[] {Vec3.ZERO, new Vec3(0, 4, 0), new Vec3(1.5, 0.7, 0), new Vec3(-1.5, 0.7, 0)}) {
						free &= s.overworld().clip(new ClipContext(eye, what.add(more).add(0, 0.6, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
					}
					if (free) {
						return eye;
					}
				}
			}
			return what.add(Math.sin(first) * far, up + 9, Math.cos(first) * far);
		});
	}

	/** Comes down as fast as anything falls in this world, and is stuck in it, head first. */
	private void lands(String name, Vec3 at, double far, double up, double first, double stuck, boolean water, Runnable hit, int... colors) {
		watch(at.x + 3, at.y + 10, at.z + 3);
		Vec3 eye = sight(at, far, up, first);
		System.out.println("[tnt] " + name + " at " + at + " from " + eye);
		double down = 0.34;
		Film film = film(name);
		Director.PROPS.add(new Puppet(t -> {
			double high = t < down ? 78.4 * (down - t) : 0;
			double bobs = water && t > down ? -1.1 * Shot.smooth(down, down + 0.1, t) + 1.1 * Shot.smooth(down + 0.2, down + 0.55, t) + 0.06 * Math.sin(t * 9) : 0;
			return Puppet.Now.flies(at.add(0, high + stuck + bobs, 0), 30, 180 + (t < down ? 0 : 7), t < down ? 0 : (float) (9 * Math.sin(t * 13))).hurt(t > down && t < down + 0.5, false, false);
		}));
		Director.PROPS.add(Flight.wind(50, t -> at.add(0, Math.max(6, 78.4 * (down - t) + 6), 0), new Vec3(0.001, -1, 0), 200, 0.5));
		Director.PROPS.add(Flight.splash((float) down, at, water ? 5 : 7, water ? 7 : 4.5, water ? 190 : 110, water ? 0.34 : 0.34, colors));
		camera(t -> eye, t -> at.add(0, 1.5 - 0.5 * Shot.smooth(down, down + 0.5, t), 0));
		Director.lens = 0.62f;
		film.at(down, () -> {
			film.mark("hit");
			hit.run();
			run("particle minecraft:" + (water ? "splash" : "campfire_cosy_smoke") + " " + at.x + " " + (at.y + 0.4) + " " + at.z + " 1.4 0.3 1.4 " + (water ? "0.6 300" : "0.03 8") + " force");
		});
		film.shakes(down, 2.6, 0.6);
		roll(film, 1.15);
	}

	private void house() {
		watch(VILLAGE.x, 100, VILLAGE.z);
		Vec3 roof = server.computeOnServer(s -> {
			ServerLevel level = s.overworld();
			Vec3 best = null;
			double most = -1;
			for (int a = -38; a <= 38; a++) {
				for (int c = -38; c <= 38; c++) {
					int x = (int) VILLAGE.x + a;
					int z = (int) VILLAGE.z + c;
					int high = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
					double worth = -Math.hypot(a, c) * 0.02;
					for (int p = -2; p <= 2; p++) {
						for (int q = -2; q <= 2; q++) {
							int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + p, z + q);
							String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x + p, h - 1, z + q)).getBlock()).getPath();
							worth += block.contains("planks") || block.contains("stairs") || block.contains("slab") ? 1 : -1;
							worth -= h > high ? 0.6 : 0;
						}
					}
					if (worth > most) {
						most = worth;
						best = new Vec3(x + 0.5, high, z + 0.5);
					}
				}
			}
			return best;
		});
		lands("land100", roof, 8, 4.4, 5.4, -0.55, false, () -> {}, 0xffa8864f, 0xff8f7040, 0xffb8945f, 0xffc9b27a, 0xff6b5330);
	}

	private void mountain() {
		int x = -1867;
		int z = 4625;
		watch(x, 130, z);
		int high = server.computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
		lands("land1000", new Vec3(x + 0.5, high, z + 0.5), 7.5, 4.6, 2.2, -0.55, false, () -> {}, 0xff866043, 0xff76543a, 0xff6d9a45, 0xff7f7f7f, 0xff5e8a3a);
	}

	private void sea() {
		int x = -26570;
		int z = 42690;
		watch(x, 100, z);
		Vec3 water = server.computeOnServer(s -> {
			ServerLevel level = s.overworld();
			for (int far = 0; far < 90; far += 2) {
				for (int i = 0; i < 32; i++) {
					int a = x + (int) (Math.cos(i * Math.PI / 16) * far);
					int c = z + (int) (Math.sin(i * Math.PI / 16) * far);
					boolean open = true;
					for (int p = -14; p <= 14 && open; p += 7) {
						for (int q = -14; q <= 14 && open; q += 7) {
							open = level.getFluidState(new BlockPos(a + p, 62, c + q)).is(FluidTags.WATER) && level.canSeeSky(new BlockPos(a + p, 63, c + q));
						}
					}
					if (open) {
						return new Vec3(a + 0.5, 62.9, c + 0.5);
					}
				}
			}
			throw new AssertionError("no sea");
		});
		lands("land10000", water, 9.5, 2.6, 0.4, -0.75, true, () -> {}, 0xff4a78d8, 0xffffffff, 0xff9cc4ff, 0xff6f9cf0, 0xffdcebff);
	}

	// ---------------------------------------------------------------- a million

	private void million() {
		run("tp @p " + (X + 3000) + " 150 " + Z);
		context.waitTicks(20);
		cannon(14, 16, 14);
		int under = 5;
		long start = System.nanoTime();
		int tnt = server.computeOnServer(s -> {
			ServerLevel level = s.overworld();
			int many = 0;
			BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
			for (int a = -50; a < 50; a++) {
				for (int c = -100; c < 0; c++) {
					for (int b = -under; b < 100 - under; b++) {
						level.setBlock(at.set(X + a, y + b, Z + c), Blocks.TNT.defaultBlockState(), NOBODY_IS_TOLD);
						many++;
					}
					for (int b = -under - 1; b > -40 && (a == -50 || a == 49 || c == -100 || c == -1); b--) {
						if (!level.getBlockState(at.set(X + a, y + b, Z + c)).isAir()) {
							break;
						}
						level.setBlock(at, Blocks.DIRT.defaultBlockState(), NOBODY_IS_TOLD);
					}
				}
			}
			return many;
		});
		System.out.printf(Locale.ROOT, "[tnt] million: %d blocks of TNT in %.0f s%n", tnt, (System.nanoTime() - start) / 1e9);
		watch(X, y + 40, Z + 50);
		double lit = 2.0;
		double boom = 2.95;
		Film film = film("million");
		Vec3 low = at(-50.5, -under, -100.5);
		Director.PROPS.add(Flight.lit(low, low.add(100, 100, 100), (float) lit, (float) boom));
		Director.PROPS.add(new Puppet(t -> Puppet.Now.stands(at(0, 0, 0), 0, (float) (30 * Math.sin(t * 5) * (1 - Shot.smooth(0.4, 0.6, t))), (float) (-22 * Shot.smooth(0.4, 0.65, t)))));
		camera(t -> {
			double part = Shot.smooth(0.55, 1.75, t);
			part = part * part * (3 - 2 * part);
			return mix(at(0.5, 1.75, 2.7), at(-66 + 3 * t, 30, 92), part);
		}, t -> {
			double part = Shot.smooth(0.5, 1.35, t);
			return mix(at(0, 1.6, 0), at(2, 41, -34), part * part);
		});
		Director.lens = 0.85f;
		film.at(lit, () -> film.mark("lit"));
		film.at(boom, () -> film.mark("boom"));
		roll(film, 3.0);
	}

	private void burns() {
		watch(X, y + 40, Z + 50);
		Vec3 way = new Vec3(0.78, 0.62, 0).normalize();
		double white = 2.45; // the hottest moment: what comes out of it is not a villager any more
		double falls = 3.1;
		Film film = film("burns");
		Function<Float, Float> hot = t -> (float) (t < white ? Math.pow(Shot.smooth(0.35, white - 0.15, t), 1.2) : Math.max(0, 1 - Shot.smooth(white + 0.05, white + 0.42, t)));
		Function<Float, Vec3> at = t -> SPACE;
		Function<Float, Puppet.Now> him = t -> {
			float shivers = 5 * hot.apply(t);
			return Puppet.Now.flies(SPACE, (float) (-12 + 14 * Math.sin(t * 2.3)), (float) (8 + shivers * Math.sin(t * 61)), (float) (-50 + 6 * Math.sin(t * 5) + shivers * Math.sin(t * 47)));
		};
		Director.PROPS.add(Flight.space(t -> new Flight.High(0.30 + 0.70 * Shot.smooth(0, 1.9, t), 0.05 + 0.32 * Shot.smooth(0, 5.5, t))));
		Director.PROPS.add(new Puppet(t -> {
			float h = hot.apply(t);
			return t > white ? null : him.apply(t).hurt(h > 0.45f && (int) (t * 9) % 2 == 0 || h > 0.8f, h > 0.22f, true);
		}));
		Director.PROPS.add(Flight.embers(him, way, (float) white, (float) falls, 0.95f));
		Director.PROPS.add(Flight.wind(120, at, way, 520, 0.45));
		Director.PROPS.add(Flight.glow(t -> SPACE.add(0, 0.95, -1.6), new double[] {1, 0.36, 0.08}, t -> new float[] {2.6f, 0.75f * Shot.smooth(white, white + 0.3, t) * (1 - Shot.smooth(falls + 0.1, falls + 0.9, t))}));
		Director.PROPS.add(Flight.burning(t -> SPACE.add(0, 0.95, 0), way, hot));
		Director.PROPS.add(Flight.glow(t -> SPACE.add(0, 0.95, 0), new double[] {1, 0.45, 0.12}, t -> new float[] {2.5f + 3 * hot.apply(t), 0.85f * hot.apply(t)}));
		Director.PROPS.add(Flight.glow(t -> SPACE.add(way.scale(0.7)).add(0, 0.95, 0), new double[] {1, 0.92, 0.8}, t -> new float[] {(float) (1.2 + 7 * Math.exp(-Math.pow((t - white) / 0.16, 2))), (float) Math.min(1, 0.7 * Math.pow(hot.apply(t), 2) + 1.2 * Math.exp(-Math.pow((t - white) / 0.16, 2)))}));
		camera(t -> {
			double h = hot.apply((float) t);
			double near = Shot.smooth(0.2, falls, t);
			return SPACE.add(-0.7 + 0.30 * t + 0.05 * h * Math.sin(t * 83), 1.6 + 0.04 * h * Math.sin(t * 97), 3.7 - 0.5 * near + 0.5 * h);
		}, t -> SPACE.add(-0.15, 0.70, 0));
		Director.lens = 0.85f;
		film.at(white, () -> film.mark("white"));
		film.at(falls, () -> film.mark("falls"));
		roll(film, 4.45);
	}

	private void after() {
		run("tp @p " + (X + 3000) + " 150 " + Z);
		context.waitTicks(20);
		fill(-50, -5, -100, 49, 94, -1, Blocks.AIR.defaultBlockState());
		crater(0, -40, 84, 30);
		watch(X, y + 10, Z - 40);
		Vec3 ground = server.computeOnServer(s -> new Vec3(X + 0.5, s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, X, Z - 40), Z - 39.5));
		Film film = film("after");
		run("particle campfire_signal_smoke " + ground.x + " " + (ground.y + 2) + " " + (ground.z - 25) + " 22 1 12 0.01 120 force");
		for (double t = 0; t < 1.6; t += 0.1) {
			film.at(t, () -> run("particle white_ash " + ground.x + " " + (ground.y + 3) + " " + ground.z + " 5 2 5 0 60 force"));
		}
		double falls = 0.15;
		double lands = 0.75;
		Vec3 eye = ground.add(0.6, 0.75, 3.1);
		film.at(falls, () -> run("summon item " + ground.x + " " + (ground.y + 5.2) + " " + ground.z + " {Tags:[\"stage\"],Item:{id:\"emerald\",count:1},PickupDelay:32767,Motion:[0.0,-0.25,0.0]}"));
		film.at(lands, () -> film.mark("lands"));
		camera(t -> eye, t -> ground.add(0, 0.75, 0));
		Director.lens = 0.7f;
		film.note = t -> context.computeOnClient(client -> {
			for (var e : client.level.entitiesForRendering()) {
				if (e instanceof net.minecraft.world.entity.item.ItemEntity) {
					return String.format(Locale.ROOT, "%.2f", e.getY() - ground.y);
				}
			}
			return "";
		});
		roll(film, 1.7);
	}
}
