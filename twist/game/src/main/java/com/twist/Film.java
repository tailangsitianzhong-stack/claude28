package com.twist;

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

/** Films picture by picture: so many for each tick of the game, however long the machine needs for them. */
final class Film {
	private static final int EVERY = Twist.number("TWIST_EVERY", 1);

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
	private int ticks;
	/** Pictures for each tick: 3 is as fast as in life at 60 pictures a second. */
	int per = 3;
	/** Null: through the player's own eyes. */
	Camera camera;
	/** Moves the mouse before every picture. */
	Consumer<Double> mouse = t -> {};

	Film(Stage stage, String name) {
		this.stage = stage;
		folder = Path.of(Twist.word("TWIST_OUT", "out"), name);
		folder.toFile().mkdirs();
	}

	/** Seconds in the game since the film began. */
	double now() {
		return ticks / 20.0;
	}

	/** Lets the game run that long; plays is what the player does in each tick. */
	void roll(double seconds, Consumer<Double> plays) {
		stage.together(true);
		double end = now() + seconds;
		while (now() < end - 1e-6) {
			double t = now();
			stage.game(() -> plays.accept(t));
			stage.tick();
			ticks++;
			for (int i = 0; i < per; i++) {
				float part = i / (float) per;
				int k = many++;
				double at = t + part / 20;
				if (k % EVERY != 0) {
					stage.game(() -> mouse.accept(at));
					seen(k, at);
					continue;
				}
				Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", k));
				float step = 1f / per;
				writing.add(stage.game(() -> {
					mouse.accept(at);
					Eye.now = camera == null ? null : camera.at(at, part);
					for (int w = 0; k == 0 && w < 80; w++) { // until all of the land is there
						draw(new Moment(part, 0));
						LockSupport.parkNanos(15_000_000);
					}
					return picture(new Moment(part, step));
				}).thenAcceptAsync(image -> {
					try (image) {
						image.writeToFile(file);
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
				}));
				seen(k, at);
				while (writing.size() > 8) {
					writing.removeFirst().join();
				}
			}
		}
	}

	/** When each picture is, and where he looks in it. */
	private void seen(int k, double at) {
		notes.add(String.format(Locale.ROOT, "%d\tpicture\t%.4f\t%.2f\t%.2f\t%.3f\t%.3f", k, at, Minecraft.getInstance().player.getYRot(), Minecraft.getInstance().player.getXRot(), Minecraft.getInstance().player.getX(), Minecraft.getInstance().player.getZ()));
	}

	/** One picture of what is there now. */
	void still(String name, Eye eye, float part) {
		Path file = folder.resolve(name + ".png");
		stage.game(() -> {
			Eye.now = eye;
			for (int i = 0; i < 40; i++) { // until all of the land is there
				draw(new Moment(part, 1f / 3));
				LockSupport.parkNanos(20_000_000);
			}
			return picture(new Moment(part, 1f / 3));
		}).thenAccept(image -> {
			try (image) {
				image.writeToFile(file);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}).join();
	}

	void note(String what) {
		synchronized (notes) {
			notes.add(String.format(Locale.ROOT, "%d\t%s", many, what));
		}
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
		System.out.printf(Locale.ROOT, "[twist] %s: %d pictures, %.2f s each%n", folder.getFileName(), many, (System.nanoTime() - start) / 1e9 / Math.max(1, many) * EVERY);
	}

	private static CompletableFuture<NativeImage> picture(DeltaTracker moment) {
		Minecraft game = Minecraft.getInstance();
		draw(moment);
		for (int i = 0; i < 100 && !game.levelRenderer.hasRenderedAllSections(); i++) { // what has just come into the picture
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
