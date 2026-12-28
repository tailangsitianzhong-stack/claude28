package com.laserdodge.client;

import com.laserdodge.Payloads;
import com.laserdodge.Square;
import com.laserdodge.Wave;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;

/** The player's side: the waves move here, and here it is decided whether they hit, from the very places at which they are drawn. */
public final class LaserDodgeClient implements ClientModInitializer {
	/** A wave and how many ticks old it is. */
	public static final class Coming {
		public final Wave wave;
		public int age;
		private boolean spent;

		private Coming(Wave wave) {
			this.wave = wave;
		}
	}

	static final List<Coming> WAVES = new ArrayList<>();
	static Square square;
	/** The game that is over: what is still on its way flies on and hits nobody. */
	private static boolean over = true;
	/** Ticks for which one still sees from behind what has happened. */
	private static final int LOOKS_ON = 45;
	private static CameraType cameraBefore;
	private static int looksOn;
	private static AABB before;

	/** How often something has hit, ever; the tests look at it. */
	private static int hits;

	public static int hits() {
		return hits;
	}

	public static List<Coming> waves() {
		return List.copyOf(WAVES);
	}

	public static Square square() {
		return over ? null : square;
	}

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Game.TYPE, (payload, context) -> payload.square().ifPresentOrElse(s -> begin(context.client(), s), () -> end(context.client())));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Launch.TYPE, (payload, context) -> WAVES.add(new Coming(payload.wave())));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			end(client);
			cameraBack(client);
			WAVES.clear();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(LaserDodgeClient::tick);
		LaserView.init();
	}

	private static void begin(Minecraft client, Square where) {
		WAVES.clear();
		square = where;
		before = null;
		looksOn = 0;
		if (cameraBefore == null) {
			cameraBefore = client.options.getCameraType();
		}
		over = false;
		client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
	}

	private static void end(Minecraft client) {
		if (!over) {
			looksOn = LOOKS_ON;
		}
		over = true;
	}

	private static void cameraBack(Minecraft client) {
		if (cameraBefore != null) {
			client.options.setCameraType(cameraBefore);
			cameraBefore = null;
		}
	}

	private static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || square == null || client.isPaused()) {
			return;
		}
		if (looksOn > 0 && --looksOn == 0) {
			cameraBack(client);
		}
		// from where the last picture of the last tick showed the player to where that of this one will
		AABB now = square.inside(player.getBoundingBox());
		AABB was = before == null || before.getCenter().distanceTo(now.getCenter()) > 3.0 ? now : before;
		before = now;
		for (Coming coming : WAVES) {
			if (!over && !coming.spent && coming.wave.hits(was, now, coming.age)) {
				coming.spent = true;
				hits++;
				ClientPlayNetworking.send(new Payloads.Hit(coming.wave.id()));
			}
			coming.age++;
		}
		WAVES.removeIf(coming -> coming.age > coming.wave.lasts());
	}
}
