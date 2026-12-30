package com.fight;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Films picture by picture: three for each tick of the game, however long the machine needs for them. */
final class Film {
	static final int SLOW = 3;
	private static final int EVERY = Fight.number("FIGHT_EVERY", 1);

	interface Camera {
		/** t: seconds since the film began; part: how far the tick has gone. */
		Eye at(double t, float part);
	}

	private record Moment(float part, float step) implements DeltaTracker {
		@Override
		public float getGameTimeDeltaTicks() {
			return step;
		}

		@Override
		public float getGameTimeDeltaPartialTick(boolean runsNormally) {
			return part;
		}

		@Override
		public float getRealtimeDeltaTicks() {
			return step;
		}
	}

	private final Stage stage;
	private final Path folder;
	private final Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
	private final List<String> notes = new ArrayList<>();
	private final long start = System.nanoTime();
	private int many;
	Camera camera;

	Film(Stage stage, String name) {
		this.stage = stage;
		folder = Path.of(Fight.word("FIGHT_OUT", "out"), name);
		folder.toFile().mkdirs();
	}

	double now() {
		return many / 60.0;
	}

	/** Lets the game run that long; plays is what the player does in each tick. */
	void roll(double seconds, Consumer<Double> plays) {
		stage.together(true);
		double end = now() + seconds;
		while (now() < end - 1e-6) {
			double t = now();
			stage.game(() -> plays.accept(t));
			stage.tick();
			for (int i = 0; i < SLOW; i++) {
				float part = i / (float) SLOW;
				int k = many++;
				if (k % EVERY != 0) {
					continue;
				}
				Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", k));
				writing.add(stage.game(() -> {
					Eye.now = camera.at(k / 60.0, part);
					return picture(new Moment(part, 1f / SLOW));
				}).thenAcceptAsync(image -> {
					try (image) {
						image.writeToFile(file);
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
				}));
				while (writing.size() > 8) {
					writing.removeFirst().join();
				}
			}
		}
	}

	/** One picture of what is there now. */
	void still(String name, Eye eye, float part) {
		Path file = folder.resolve(name + ".png");
		stage.game(() -> {
			Eye.now = eye;
			for (int i = 0; i < 40; i++) { // until all of the land is there
				draw(new Moment(part, 1f / SLOW));
				LockSupport.parkNanos(20_000_000);
			}
			return picture(new Moment(part, 1f / SLOW));
		}).thenAccept(image -> {
			try (image) {
				image.writeToFile(file);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}).join();
	}

	void note(String what) {
		notes.add(String.format(Locale.ROOT, "%d\t%s", many, what));
	}

	void end() {
		writing.forEach(CompletableFuture::join);
		stage.together(false);
		stage.game(() -> Eye.now = null);
		try {
			Files.write(folder.resolve("notes.tsv"), notes);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.printf(Locale.ROOT, "[fight] %s: %d pictures, %.2f s each%n", folder.getFileName(), many, (System.nanoTime() - start) / 1e9 / Math.max(1, many) * EVERY);
	}

	private static CompletableFuture<NativeImage> picture(DeltaTracker moment) {
		Minecraft game = Minecraft.getInstance();
		draw(moment);
		for (int i = 0; i < 12 && !game.levelRenderer.hasRenderedAllSections(); i++) { // what has just come into the picture
			LockSupport.parkNanos(8_000_000);
			draw(moment);
		}
		CompletableFuture<NativeImage> read = new CompletableFuture<>();
		Screenshot.takeScreenshot(game.gameRenderer.mainRenderTarget(), read::complete);
		RenderSystem.getDevice().createCommandEncoder().submit();
		for (int i = 0; i < 20000 && !read.isDone(); i++) {
			RenderSystem.executePendingTasks();
			RenderSystem.getDevice().createCommandEncoder().submit();
			LockSupport.parkNanos(200_000);
		}
		if (!read.isDone()) {
			throw new AssertionError("the picture does not come back");
		}
		return read;
	}

	private static void draw(DeltaTracker moment) {
		Minecraft game = Minecraft.getInstance();
		game.level.update();
		game.gameRenderer.update(moment);
		game.gameRenderer.extract(moment, true);
		RenderSystem.executePendingTasks();
		game.gameRenderer.render();
		RenderSystem.getDevice().createCommandEncoder().submit();
		RenderSystem.getDynamicUniforms().reset();
		game.levelRenderer.endFrame();
	}
}
