package com.budgetelytra.test;

import com.budgetelytra.client.Scene;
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
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Films the scene picture by picture: between two pictures the game goes on by just as much as it
 * should, however long drawing one takes. The sounds are written down, to be mixed afterwards by tools/film_sound.py.
 *
 *   BUDGET_FILM=folder BUDGET_FILM_EVERY=1 BUDGET_FILM_FROM=0 BUDGET_FILM_TO=9999 (ticks)
 */
final class BudgetFilm {
	private static final int FPS = 60;
	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;

	private BudgetFilm() {}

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

	private static final class Ear implements SoundEventListener {
		private final List<String> heard = new ArrayList<>();
		private double now;

		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
			Vec3 eye = camera.position();
			heard.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.1f\t%.1f\t%s", now, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ(), eye.x, eye.y, eye.z, camera.yRot(), range,
					sound.isLooping() ? "loop" : sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? "near" : "there"));
		}
	}

	static void film(ClientGameTestContext context, TestServerContext server, Path folder) {
		folder.toFile().mkdirs();
		int every = BudgetTest.number("BUDGET_FILM_EVERY", 1);
		int from = BudgetTest.number("BUDGET_FILM_FROM", 0);
		int to = BudgetTest.number("BUDGET_FILM_TO", 9999);
		context.runOnClient(client -> client.options.gamma().set(0.6));
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		// once without, so that all of the land has been seen and is there
		server.runCommand("execute as @p at @s run budget start");
		context.waitFor(client -> Scene.plays());
		context.waitFor(client -> !Scene.plays(), 3000);
		context.waitTicks(20);
		server.runCommand("execute as @p at @s run budget start");
		context.waitFor(client -> Scene.plays() && Scene.clock() >= 0, 400);

		Ear ear = new Ear();
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
		List<String> where = new ArrayList<>();
		Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
		long start = System.nanoTime();
		int ticks = 0;
		int many = 0;
		Vec3[] last = {null};
		for (int i = 0; ; i++) {
			int due = i * 20 / FPS;
			ear.now = i / (double) FPS;
			while (ticks < due) {
				context.waitTick();
				ticks++;
			}
			if (!context.computeOnClient(client -> Scene.plays())) {
				break;
			}
			float part = (i * 20 % FPS) / (float) FPS;
			double seconds = i / (double) FPS;
			int clock = context.computeOnClient(client -> Scene.clock());
			boolean wanted = i % every == 0 && clock >= from && clock < to;
			Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", i));
			if (wanted) {
				writing.add(context.computeOnClient(client -> picture(client, new Moment(part), last).thenAcceptAsync(image -> {
					try (image) {
						image.writeToFile(file);
					} catch (IOException e) {
						throw new UncheckedIOException(e);
					}
				})));
				many++;
				while (writing.size() > 6) {
					writing.removeFirst().join();
				}
			}
			where.add(context.computeOnClient(client -> String.format(Locale.ROOT, "%.4f\t%d\t%.2f", seconds, clock, client.gameRenderer.getMainCamera().position().y)));
		}
		writing.forEach(CompletableFuture::join);
		context.runOnClient(client -> client.getSoundManager().removeListener(ear));
		try {
			Files.write(folder.resolve("sounds.tsv"), ear.heard);
			Files.write(folder.resolve("where.tsv"), where);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.printf(Locale.ROOT, "[film] %d pictures, %.2f s each, %d ticks%n", many, (System.nanoTime() - start) / 1e9 / Math.max(1, many), ticks);
	}

	private static CompletableFuture<NativeImage> picture(Minecraft client, DeltaTracker moment, Vec3[] last) {
		draw(client, moment);
		Vec3 eye = client.gameRenderer.getMainCamera().position();
		if (last[0] == null || last[0].distanceTo(eye) > 6) { // a cut: what is seen from there has to be looked for first
			for (int i = 0; i < 12; i++) {
				LockSupport.parkNanos(40_000_000);
				draw(client, moment);
			}
		}
		last[0] = eye;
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

	private static void draw(Minecraft client, DeltaTracker moment) {
		client.gameRenderer.update(moment, true);
		client.gameRenderer.extract(moment, true);
		client.gameRenderer.render(moment, true);
	}
}
