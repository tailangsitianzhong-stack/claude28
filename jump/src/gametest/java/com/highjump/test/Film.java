package com.highjump.test;

import com.highjump.client.Director;
import com.highjump.client.Shot;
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
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Films one take picture by picture: between two pictures the game goes on by just as much as it should, however long drawing one takes.
 * Writes the pictures, the sounds (sounds.tsv) and how high the player was in each picture (frames.tsv); tools/edit.py makes the video of it.
 */
final class Film {
	static final int FPS = 60;
	static final int WIDTH = Worlds.number("JUMP_WIDE", 1080);
	static final int HEIGHT = WIDTH * 16 / 9;
	private static final int EVERY = Worlds.number("JUMP_EVERY", 1);

	/** What is seen: seconds since the last picture, seconds since the beginning, where the player is as told from the camera. */
	interface Look {
		Shot at(double step, double seconds, Vec3 me);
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

	private final class Ear implements SoundEventListener {
		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			Shot from = now;
			if (from == null) {
				return;
			}
			heard.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.1f\t%.1f\t%s", many / (double) FPS, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ(), from.eye().x, from.eye().y, from.eye().z, from.yaw(), range,
					sound.isLooping() ? "loop" : sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? "near" : "there"));
		}
	}

	private final ClientGameTestContext context;
	private final Path folder;
	private final List<String> heard = new ArrayList<>();
	private final List<String> frames = new ArrayList<>();
	private final List<String> marks = new ArrayList<>();
	private final Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
	private final Ear ear = new Ear();
	private final long start = System.nanoTime();
	private Shot now;
	private int many;

	/** What the camera does; may be changed between two rolls. */
	Look look;
	/** What is put right after each tick, before it is seen. */
	java.util.function.Consumer<Minecraft> after = client -> {};
	/** Pictures a tick: 3 is as fast as the game, 6 half as fast, 1 three times as fast. */
	int slow = FPS / 20;
	/** The floor from which the height is counted, over that of the platform. */
	double floor;

	Film(ClientGameTestContext context, Path folder, Look look) {
		this.context = context;
		this.folder = folder;
		this.look = look;
		folder.toFile().mkdirs();
		aim(0, 0);
		Worlds.land(context);
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
	}

	private void aim(double step, float part) {
		now = context.computeOnClient(client -> {
			Vec3 me = client.player.getPosition(part);
			Vec3 zero = Stage.point(0, 0, 0);
			return look.at(step, many / (double) FPS, new Vec3(zero.z - me.z, me.y - zero.y, me.x - zero.x));
		});
		Shot shot = now;
		Director.shots = partial -> shot;
	}

	void roll(int ticks) {
		for (int tick = 0; tick < ticks; tick++) {
			context.waitTick();
			context.runOnClient(after::accept);
			for (int i = 0; i < slow; i++) {
				float part = i / (float) slow;
				aim(1.0 / FPS, part);
				if (many % EVERY == 0) {
					Path file = folder.resolve(String.format(Locale.ROOT, "%05d.png", many));
					writing.add(context.computeOnClient(client -> picture(client, new Moment(part, 1.0f / slow)).thenAcceptAsync(image -> {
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
				double high = context.computeOnClient(client -> client.player.getRootVehicle().getPosition(part).y) - Stage.FLOOR - floor;
				frames.add(String.format(Locale.ROOT, "%d\t%.4f", many, high));
				many++;
			}
		}
	}

	/** From here on the height counts: written down for the edit. */
	void counts() {
		marks.add(String.format(Locale.ROOT, "%d\tcounts", many));
	}

	/** Something the edit has to know of. */
	void mark(String what) {
		marks.add(String.format(Locale.ROOT, "%d\t%s", many, what));
	}

	void end() {
		writing.forEach(CompletableFuture::join);
		context.runOnClient(client -> client.getSoundManager().removeListener(ear));
		Director.shots = null;
		try {
			Files.write(folder.resolve("sounds.tsv"), heard);
			Files.write(folder.resolve("frames.tsv"), frames);
			Files.write(folder.resolve("marks.tsv"), marks);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		double high = frames.stream().mapToDouble(line -> Double.parseDouble(line.split("\t")[1])).max().orElse(0);
		System.out.printf(Locale.ROOT, "[film] %s: %.2f blocks, %d pictures, %.2f s each%n", folder.getFileName(), high, many, (System.nanoTime() - start) / 1e9 / Math.max(1, many));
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
