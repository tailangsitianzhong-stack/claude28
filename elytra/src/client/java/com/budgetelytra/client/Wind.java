package com.budgetelytra.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The air around who flies. It is over at once when they meet a wall. */
final class Wind extends AbstractTickableSoundInstance {
	private final Script script;

	Wind(Script script) {
		super(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
		this.script = script;
		looping = true;
		delay = 0;
		relative = true;
		attenuation = Attenuation.NONE;
		volume = 0;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public void tick() {
		if (!Scene.plays(script)) {
			stop();
			return;
		}
		float[] wind = script.wind(Scene.clock());
		volume = wind[0];
		pitch = wind[1];
	}
}
