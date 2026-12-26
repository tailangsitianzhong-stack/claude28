package com.delversrealm.test;

import com.delversrealm.dungeon.Bestiary;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** The texts of both languages. */
public class TextTests {
	private static final Pattern PLACE = Pattern.compile("%(\\d+\\$)?s");

	/** One bare percent sign, and the game shows "%1$s" as it is written instead of what belongs there. */
	@GameTest
	public void placeholdersAreNotSpoiledByPercentSigns(GameTestHelper ctx) throws Exception {
		for (String language : new String[] {"ja_jp", "en_us"}) {
			JsonObject texts;
			try (InputStreamReader in = new InputStreamReader(TextTests.class.getResourceAsStream("/assets/delversrealm/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
				texts = JsonParser.parseReader(in).getAsJsonObject();
			}
			ctx.assertTrue(texts.size() > 500, "all of them");
			for (String key : texts.keySet()) {
				String text = texts.get(key).getAsString().replace("%%", "");
				String rest = PLACE.matcher(text).replaceAll("");
				ctx.assertTrue(rest.equals(text) || !rest.contains("%"), language + " " + key + " has a bare percent sign");
			}
		}
		ctx.succeed();
	}

	/** What every boss can do has a name and advice in the guide, in both languages. */
	@GameTest
	public void theGuideHasWordsForEveryAttack(GameTestHelper ctx) throws Exception {
		for (String language : List.of("ja_jp", "en_us")) {
			JsonObject texts;
			try (InputStreamReader in = new InputStreamReader(TextTests.class.getResourceAsStream("/assets/delversrealm/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
				texts = JsonParser.parseReader(in).getAsJsonObject();
			}
			for (Bestiary.Entry entry : Bestiary.Entry.values()) {
				for (Bestiary.Attack attack : entry.attacks) {
					ctx.assertTrue(texts.has("guide.delversrealm.attack." + attack.id()), language + ": a name for " + attack.id() + " of " + entry);
				}
			}
		}
		ctx.succeed();
	}
}
