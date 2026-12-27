package com.delversrealm.test.client;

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
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Films a scene picture by picture: between two pictures the game goes on by just as much as it should, however long
 * drawing one takes, so that the film is smooth on any computer.
 */
public final class Film {
	private Film() {}

	/** Where the camera is, or null when nothing is filmed. */
	public static volatile View view;

	static final int FPS = number("DR_FILM_FPS", 30);
	private static final int WIDTH = number("DR_FILM_WIDTH", 1280);
	private static final int HEIGHT = WIDTH * 9 / 16;
	/** Only every so many pictures, to look at a scene quickly. */
	private static final int EVERY = number("DR_FILM_EVERY", 1);

	static int number(String name, int otherwise) {
		String value = System.getenv(name);
		return value == null || value.isEmpty() ? otherwise : Integer.parseInt(value);
	}

	/** Degrees, and the height of the picture in degrees. */
	public record View(Vec3 eye, float yaw, float pitch, double roll, double fov) {
		static View at(Vec3 eye, Vec3 at, double roll, double fov) {
			Vec3 way = at.subtract(eye);
			return new View(eye, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), roll, fov);
		}

		/** A camera in somebody's hands, or shaken by a blow. */
		View shaken(double seconds, double much) {
			double a = Math.sin(seconds * 7.1) + 0.6 * Math.sin(seconds * 13.7 + 1.0) + 0.4 * Math.sin(seconds * 31.0 + 2.0);
			double b = Math.sin(seconds * 6.3 + 0.5) + 0.6 * Math.sin(seconds * 15.1 + 2.0) + 0.4 * Math.sin(seconds * 29.0);
			return new View(eye, yaw + (float) (a * much), pitch + (float) (b * much), roll + a * much * 0.5, fov);
		}
	}

	record Moment(float part) implements DeltaTracker {
		@Override
		public float getGameTimeDeltaTicks() {
			return part;
		}

		@Override
		public float getGameTimeDeltaPartialTick(boolean runsNormally) {
			return part;
		}

		@Override
		public float getRealtimeDeltaTicks() {
			return part;
		}
	}

	/** What the game plays while a scene is filmed: when it is heard in the film, what, how loud, how high, where, and where the camera is. */
	static final class Ear implements SoundEventListener {
		final List<String> heard = new ArrayList<>();
		volatile double now;

		@Override
		public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
			View from = view;
			if (from == null) { // filmed out of the eyes of the player
				var player = Minecraft.getInstance().player;
				from = player == null ? new View(new Vec3(sound.getX(), sound.getY(), sound.getZ()), 0.0f, 0.0f, 0.0, 70.0) : new View(player.getEyePosition(), player.getYRot(), 0.0f, 0.0, 70.0);
			}
			heard.add(String.format(Locale.ROOT, "%.4f\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.2f\t%.1f\t%s", now, sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
					sound.getX(), sound.getY(), sound.getZ(), from.eye.x, from.eye.y, from.eye.z, from.yaw,
					sound.isLooping() ? "loop" : sound.isRelative() || sound.getAttenuation() == SoundInstance.Attenuation.NONE ? "near" : "there"));
		}
	}

	/** The pace at which the game gets to certain ticks at certain times of the film: second, tick, second, tick... */
	static DoubleFunction<Double> through(double... marks) {
		return t -> {
			int i = 0;
			while (i + 4 < marks.length && t >= marks[i + 2] - 1.0e-6) {
				i += 2;
			}
			return (marks[i + 3] - marks[i + 1]) / (marks[i + 2] - marks[i]) / 20.0;
		};
	}

	/** How much of the tick has gone by in the picture that is taken next. */
	private static float partial;
	private static Vec3 followed;

	/** Where the player is, for a camera that comes after them a little late. */
	static Vec3 hero(ClientGameTestContext context, double seconds) {
		Vec3 now = context.computeOnClient(client -> client.player.getPosition(partial));
		followed = seconds == 0.0 || followed == null ? now : followed.lerp(now, 1.0 - Math.pow(0.0008, 1.0 / FPS));
		return followed;
	}

	/** Lets everything be drawn that is seen from there. */
	static void look(ClientGameTestContext context, View from) {
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		view = from;
		context.waitTicks(20);
	}

	/** Slowly away, slowly to rest. */
	static double ease(double x) {
		x = Math.clamp(x, 0.0, 1.0);
		return x * x * (3.0 - 2.0 * x);
	}

	/** Quickly at first. */
	static double out(double x) {
		return 1.0 - Math.pow(1.0 - Math.clamp(x, 0.0, 1.0), 3.0);
	}

	/** A smooth way through some places, x from 0 to 1. */
	static Vec3 way(double x, Vec3... places) {
		double at = Math.clamp(x, 0.0, 1.0) * (places.length - 1);
		int i = Math.min((int) at, places.length - 2);
		double t = at - i;
		Vec3 b = places[i];
		Vec3 c = places[i + 1];
		Vec3 a = i > 0 ? places[i - 1] : b.scale(2.0).subtract(c);
		Vec3 d = i + 2 < places.length ? places[i + 2] : c.scale(2.0).subtract(b);
		return b.scale(2.0).add(c.subtract(a).scale(t)).add(a.scale(2.0).subtract(b.scale(5.0)).add(c.scale(4.0)).subtract(d).scale(t * t))
				.add(b.scale(3.0).subtract(a).subtract(c.scale(3.0)).add(d).scale(t * t * t)).scale(0.5);
	}

	/** As {@link #shoot}, after everything seen in its first picture is there. */
	static void settled(ClientGameTestContext context, String name, double seconds, DoubleFunction<Double> pace, DoubleFunction<View> camera, IntConsumer each) {
		look(context, camera.apply(0.0));
		context.waitTicks(20);
		shoot(context, name, seconds, pace, camera, each);
	}

	/**
	 * @param seconds how long it takes in the film
	 * @param pace    how fast the game goes at a time of the film; 1 is as it is played
	 * @param camera  the view at a time of the film
	 * @param each    what happens on the server before the so-manieth tick
	 */
	static void shoot(ClientGameTestContext context, String name, double seconds, DoubleFunction<Double> pace, DoubleFunction<View> camera, IntConsumer each) {
		Path folder = Path.of(System.getenv("DR_FILM_OUT"), name);
		context.runOnClient(client -> {
			client.options.hideGui = true;
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		int pictures = (int) Math.ceil(seconds * FPS);
		double game = 0.0;
		int ticks = 0;
		long start = System.nanoTime();
		long since = context.computeOnClient(client -> client.level.getGameTime());
		Deque<CompletableFuture<Void>> writing = new ArrayDeque<>();
		folder.toFile().mkdirs();
		Ear ear = new Ear();
		view = camera.apply(0.0);
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
		for (int i = 0; i < pictures; i++) {
			double now = i / (double) FPS;
			ear.now = now;
			while (ticks < (int) (game + 1.0e-6)) {
				each.accept(ticks++);
				context.waitTick();
			}
			float part = (float) Math.max(0.0, game - (int) (game + 1.0e-6));
			partial = part;
			view = camera.apply(now);
			if (i % EVERY == 0) {
				Path file = folder.resolve(String.format(Locale.ROOT, "%04d.png", i / EVERY));
				writing.add(context.computeOnClient(client -> picture(client, new Moment(part), file)));
				while (writing.size() > 6) {
					writing.removeFirst().join();
				}
			}
			game += pace.apply(now) * 20.0 / FPS;
		}
		context.runOnClient(client -> client.getSoundManager().removeListener(ear));
		view = null;
		try {
			Files.write(folder.resolve("sounds.tsv"), ear.heard);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		writing.forEach(CompletableFuture::join);
		System.out.printf(Locale.ROOT, "[film] %s: %d pictures, %.2f s each, %d ticks, the game went on by %d%n", name, pictures / EVERY,
				(System.nanoTime() - start) / 1e9 / pictures * EVERY, ticks, context.computeOnClient(client -> client.level.getGameTime()) - since);
	}

	/** The screenshots of the test API wait for the graphics card, and the game goes on meanwhile; this one does not. */
	private static CompletableFuture<Void> picture(Minecraft client, DeltaTracker moment, Path file) {
		return taken(client, moment).thenAcceptAsync(image -> {
			try (image) {
				image.writeToFile(file);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
	}

	static CompletableFuture<NativeImage> taken(Minecraft client, DeltaTracker moment) {
		int width = client.getWindow().getWidth();
		int height = client.getWindow().getHeight();
		client.getWindow().setWidth(WIDTH);
		client.getWindow().setHeight(HEIGHT);
		client.getMainRenderTarget().resize(WIDTH, HEIGHT);
		client.gameRenderer.update(moment, true); // without it the camera is still where it was at the last tick
		client.gameRenderer.extract(moment, true);
		client.gameRenderer.render(moment, true);
		CompletableFuture<NativeImage> read = new CompletableFuture<>();
		Screenshot.takeScreenshot(client.getMainRenderTarget(), read::complete);
		GL11.glFinish();
		for (int i = 0; i < 5000 && !read.isDone(); i++) {
			RenderSystem.executePendingTasks();
			LockSupport.parkNanos(200_000);
		}
		client.getWindow().setWidth(width);
		client.getWindow().setHeight(height);
		client.getMainRenderTarget().resize(width, height);
		if (!read.isDone()) {
			throw new AssertionError("the picture does not come back");
		}
		return read;
	}
}
