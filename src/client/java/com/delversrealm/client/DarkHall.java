package com.delversrealm.client;

import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.HolyFlame;
import com.delversrealm.enemy.LightEater;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** How dark it is around the {@link LightEater}: more so the less of him is left, and less so near a holy fire or for whoever carries one. */
public final class DarkHall {
	/** What is taken from the light on everything, by his phase. */
	private static final float[] DARKNESS = {0.0f, 0.17f, 0.24f, 0.28f};
	private static final double REACHES = 40.0;
	/** What is left of the darkness for whoever carries a flame, and in the light of a stand. */
	private static final float CARRYING = 0.55f;
	private static final float LIT = 0.35f;
	private static final double FADES = 5.0;
	/** Of the way to go, in every tick. */
	private static final float CREEPS = 0.07f;

	private static float dark;
	private static float darkBefore;

	private DarkHall() {}

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(DarkHall::tick);
	}

	private static void tick(Minecraft client) {
		darkBefore = dark;
		LocalPlayer player = client.player;
		if (client.level == null || player == null) {
			dark = darkBefore = 0.0f;
			return;
		}
		float wanted = 0.0f;
		float left = 1.0f;
		for (Entity e : client.level.entitiesForRendering()) {
			if (e instanceof LightEater eater && eater.isAlive() && eater.distanceTo(player) < REACHES) {
				wanted = Math.max(wanted, DARKNESS[Math.clamp(eater.dark(), 0, 3)]);
			} else if (e instanceof HolyFlame flame && !flame.isFading() && flame.carrier() == player) {
				left = Math.min(left, CARRYING);
			} else if (e instanceof FirePlace place && place.isLit()) {
				Vec3 way = place.position().subtract(player.position());
				double outside = Math.max(0.0, way.horizontalDistance() - place.radius());
				left = Math.min(left, (float) Mth.clampedLerp(outside / FADES, LIT, 1.0));
			}
		}
		dark += (wanted * left - dark) * CREEPS;
		if (Math.abs(dark) < 0.001f) {
			dark = 0.0f;
		}
	}

	/** What to take from the brightness of everything, from 0 to 1. */
	public static float amount(float partialTick) {
		return Mth.lerp(partialTick, darkBefore, dark);
	}
}
