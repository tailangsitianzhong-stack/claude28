package com.fastest.test;

import com.fastest.client.Scene;
import com.fastest.client.Sounds;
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
import net.minecraft.client.CloudStatus;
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
 *   RACE_FILM=folder RACE_FILM_EVERY=1 RACE_FILM_FROM=0 RACE_FILM_TO=9999 (ticks)
 */
final class Film {
	private static final int FPS = 60;
	private static final int WIDTH = Steve.number("RACE_FILM_WIDE", 1920);
	private static final int HEIGHT = WIDTH * 9 / 16;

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

	private static final class Ear implements SoundEventListener {
		private final List<String> heard = new ArrayList<>();

		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			if (Scene.sounds() == null || sound.isLooping()) {
				return;
			}
			var from = Scene.ear(Sounds.due);
			Vec3 eye = from.eye();
			heard.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.1f\t%.1f\t%s", Sounds.due / 20, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ(), eye.x, eye.y, eye.z, from.yaw(), range,
					sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? "near" : "there"));
		}
	}

	static void film(ClientGameTestContext context, TestServerContext server, Path folder) {
		folder.toFile().mkdirs();
		int every = Steve.number("RACE_FILM_EVERY", 1);
		int from = Steve.number("RACE_FILM_FROM", 0);
		int to = Steve.number("RACE_FILM_TO", 9999);
		context.runOnClient(client -> client.options.gamma().set(0.6));
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		context.runOnClient(client -> client.options.cloudStatus().set(CloudStatus.FANCY));
		server.runCommand("execute as @p at @s run race start");
		context.waitFor(client -> Scene.plays() && Scene.clock() >= 0, 1600);
		System.out.println("[film] begins");

		Ear ear = new Ear();
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
		List<String> hums = new ArrayList<>();
		Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
		long start = System.nanoTime();
		int ticks = 0;
		int[] many = {0};
		int[] waited = {-99};
		int[] stood = {-1};
		Vec3[] last = {null};
		for (int i = 0; ; i++) {
			int due = i * 20 / FPS;
			float part = (i * 20 % FPS) / (float) FPS;
			context.runOnClient(client -> Scene.fixed = part); // or what the game draws in between is already in the next shot
			while (ticks < due) {
				context.waitTick();
				ticks++;
			}
			if (!context.computeOnClient(client -> Scene.plays())) {
				break;
			}
			int clock = context.computeOnClient(client -> Scene.clock());
			boolean wanted = i % every == 0 && clock >= from && clock < to;
			Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", i));
			if (wanted) {
				boolean cut = context.computeOnClient(client -> {
					Scene.stand(part);
					client.gameRenderer.update(new Moment(part), true);
					Vec3 eye = client.gameRenderer.getMainCamera().position();
					boolean far = last[0] == null || last[0].distanceTo(eye) > 5 * Math.min(every, 9) || many[0] - waited[0] > 8 && !Scene.near(part);
					last[0] = eye;
					if (stood[0] != Scene.stands()) {
						stood[0] = Scene.stands();
						far = true;
					}
					return far;
				});
				if (cut) {
					waited[0] = many[0];
					Steve.land(context, part);
				}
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
			hums.addAll(context.computeOnClient(client -> {
				List<String> now = new ArrayList<>();
				float t = Scene.time(part);
				var hears = Scene.ear(t);
				for (Sounds.Long one : Sounds.Long.values()) {
					Sounds.Hum hum = Scene.sounds().hum(one, t);
					Vec3 way = hum.at() == null ? Vec3.ZERO : hum.at().subtract(hears.eye());
					now.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.1f", t / 20, one, hum.volume(), hum.pitch(), way.x, way.y, way.z, hears.yaw()));
				}
				return now;
			}));
		}
		writing.forEach(CompletableFuture::join);
		context.runOnClient(client -> {
			Scene.fixed = -1;
			client.getSoundManager().removeListener(ear);
		});
		try {
			Files.write(folder.resolve("sounds.tsv"), ear.heard);
			Files.write(folder.resolve("hums.tsv"), hums);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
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

	private static void draw(Minecraft client, DeltaTracker moment) {
		client.gameRenderer.update(moment, true);
		client.gameRenderer.extract(moment, true);
		client.gameRenderer.render(moment, true);
	}
}
