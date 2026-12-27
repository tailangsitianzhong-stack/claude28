package com.delversrealm.test.client;

import com.delversrealm.sound.ModSounds;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;

/** Listens to what the client plays while a suite goes on. Needs a sound device, if only one that nobody hears: ALSOFT_DRIVERS=null. */
final class Ear implements SoundEventListener {
	/** What stood for the sounds of the king before he had any. */
	private static final String BORROWED = "minecraft:entity\\.(warden|illusioner|evoker|enderman|generic\\.explode|ender_dragon|wind_charge).*|minecraft:(item\\.(mace|trident)|block\\.(heavy_core|beacon)).*";

	private final Map<String, Integer> heard = new TreeMap<>();
	private final Set<String> wrong = new TreeSet<>();

	static Ear open(ClientGameTestContext context) {
		Ear ear = new Ear();
		context.runOnClient(client -> client.getSoundManager().addListener(ear));
		return ear;
	}

	@Override
	public void onPlaySound(SoundInstance sound, WeighedSoundEvents events, float range) {
		String name = sound.getIdentifier().toString();
		heard.merge(name.replace("delversrealm:", ""), 1, Integer::sum);
		if (name.matches(BORROWED) || name.startsWith("delversrealm:") && events.getSubtitle() == null) {
			wrong.add(name);
		}
	}

	/** Of all sounds whose names begin like that each has to have been heard, except those. */
	void close(ClientGameTestContext context, String suite, Set<String> except, String... names) {
		context.runOnClient(client -> client.getSoundManager().removeListener(this));
		System.out.println("[ear] " + suite + " " + heard);
		Set<String> never = ModSounds.all().keySet().stream().filter(name -> !heard.containsKey(name) && Stream.of(names).anyMatch(name::startsWith)).collect(Collectors.toCollection(TreeSet::new));
		never.removeAll(except);
		if (!wrong.isEmpty() || !never.isEmpty()) {
			throw new AssertionError(suite + ": borrowed or without a subtitle: " + wrong + ", never heard: " + never);
		}
	}
}
