package com.delversrealm.test.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;

/** A picture of every tick, and every sound with its tick and where it came from: tools/sound_film.py makes a film with sound out of it. */
final class SoundFilm implements SoundEventListener {
	private static int taken;

	private final ClientGameTestContext context;
	private final String scene;
	private final List<String> lines = new ArrayList<>();
	private final long started;

	private SoundFilm(ClientGameTestContext context, String scene) {
		this.context = context;
		this.scene = scene;
		this.started = context.computeOnClient(client -> client.level.getGameTime());
		lines.add(scene + "\t0\t0\t0"); // where each is heard from is taken off at once, as the camera moves
	}

	/** Begins before it does what is to be seen, and ends after so many ticks. */
	static void of(ClientGameTestContext context, TestServerContext server, String scene, Runnable does, int ticks, Consumer<MinecraftServer> every) {
		SoundFilm film = new SoundFilm(context, scene);
		context.runOnClient(client -> client.getSoundManager().addListener(film));
		does.run();
		while (film.now() < ticks) {
			server.runOnServer(every::accept);
			String name = "film_" + String.format("%05d", taken++);
			film.lines.add(name + "\t" + film.now());
			context.takeScreenshot(name);
		}
		context.runOnClient(client -> client.getSoundManager().removeListener(film));
		try {
			Files.write(Path.of("sounds_" + scene + ".tsv"), film.lines);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private int now() {
		return context.computeOnClient(client -> (int) (client.level.getGameTime() - started));
	}

	@Override
	public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
		Minecraft client = Minecraft.getInstance();
		Vec3 ear = client.gameRenderer.getMainCamera().position();
		lines.add(String.format(Locale.ROOT, "%d\t%s\t%s\t%.3f\t%.3f\t%.2f\t%.2f\t%.2f", client.level.getGameTime() - started, sound.getIdentifier(), sound.getSound().getLocation(), sound.getVolume(), sound.getPitch(),
				sound.getX() - ear.x, sound.getY() - ear.y, sound.getZ() - ear.z));
	}
}
