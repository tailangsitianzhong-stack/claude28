package com.laserdodge.client;

import com.laserdodge.LaserDodge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

/** All sounds are the player's own; nobody else hears them. Made by tools/gen_laser_sounds.py. */
final class Sounds {
	static final SoundEvent COUNT = of("count"), GO = of("go"), LAUNCH = of("launch"), PASS = of("pass"), NET = of("net"), SPIN = of("spin"), CHARGE = of("charge"), FIRE = of("fire"), DODGE = of("dodge"),
			LEVEL = of("level"), LAST = of("last"), HIT = of("hit"), OUT = of("out"), CLEAR = of("clear"), STRETCH = of("stretch"), POP = of("pop"), LOOK = of("look"), SHOCK = of("shock"), SHRINK = of("shrink");

	private Sounds() {}

	private static SoundEvent of(String name) {
		return SoundEvent.createVariableRangeEvent(LaserDodge.id(name));
	}

	static void play(SoundEvent sound, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	static void play(SoundEvent sound) {
		play(sound, 1.0f, 1.0f);
	}
}
