package com.chaos.test;

import com.chaos.client.Director;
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
import java.util.function.DoubleFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Films one take picture by picture through the player's own eyes: they really walk and dig, only where they look is told to them.
 * Writes the pictures, the sounds (sounds.tsv) and what else the edit has to know of each picture (frames.tsv, marks.tsv).
 */
final class Film {
	static final int FPS = 60;
	static final int SLOW = FPS / 20;
	static final int WIDTH = Worlds.number("CHAOS_WIDE", 1440);
	static final int HEIGHT = WIDTH * 9 / 16;
	private static final int EVERY = Worlds.number("CHAOS_EVERY", 1);

	/** Where they look. */
	record View(double yaw, double pitch) {
		static View at(Vec3 eye, Vec3 what) {
			Vec3 way = what.subtract(eye);
			return new View(Math.toDegrees(Math.atan2(-way.x, way.z)), -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		}

		View and(double yaw, double pitch) {
			return new View(this.yaw + yaw, this.pitch + pitch);
		}
	}

	interface Look {
		View at(double seconds, Vec3 eye);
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

	private record Cue(double seconds, Runnable what) {}

	private record Blast(double seconds, double strong, double lasts) {}

	private final class Ear implements SoundEventListener {
		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			heard.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.1f\t%.1f\t%s", many / (double) FPS, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ(), eye.x, eye.y, eye.z, yaw, range,
					sound.isLooping() ? "loop" : sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? "near" : "there"));
		}
	}

	private final ClientGameTestContext context;
	private final Path folder;
	private final List<String> heard = new ArrayList<>();
	private final List<String> frames = new ArrayList<>();
	private final List<String> marks = new ArrayList<>();
	private final List<Cue> cues = new ArrayList<>();
	private final List<Blast> blasts = new ArrayList<>();
	private final Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
	private final Ear ear = new Ear();
	private final long start = System.nanoTime();
	private Vec3 eye = Vec3.ZERO;
	private double yaw = Double.NaN;
	private double pitch;
	private int many;

	Look look;
	/** How long the head needs to follow the eyes, in seconds. */
	double lag = 0.09;
	/** What is put right on the client after each tick, before it is seen. */
	Consumer<Minecraft> after = client -> {};
	/** Which way the feet go, wherever the eyes are; the eyes' way if it is not a number. */
	double walks = Double.NaN;
	/** What else is written down of each picture. */
	DoubleFunction<String> note = seconds -> "";

	Film(ClientGameTestContext context, Path folder, Look look) {
		this.context = context;
		this.folder = folder;
		this.look = look;
		folder.toFile().mkdirs();
		Director.seconds = 0;
		Director.films = true;
		aim(0);
		Worlds.land(context);
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
	}

	/** Something that happens then; in the order of time. */
	Film at(double seconds, Runnable what) {
		cues.add(new Cue(seconds, what));
		return this;
	}

	/** Something that throws the head about, in degrees at first. */
	Film shakes(double seconds, double strong, double lasts) {
		blasts.add(new Blast(seconds, strong, lasts));
		return this;
	}

	double now() {
		return many / (double) FPS;
	}

	Vec3 eye() {
		return eye;
	}

	private void aim(float part) {
		context.runOnClient(client -> {
			if (client.player == null) {
				return;
			}
			double t = now();
			Director.seconds = (float) t;
			eye = client.player.getEyePosition(part);
			View view = look.at(t, eye);
			if (Double.isNaN(yaw)) {
				yaw = view.yaw;
				pitch = view.pitch;
			}
			double follows = 1 - Math.exp(-1.0 / FPS / lag);
			yaw += Mth.wrapDegrees(view.yaw - yaw) * follows;
			pitch += (view.pitch - pitch) * follows;
			// a head is never quite still
			float seenYaw = (float) (yaw + 0.35 * Math.sin(t * 1.7) + 0.2 * Math.sin(t * 4.1 + 1));
			float seenPitch = (float) Math.clamp(pitch + 0.3 * Math.sin(t * 2.3 + 2) + 0.15 * Math.sin(t * 5.3), -89, 89);
			client.player.setYRot(seenYaw);
			client.player.yRotO = seenYaw;
			client.player.setXRot(seenPitch);
			client.player.xRotO = seenPitch;
			client.player.yHeadRot = client.player.yHeadRotO = seenYaw;
			double much = 0;
			for (Blast blast : blasts) {
				double age = t - blast.seconds;
				if (age >= 0) {
					much += blast.strong * Math.exp(-age / blast.lasts * 2.5);
				}
			}
			Director.shakeYaw = (float) (much * (Math.sin(t * 61) * 0.6 + Math.sin(t * 37 + 1) * 0.6));
			Director.shakePitch = (float) (much * (Math.sin(t * 53 + 2) * 0.6 + Math.sin(t * 29) * 0.6));
			Director.shakeRoll = (float) (much * (Math.sin(t * 43 + 4) * 0.7 + Math.sin(t * 23 + 2) * 0.5));
		});
	}

	void roll(double seconds) {
		while (now() < seconds - 1e-6) {
			while (!cues.isEmpty() && cues.getFirst().seconds <= now() + 1e-6) {
				cues.removeFirst().what.run();
			}
			if (!Double.isNaN(walks)) {
				context.runOnClient(client -> {
					if (client.player != null) {
						client.player.setYRot((float) walks);
					}
				});
			}
			context.waitTick();
			context.runOnClient(client -> {
				client.getToastManager().clear();
				after.accept(client);
			});
			for (int i = 0; i < SLOW; i++) {
				float part = i / (float) SLOW;
				aim(part);
				if (many % EVERY == 0) {
					Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", many));
					writing.add(context.computeOnClient(client -> picture(client, new Moment(part, 1.0f / SLOW)).thenAcceptAsync(image -> {
						try (image) {
							image.writeToFile(file);
						} catch (IOException e) {
							throw new UncheckedIOException(e);
						}
					})));
					while (writing.size() > 6) {
						writing.removeFirst().join();
					}
				}
				frames.add(String.format(Locale.ROOT, "%d\t%.2f\t%.2f\t%s", many, yaw, pitch, note.apply(now())));
				many++;
			}
		}
	}

	/** Something the edit has to know of. */
	void mark(String what) {
		marks.add(String.format(Locale.ROOT, "%d\t%s", many, what));
	}

	void end() {
		writing.forEach(CompletableFuture::join);
		context.runOnClient(client -> client.getSoundManager().removeListener(ear));
		Director.films = false;
		Director.PROPS.clear();
		Director.hands = Director.arm = 0;
		Director.lens = 1;
		Director.shakeYaw = Director.shakePitch = Director.shakeRoll = 0;
		try {
			Files.write(folder.resolve("sounds.tsv"), heard);
			Files.write(folder.resolve("frames.tsv"), frames);
			Files.write(folder.resolve("marks.tsv"), marks);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.printf(Locale.ROOT, "[film] %s: %d pictures, %.2f s each%n", folder.getFileName(), many, (System.nanoTime() - start) / 1e9 / Math.max(1, many));
	}

	private static CompletableFuture<NativeImage> picture(Minecraft client, DeltaTracker moment) {
		draw(client, moment);
		for (int i = 0; i < 25 && client.level != null && !client.levelRenderer.hasRenderedAllSections(); i++) { // what has just come into the picture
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
		client.gameRenderer.update(moment, client.level != null);
		client.gameRenderer.extract(moment, client.level != null);
		client.gameRenderer.render(moment, client.level != null);
	}
}
