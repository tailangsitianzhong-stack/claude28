package com.chaos.test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * How far TNT throws a villager. CHAOS_THROW=1,100,1000: that many real blasts in the same place and the same moment, one block behind and one above the feet.
 * CHAOS_LAND=x,z,how far,step,file.png: the land from above, by what the generator says.
 */
public class Measure implements FabricClientGameTest {
	private static final double X = 600.5;
	private static final double Y = 180;
	private static final double Z = 900.5;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("CHAOS_THROW") == null && System.getenv("CHAOS_LAND") == null && System.getenv("CHAOS_SITE") == null) {
			return;
		}
		try (TestSingleplayerContext world = Worlds.real(context, "1")) {
			TestServerContext server = world.getServer();
			if (System.getenv("CHAOS_LAND") != null) {
				server.runOnServer(s -> land(s.overworld(), System.getenv("CHAOS_LAND").split(",")));
			}
			if (System.getenv("CHAOS_SITE") != null) {
				server.runOnServer(s -> sites(s.overworld(), System.getenv("CHAOS_SITE").split(",")));
			}
			if (System.getenv("CHAOS_THROW") != null) {
				server.runCommand("gamemode spectator @p");
				server.runCommand("gamerule spawn_mobs false");
				server.runCommand("tp @p " + X + " " + (Y + 10) + " " + (Z - 20));
				for (String many : System.getenv("CHAOS_THROW").split(",")) {
					thrown(context, server, Integer.parseInt(many));
				}
			}
		}
	}

	private static void thrown(ClientGameTestContext context, TestServerContext server, int many) {
		server.runCommand("kill @e[type=villager]");
		server.runCommand("forceload remove all");
		double reach = Math.min(many * 9 + 40, 1000); // so far the game itself can be asked where he comes down
		for (int from = 0; from < reach; from += 1024) {
			server.runCommand("forceload add " + (int) (X + from - 20) + " " + (int) (Z - 4) + " " + (int) (X + Math.min(reach, from + 1023)) + " " + (int) (Z + 4));
		}
		server.runCommand("fill 598 179 898 602 179 902 obsidian");
		context.waitTicks(100);
		server.runCommand("summon villager " + X + " " + Y + " " + Z + " {Tags:[\"thrown\"],NoAI:0b,PersistenceRequired:1b,active_effects:[{id:\"resistance\",amplifier:4,duration:-1}]}");
		context.waitTicks(20);
		long start = System.nanoTime();
		Vec3 v = server.computeOnServer(s -> {
			Entity him = him(s.overworld());
			him.snapTo(X, Y, Z);
			him.setDeltaMovement(Vec3.ZERO);
			for (int i = 0; i < many; i++) {
				s.overworld().explode(null, X - 1, Y + 1.06, Z, 4, Level.ExplosionInteraction.NONE);
			}
			return him.getDeltaMovement();
		});
		System.out.printf(Locale.ROOT, "[throw] %d: %.4f %.4f %.4f blocks a tick, in %.1f s%n", many, v.x, v.y, v.z, (System.nanoTime() - start) / 1e9);
		double x = 0;
		double y = Y;
		double vx = v.x;
		double vy = v.y;
		int ticks = 0;
		double top = y;
		while (y > 64 && ticks < 100000) {
			x += vx;
			y += vy;
			vx *= 0.91;
			vy = (vy - 0.08) * 0.98;
			top = Math.max(top, y);
			ticks++;
		}
		System.out.printf(Locale.ROOT, "[throw] %d: by the rules %.1f far, %.1f high, down after %d ticks%n", many, x, top - Y, ticks);
		if (many <= 100) {
			for (int i = 1; i <= ticks + 40; i++) {
				context.waitTick();
				if (i < 6 || i % 40 == 0) {
					int tick = i;
					server.runOnServer(s -> {
						Entity him = him(s.overworld());
						System.out.printf(Locale.ROOT, "[throw]   tick %d: %s%n", tick, him == null ? "gone" : String.format(Locale.ROOT, "%.1f far, %.1f high, on the ground: %s", him.getX() - X, him.getY() - Y, him.onGround()));
					});
				}
			}
		}
	}

	private static Entity him(ServerLevel level) {
		List<? extends Entity> all = level.getEntities(EntityType.VILLAGER, e -> e.entityTags().contains("thrown"));
		return all.isEmpty() ? null : all.getFirst();
	}

	/** CHAOS_SITE=x,z,far: how even the ground is so far from there, on every side. */
	private static void sites(ServerLevel level, String[] n) {
		var source = level.getChunkSource();
		var maker = source.getGenerator();
		var lines = java.util.stream.IntStream.range(0, 120).parallel().mapToObj(i -> {
			double turned = Math.toRadians(i * 3);
			int x = (int) Math.round(Integer.parseInt(n[0]) + Math.sin(turned) * Integer.parseInt(n[2]));
			int z = (int) Math.round(Integer.parseInt(n[1]) - Math.cos(turned) * Integer.parseInt(n[2]));
			int low = 999;
			int high = 0;
			int trees = 0;
			double sum = 0;
			double squares = 0;
			for (int a = -60; a <= 60; a += 15) {
				for (int b = -60; b <= 60; b += 15) {
					int h = maker.getBaseHeight(x + a, z + b, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
					String biome = maker.getBiomeSource().getNoiseBiome(x + a >> 2, 20, z + b >> 2, source.randomState().sampler()).unwrapKey().orElseThrow().identifier().getPath();
					trees += biome.contains("forest") || biome.contains("taiga") || h < 62 ? 1 : 0;
					low = Math.min(low, h);
					high = Math.max(high, h);
					sum += h;
					squares += h * h;
				}
			}
			return new Object[] {Math.sqrt(squares / 81 - sum * sum / 6561) + trees * 0.2, String.format(Locale.ROOT, "[site] %d degrees: %d %d, %d to %d, uneven %.1f, trees or water %d of 81", i * 3, x, z, low, high, Math.sqrt(squares / 81 - sum * sum / 6561), trees)};
		}).sorted(java.util.Comparator.comparingDouble(o -> (Double) o[0])).limit(14).toList();
		lines.forEach(o -> System.out.println(o[1]));
	}

	private static void land(ServerLevel level, String[] n) {
		int mx = Integer.parseInt(n[0]);
		int mz = Integer.parseInt(n[1]);
		int far = Integer.parseInt(n[2]);
		int step = Integer.parseInt(n[3]);
		int many = 2 * far / step;
		var source = level.getChunkSource();
		var maker = source.getGenerator();
		BufferedImage out = new BufferedImage(many, many, BufferedImage.TYPE_INT_RGB);
		java.util.stream.IntStream.range(0, many).parallel().forEach(j -> {
			int before = 64;
			for (int i = 0; i < many; i++) {
				int x = mx - far + i * step;
				int z = mz - far + j * step;
				int h = maker.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
				String biome = maker.getBiomeSource().getNoiseBiome(x >> 2, 20, z >> 2, source.randomState().sampler()).unwrapKey().orElseThrow().identifier().getPath();
				int color = h < 62 ? 0x3050c0 : biome.contains("desert") ? 0xe0d090 : biome.contains("snow") || biome.contains("frozen") || biome.contains("peaks") ? 0xf0f0f8 : biome.contains("forest") || biome.contains("taiga") || biome.contains("jungle") ? 0x307030
						: biome.contains("savanna") ? 0xa0a040 : biome.contains("badlands") ? 0xc06030 : biome.contains("swamp") ? 0x506040 : 0x80c060;
				double light = Math.clamp(0.55 + (h - 62) / 160.0 + (h - before) * 0.04, 0.3, 1.25);
				before = h;
				int c = 0;
				for (int k = 16; k >= 0; k -= 8) {
					c = c << 8 | Math.min(255, (int) ((color >> k & 255) * light));
				}
				out.setRGB(i, j, c);
			}
		});
		try {
			javax.imageio.ImageIO.write(out, "png", new File(n[4]));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
