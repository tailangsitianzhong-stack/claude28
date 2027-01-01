package com.oilfilm;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Writes down every sound that the game plays, with how loud it is where the picture is taken and from which side it comes. */
final class Ears {
	private final List<SoundInstance> fresh = new ArrayList<>();

	Ears() {
		NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, event -> {
			synchronized (fresh) {
				fresh.add(event.getOriginalSound());
			}
		});
	}

	/** Those since the last time: the game has chosen their files by now. */
	void hear(Consumer<String> tell) {
		List<SoundInstance> now;
		synchronized (fresh) {
			now = List.copyOf(fresh);
			fresh.clear();
		}
		Eye eye = Eye.now; // where the picture is taken, if it is not his own
		Vec3 ear = eye != null ? eye.at() : Minecraft.getInstance().player.getEyePosition();
		Vec3 right = Vec3.directionFromRotation(0, (eye != null ? eye.yaw() : Minecraft.getInstance().player.getYRot()) + 90);
		for (SoundInstance sound : now) {
			try {
				float volume = sound.getVolume();
				Vec3 way = sound.isRelative() ? Vec3.ZERO : new Vec3(sound.getX(), sound.getY(), sound.getZ()).subtract(ear);
				double far = sound.getSound().getAttenuationDistance() * Math.max(volume, 1);
				double loud = sound.getAttenuation() == SoundInstance.Attenuation.NONE ? 1 : Math.max(0, 1 - way.length() / far);
				double side = way.length() < 0.5 ? 0 : way.normalize().dot(right);
				tell.accept(String.format(Locale.ROOT, "sound\t%s\t%s\t%.3f\t%.3f\t%.3f\t%s", sound.getIdentifier(), sound.getSound().getLocation(), Math.min(1, volume) * loud, sound.getPitch(), side, sound.getSource()));
			} catch (RuntimeException e) {
				tell.accept("silent\t" + sound.getIdentifier());
			}
		}
	}
}
