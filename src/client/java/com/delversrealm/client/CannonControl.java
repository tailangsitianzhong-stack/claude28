package com.delversrealm.client;

import com.delversrealm.dungeon.ClockCannon;
import com.delversrealm.network.CannonPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;

/** Whoever sits on a {@link ClockCannon} fires it with the attack key or the use key, held down or not. */
final class CannonControl {
	/** The key with which one got on it does not fire before it was let go. */
	private static boolean ready;
	private static boolean clicked;
	private static int since;

	private CannonControl() {}

	static void init() {
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
			boolean gunner = player.getVehicle() instanceof ClockCannon;
			clicked |= gunner && clicks > 0;
			return gunner;
		});
		ClientTickEvents.END_CLIENT_TICK.register(CannonControl::tick);
	}

	private static void tick(Minecraft client) {
		since++;
		if (client.player == null || !(client.player.getVehicle() instanceof ClockCannon cannon)) {
			ready = false;
			clicked = false;
			return;
		}
		boolean pressed = client.screen == null && (clicked || client.options.keyAttack.isDown() || client.options.keyUse.isDown());
		if (!pressed) {
			ready = true;
		} else if (ready && since >= 3 && cannon.shotTicks(0.0f) >= ClockCannon.RELOAD - 2) {
			since = 0;
			clicked = false;
			ClientPlayNetworking.send(new CannonPayload());
		}
	}
}
