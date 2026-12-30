package com.housecat.test;

import com.housecat.client.Show;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.lwjgl.opengl.GL11;

/**
 * Films the scene picture by picture: between two pictures the game goes on by just as much as it
 * should, however long drawing one takes.
 *
 *   CAT_FILM=folder CAT_FILM_EVERY=1 CAT_FILM_FROM=0 CAT_FILM_TO=9999 (ticks)
 *   CAT_FILM_WIDE=1080 CAT_FILM_HIGH=1920 for a picture that is higher than wide
 */
final class Film {
	private static final int FPS = 60;
	private static final int WIDTH = Watch.number("CAT_FILM_WIDE", 1920);
	private static final int HEIGHT = Watch.number("CAT_FILM_HIGH", WIDTH * 9 / 16);

	private Film() {}

	private record Moment(float part) implements DeltaTracker {
		@Override
		public float getGameTimeDeltaTicks() {
			return 20.0f / FPS;
		}

		@Override
		public float getGameTimeDeltaPartialTick(boolean runsNormally) {
			return part;
		}

		@Override
		public float getRealtimeDeltaTicks() {
			return 20.0f / FPS;
		}
	}

	static void film(ClientGameTestContext context, TestServerContext server, Path folder) {
		folder.toFile().mkdirs();
		int every = Watch.number("CAT_FILM_EVERY", 1);
		int from = Watch.number("CAT_FILM_FROM", 0);
		int to = Watch.number("CAT_FILM_TO", 9999);
		context.runOnClient(client -> client.options.gamma().set(0.6));
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		context.runOnClient(client -> client.options.cloudStatus().set(System.getenv("CAT_DANCE") == null ? CloudStatus.FANCY : CloudStatus.OFF));
		server.runCommand("execute as @p at @s run housecat start");
		context.waitFor(client -> Show.plays() && Show.clock() >= 0, 1600);
		System.out.println("[film] begins");

		Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
		long start = System.nanoTime();
		int ticks = 0;
		StringBuilder lines = new StringBuilder();
		int[] many = {0};
		int[] stood = {-1};
		for (int i = 0; ; i++) {
			int due = i * 20 / FPS;
			float part = (i * 20 % FPS) / (float) FPS;
			context.runOnClient(client -> Show.fixed = part); // or what the game draws in between is already in the next shot
			while (ticks < due) {
				context.waitTick();
				ticks++;
				if (context.computeOnClient(client -> Show.waits())) { // for the next place: that is not part of the film
					context.waitFor(client -> !Show.waits(), 1600);
				}
			}
			if (!context.computeOnClient(client -> Show.plays())) {
				break;
			}
			int clock = context.computeOnClient(client -> Show.clock());
			if (clock >= to) {
				break; // nobody wants the rest
			}
			boolean wanted = i % every == 0 && clock >= from && clock < to;
			Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", Math.round(context.computeOnClient(client -> Show.time(part)) * FPS)));
			if (wanted) {
				boolean cut = context.computeOnClient(client -> {
					client.gameRenderer.update(new Moment(part), true);
					boolean other = stood[0] != Show.clip(part);
					stood[0] = Show.clip(part);
					return other;
				});
				if (cut) {
					Watch.land(context);
				}
				String line = context.computeOnClient(client -> Show.track(part));
				lines.append(file.getFileName()).append(' ').append(line).append('\n');
				writing.add(context.computeOnClient(client -> picture(client, new Moment(part)).thenAcceptAsync(image -> {
					try (image) {
						image.writeToFile(file);
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
				})));
				many[0]++;
				while (writing.size() > 6) {
					writing.removeFirst().join();
				}
			}
		}
		writing.forEach(CompletableFuture::join);
		try {
			java.nio.file.Files.writeString(folder.resolve("lines.txt"), lines);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		context.runOnClient(client -> Show.fixed = -1);
		System.out.printf(Locale.ROOT, "[film] %d pictures, %.2f s each, %d ticks%n", many[0], (System.nanoTime() - start) / 1e9 / Math.max(1, many[0]), ticks);
	}

	private static CompletableFuture<NativeImage> picture(Minecraft client, DeltaTracker moment) {
		draw(client, moment);
		for (int i = 0; i < 25 && !client.levelRenderer.hasRenderedAllSections(); i++) { // what has just come into the picture
			LockSupport.parkNanos(12_000_000);
			draw(client, moment);
		}
		CompletableFuture<NativeImage> read = new CompletableFuture<>();
		Screenshot.takeScreenshot(client.getMainRenderTarget(), read::complete);
		GL11.glFinish();
		for (int i = 0; i < 5000 && !read.isDone(); i++) {
			RenderSystem.executePendingTasks();
			LockSupport.parkNanos(200_000);
		}
		if (!read.isDone()) {
			throw new AssertionError("the picture does not come back");
		}
		return read;
	}

	/**
	 * The game thickens the fog of rain little by little, by the time since the last picture. Drawing here is so slow
	 * that it would overshoot and fill every other tick with fog, so the fog is put where it would settle.
	 */
	private static void settleFog(Minecraft client, float part) {
		try {
			Field all = FogRenderer.class.getDeclaredField("FOG_ENVIRONMENTS");
			all.setAccessible(true);
			for (Object one : (List<?>) all.get(null)) {
				if (one instanceof AtmosphericFogEnvironment) {
					Field thick = AtmosphericFogEnvironment.class.getDeclaredField("rainFogMultiplier");
					thick.setAccessible(true);
					thick.setFloat(one, client.level.getRainLevel(part));
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void draw(Minecraft client, DeltaTracker moment) {
		settleFog(client, moment.getGameTimeDeltaPartialTick(false));
		client.gameRenderer.update(moment, true);
		client.gameRenderer.extract(moment, true);
		client.gameRenderer.render(moment, true);
	}
}
