package com.delversrealm.client;

import com.delversrealm.network.ShakePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** The view trembles when the ground does; less or not at all if the player has turned the distortion effects down. */
public final class ScreenShake {
	private static float strength;
	private static int length;
	private static int age;

	private ScreenShake() {}

	static void init() {
		ClientPlayNetworking.registerGlobalReceiver(ShakePayload.TYPE, (shake, context) -> {
			if (left(0.0f) <= shake.strength()) { // a weaker one does not end a stronger one
				strength = shake.strength();
				length = Math.max(1, shake.ticks());
				age = 0;
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.isPaused()) {
				age++;
			}
		});
	}

	private static float left(float partialTick) {
		float share = length == 0 ? 0.0f : 1.0f - (age + partialTick) / length;
		return share <= 0.0f ? 0.0f : strength * share;
	}

	/** By how many degrees to turn the view up or down, or to the side. */
	public static float turn(float partialTick, boolean sideways) {
		float left = left(partialTick);
		if (left <= 0.0f) {
			return 0.0f;
		}
		float t = age + partialTick;
		float wave = sideways ? Mth.sin(t * 2.3f) + 0.5f * Mth.sin(t * 4.1f + 1.0f) : Mth.sin(t * 2.9f + 0.7f) + 0.5f * Mth.sin(t * 5.3f);
		return wave * left * 0.7f * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
	}
}
