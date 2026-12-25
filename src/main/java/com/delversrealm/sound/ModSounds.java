package com.delversrealm.sound;

import com.delversrealm.DelversRealm;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The sounds of the mod's own. Which there are is written in {@code delversrealm_sounds.json} by {@code tools/gen_sounds.py},
 * which makes them as well: whoever has none of a name yet still sounds like something of the game.
 */
public final class ModSounds {
	/** @param ticks how long a warning takes until the blow; 0 for anything that is no warning */
	public record Entry(SoundEvent event, int ticks) {}

	private static final Map<String, Entry> ALL = read();

	private ModSounds() {}

	public static void init() {}

	private static Map<String, Entry> read() {
		Map<String, Entry> all = new TreeMap<>();
		try (Reader reader = new InputStreamReader(ModSounds.class.getResourceAsStream("/delversrealm_sounds.json"), StandardCharsets.UTF_8)) {
			JsonObject index = JsonParser.parseReader(reader).getAsJsonObject();
			index.entrySet().forEach(sound -> {
				Identifier id = DelversRealm.id(sound.getKey());
				all.put(sound.getKey(), new Entry(Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id)), sound.getValue().getAsInt()));
			});
		} catch (IOException e) {
			throw new IllegalStateException("The list of sounds cannot be read", e);
		}
		return Collections.unmodifiableMap(all);
	}

	public static Map<String, Entry> all() {
		return ALL;
	}

	/** The sound of that name, or null if there is none. */
	public static Entry find(String name) {
		return ALL.get(name);
	}

	public static SoundEvent get(String name) {
		Entry entry = ALL.get(name);
		if (entry == null) {
			throw new IllegalArgumentException("No sound is called " + name);
		}
		return entry.event();
	}
}
