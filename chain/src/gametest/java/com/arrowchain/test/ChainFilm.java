package com.arrowchain.test;

import com.arrowchain.client.Scene;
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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Plays the scene with a player who fights, and films it picture by picture: between two pictures the game goes on by just as much as it
 * should, however long drawing one takes. The sounds are written down, to be mixed afterwards by tools/film_sound.py.
 *
 *   CHAIN_FILM=folder CHAIN_FILM_EVERY=1 CHAIN_FILM_FROM=0 CHAIN_FILM_TO=9999 (ticks)
 */
final class ChainFilm {
	private static final int FPS = 60;
	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;

	private ChainFilm() {}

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

	private static int number(String name, int otherwise) {
		return System.getenv(name) == null ? otherwise : Integer.parseInt(System.getenv(name));
	}

	static void film(ClientGameTestContext context, TestServerContext server, Path folder) {
		folder.toFile().mkdirs();
		int every = number("CHAIN_FILM_EVERY", 1);
		int from = number("CHAIN_FILM_FROM", 0);
		int to = number("CHAIN_FILM_TO", 9999);
		context.runOnClient(client -> {
			steve(client);
			System.out.println("[film] skin " + client.player.getSkin().body().texturePath() + " " + client.player.getSkin().model());
			client.options.gamma().set(0.8);
		});
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		for (String wears : new String[] {"weapon.mainhand with iron_sword", "weapon.offhand with shield", "armor.head with iron_helmet", "armor.chest with iron_chestplate",
				"armor.legs with iron_leggings", "armor.feet with iron_boots"}) {
			server.runCommand("item replace entity @p " + wears);
		}
		// once without, so that all of the land has been seen and is there
		server.runCommand("execute as @p at @s run chain start");
		context.waitFor(client -> Scene.plays());
		context.waitFor(client -> !Scene.plays(), 2000);
		server.runCommand("tp @p @p");
		server.runCommand("execute as @p at @s run chain start");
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
				int t = context.computeOnClient(client -> Scene.clock());
				play(context, t);
				context.waitTick();
				ticks++;
			}
			if (!context.computeOnClient(client -> Scene.plays())) {
				break;
			}
			float part = (i * 20 % FPS) / (float) FPS;
			double seconds = i / (double) FPS;
			int clock = context.computeOnClient(client -> Scene.clock());
			context.runOnClient(client -> aim(client, seconds, part));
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

	/** Whoever plays looks like Steve. */
	private static void steve(Minecraft client) {
		try {
			var all = net.minecraft.client.resources.DefaultPlayerSkin.class.getDeclaredField("DEFAULT_SKINS");
			all.setAccessible(true);
			for (var skin : (net.minecraft.world.entity.player.PlayerSkin[]) all.get(null)) {
				if (skin.body().texturePath().getPath().endsWith("wide/steve.png")) {
					var info = client.getConnection().getPlayerInfo(client.player.getUUID());
					var looks = info.getClass().getDeclaredField("skinLookup");
					looks.setAccessible(true);
					looks.set(info, (java.util.function.Supplier<?>) () -> skin);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static int struck;
	private static boolean closer;
	private static boolean back;

	/** The keys: closer, from side to side, the shield up while it aims, in for two blows, and out of the way of the last arrow. */
	private static void play(ClientGameTestContext context, int t) {
		var input = context.getInput();
		hold(input, o -> o.keyUp, t, 4, 19, 26, 29);
		hold(input, o -> o.keySprint, t, 42, 47);
		hold(input, o -> o.keyRight, t, 11, 18, 33, 39, 59, 63);
		hold(input, o -> o.keyLeft, t, 21, 27, 46, 49, 71, 84);
		// into reach and no further
		double far = context.computeOnClient(client -> client.level.getEntity(-7000) instanceof Entity foe ? foe.position().subtract(client.player.position()).horizontalDistance() : 9.0);
		boolean on = t >= 42 && t < 51 && far > 3.5 || t >= 57 && t < 68 && far > 3.1;
		boolean off = t >= 42 && t < 70 && far < 2.2 || t >= 70 && t < 74;
		if (on != closer) {
			closer = on;
			if (on) {
				input.holdKey(o -> o.keyUp);
			} else {
				input.releaseKey(o -> o.keyUp);
			}
		}
		if (off != back) {
			back = off;
			if (off) {
				input.holdKey(o -> o.keyDown);
			} else {
				input.releaseKey(o -> o.keyDown);
			}
		}
		hold(input, o -> o.keyUse, t, 29, 41);
		hold(input, o -> o.keyJump, t, 44, 46, 73, 75);
		if (t < struck) {
			struck = 0;
		}
		// as soon as it can be reached and the sword is ready
		boolean can = t > 46 && t < 74 && t - struck > 12 && context.computeOnClient(client -> client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
				&& hit.getEntity().getId() == -7000 && (client.player.onGround() || client.player.getDeltaMovement().y < -0.1));
		if (can) {
			struck = t;
			input.pressKey(o -> o.keyAttack);
			System.out.println("[film] strikes at " + t);
		}
	}

	private static void hold(net.fabricmc.fabric.api.client.gametest.v1.TestInput input, java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key, int t, int... spans) {
		for (int i = 0; i < spans.length; i += 2) {
			if (t == spans[i]) {
				input.holdKey(key);
			}
			if (t == spans[i + 1]) {
				input.releaseKey(key);
			}
		}
	}

	private static final Deque<float[]> SEEN = new ArrayDeque<>();
	private static final java.util.Random CHANCE = new java.util.Random(26);
	private static float yaw;
	private static float pitch;
	private static float yawSpeed;
	private static float pitchSpeed;
	private static float offYaw;
	private static float offPitch;
	private static double anew;
	private static boolean moves;

	/** The mouse in somebody's hand: sees late, then is quickly there or a little too far, rests, and is never quite on it. */
	private static void aim(Minecraft client, double seconds, float part) {
		LocalPlayer player = client.player;
		Entity foe = client.level.getEntity(-7000);
		if (foe == null || Scene.directs()) {
			return;
		}
		float t = Scene.clock() - 1 + part;
		Vec3 at = foe.getPosition(part).add(0, 1.2, 0);
		Entity arrow = client.level.getEntity(-7100);
		if (arrow != null && t > 39 && t < 45) { // a glance at the one that has just missed
			at = at.lerp(arrow.getPosition(part), 0.5);
		}
		Vec3 way = at.subtract(player.getEyePosition(part));
		if (seconds >= anew) {
			anew = seconds + 0.35 + CHANCE.nextDouble() * 0.6;
			float much = t > 44 && t < 70 ? 0.5f : 1.0f; // more careful when it matters
			offYaw = (float) CHANCE.nextGaussian() * 2.6f * much;
			offPitch = (float) CHANCE.nextGaussian() * 1.6f * much;
		}
		float wants = (float) Math.toDegrees(Math.atan2(-way.x, way.z)) + offYaw;
		float high = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) + offPitch;
		if (seconds == 0) { // looking elsewhere at first
			yaw = wants + 24;
			pitch = high + 7;
			yawSpeed = pitchSpeed = 0;
			SEEN.clear();
		}
		SEEN.add(new float[] {wants, high});
		float[] seen = SEEN.size() > 7 ? SEEN.removeFirst() : new float[] {yaw, pitch};
		float left = Mth.wrapDegrees(seen[0] - yaw);
		float up = seen[1] - pitch;
		float far = (float) Math.hypot(left, up);
		moves = far > 2.6f || moves && far > 0.5f;
		float step = 1.0f / FPS;
		float pull = moves ? 210 : 0;
		float holds = moves ? 21 : 26;
		yawSpeed += (left * pull - yawSpeed * holds) * step;
		pitchSpeed += (up * pull * 0.8f - pitchSpeed * holds) * step;
		yaw += yawSpeed * step;
		pitch += pitchSpeed * step;
		player.setYRot(yaw);
		player.setXRot(pitch);
		player.yRotO = yaw;
		player.xRotO = pitch;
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
