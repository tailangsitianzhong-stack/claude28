package com.delversrealm.test;

import com.delversrealm.sound.ModSounds;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The files of the mod's own sounds. */
public class SoundTests {
	private static JsonObject read(String path) throws IOException {
		try (InputStreamReader in = new InputStreamReader(SoundTests.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(in).getAsJsonObject();
		}
	}

	/** Each has its files, in one channel, or it would sound equally loud everywhere; its subtitle; and a warning ends when the blow falls. */
	@GameTest
	public void everySoundIsComplete(GameTestHelper ctx) throws Exception {
		JsonObject sounds = read("/assets/delversrealm/sounds.json");
		JsonObject[] texts = {read("/assets/delversrealm/lang/ja_jp.json"), read("/assets/delversrealm/lang/en_us.json")};
		ctx.assertTrue(sounds.keySet().equals(ModSounds.all().keySet()), "the lists of the game and of the mod are the same");
		for (String name : sounds.keySet()) {
			JsonObject sound = sounds.getAsJsonObject(name);
			for (JsonObject text : texts) {
				ctx.assertTrue(text.has(sound.get("subtitle").getAsString()), name + " has a subtitle");
			}
			int ticks = ModSounds.find(name).ticks();
			ctx.assertTrue(!name.endsWith(".blow") || ticks == 0, name + " is no warning");
			for (JsonElement file : sound.getAsJsonArray("sounds")) {
				String path = "/assets/delversrealm/sounds/" + file.getAsString().replace("delversrealm:", "") + ".ogg";
				try (InputStream in = SoundTests.class.getResourceAsStream(path)) {
					ctx.assertTrue(in != null, path + " is there");
					ByteBuffer ogg = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
					int header = find(ogg, "vorbis", 0) + 6;
					int channels = ogg.get(header + 4);
					double rate = ogg.getInt(header + 5);
					ctx.assertTrue(channels == 1, path + " has " + channels + " channels");
					int last = 0;
					for (int at = 0; at >= 0; at = find(ogg, "OggS", at + 1)) {
						last = at;
					}
					double seconds = ogg.getLong(last + 6) / rate;
					ctx.assertTrue(seconds > 0.05 && seconds < 6.0, path + " takes " + seconds + " seconds");
					ctx.assertTrue(ticks == 0 || name.endsWith(".swing") || Math.abs(seconds - ticks / 20.0) < 0.03, path + " warns for " + seconds + " seconds, not " + ticks + " ticks");
				}
			}
		}
		ctx.succeed();
	}

	private static int find(ByteBuffer in, String what, int from) {
		byte[] wanted = what.getBytes(StandardCharsets.US_ASCII);
		search:
		for (int i = from; i <= in.limit() - wanted.length; i++) {
			for (int k = 0; k < wanted.length; k++) {
				if (in.get(i + k) != wanted[k]) {
					continue search;
				}
			}
			return i;
		}
		return -1;
	}
}
