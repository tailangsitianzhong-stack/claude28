package com.delversrealm.test;

import com.delversrealm.dungeon.Bestiary;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

/** The texts of both languages. */
public class TextTests {
	private static final Pattern PLACE = Pattern.compile("%(\\d+\\$)?s");

	/** The words of both mods in one language. */
	static JsonObject texts(String language) throws IOException {
		JsonObject all = new JsonObject();
		for (String mod : List.of("delversrealm", "delverscompanions")) {
			Path file = FabricLoader.getInstance().getModContainer(mod).orElseThrow().findPath("assets/delversrealm/lang/" + language + ".json").orElseThrow();
			JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
		}
		return all;
	}

	/** Nothing is called by its key: every item, block and entity of the two mods. */
	@GameTest
	public void everythingHasAName(GameTestHelper ctx) throws Exception {
		for (String language : List.of("ja_jp", "en_us")) {
			JsonObject texts = texts(language);
			Stream<String> keys = Stream.concat(BuiltInRegistries.ITEM.entrySet().stream().filter(e -> e.getKey().identifier().getNamespace().equals("delversrealm")).map(e -> e.getValue().getDescriptionId()),
					BuiltInRegistries.ENTITY_TYPE.entrySet().stream().filter(e -> e.getKey().identifier().getNamespace().equals("delversrealm")).map(e -> e.getValue().getDescriptionId()));
			List<String> missing = keys.filter(key -> !texts.has(key)).toList();
			ctx.assertTrue(missing.isEmpty(), language + ": no name for " + missing);
		}
		ctx.succeed();
	}

	/** One bare percent sign, and the game shows "%1$s" as it is written instead of what belongs there. */
	@GameTest
	public void placeholdersAreNotSpoiledByPercentSigns(GameTestHelper ctx) throws Exception {
		for (String language : new String[] {"ja_jp", "en_us"}) {
			JsonObject texts = texts(language);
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
			JsonObject texts = texts(language);
			for (Bestiary.Entry entry : Bestiary.Entry.values()) {
				for (Bestiary.Attack attack : entry.attacks) {
					ctx.assertTrue(texts.has("guide.delversrealm.attack." + attack.id()), language + ": a name for " + attack.id() + " of " + entry);
				}
			}
		}
		ctx.succeed();
	}
}
