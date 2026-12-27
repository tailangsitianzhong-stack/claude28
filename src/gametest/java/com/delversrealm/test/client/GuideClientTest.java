package com.delversrealm.test.client;

import com.delversrealm.client.guide.GuideContents;
import com.delversrealm.client.guide.GuideScreen;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.item.ArmorSet;
import com.delversrealm.item.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.equipment.ArmorType;
import org.lwjgl.glfw.GLFW;

/**
 * Reads the guide book through with the mouse and the keyboard, in both languages, and saves every spread.
 *
 *   DR_CLIENT_TEST=guide xvfb-run -a ./gradlew runClientGameTest
 */
public class GuideClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (!CavernsClientTest.enabled("guide")) {
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			// a new player already has the book, and only one
			world.getServer().runOnServer(s -> check(s.getPlayerList().getPlayers().get(0).getInventory()
					.countItem(ModItems.GUIDE_BOOK) == 1, "one book on joining"));
			context.waitFor(client -> client.player.getMainHandItem().is(ModItems.GUIDE_BOOK));

			context.getInput().pressKey(options -> options.keyUse);
			context.waitFor(client -> client.screen instanceof GuideScreen);
			context.takeScreenshot("guide_en_0");

			// a line of the contents leads to its section, the second button back to the contents
			click(context, 0, 3);
			check(context.computeOnClient(client -> book(client).spread()) > 0, "the contents lead somewhere");
			context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
			context.waitTicks(2);
			context.takeScreenshot("guide_en_back_one");

			check(context.computeOnClient(client -> GuideContents.chapters().stream().noneMatch(c -> c.id().equals("void"))), "not a word about the hidden boss");
			readThrough(context, "en");
			recipes(context, world);
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitFor(client -> client.screen == null);

			// everybody met, all but one beaten: the server tells the client's player
			world.getServer().runOnServer(s -> {
				ServerPlayer player = s.getPlayerList().getPlayers().get(0);
				for (Bestiary.Entry entry : Bestiary.Entry.values()) {
					check(!Bestiary.has(player, entry), "nobody met yet");
					Bestiary.meet(player, entry);
					if (entry != Bestiary.Entry.EMBER_FORGE_MASTER) {
						Bestiary.beat(player, entry);
					}
				}
			});
			context.waitFor(client -> Bestiary.hasBeaten(client.player, Bestiary.Entry.VOID_LORD));
			context.runOnClient(client -> check(GuideContents.chapters().getLast().id().equals("void") && GuideContents.chapters().getLast().sections().size() == 6,
					"the chapter about him, with how to fight each form"));
			context.runOnClient(client -> check(Bestiary.has(client.player, Bestiary.Entry.EMBER_FORGE_MASTER)
					&& !Bestiary.hasBeaten(client.player, Bestiary.Entry.EMBER_FORGE_MASTER), "met only"));

			language(context, "ja_jp");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitFor(client -> client.screen instanceof GuideScreen);
			// it opens where it was shut
			check(context.computeOnClient(client -> book(client).spread()) > 0, "open at the page it was shut at");
			while (context.computeOnClient(client -> book(client).spread()) > 0) {
				context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
				context.waitTick();
			}
			context.takeScreenshot("guide_ja_0");
			readThrough(context, "ja");
			check(context.computeOnClient(client -> book(client).attacksFit()), "the attacks fit on their pages in Japanese");
			named(context);
			attacks(context);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitFor(client -> client.screen == null);
			language(context, "en_us");
			context.getInput().pressKey(options -> options.keyUse);
			context.waitFor(client -> client.screen instanceof GuideScreen);
			check(context.computeOnClient(client -> book(client).attacksFit()), "the attacks fit on their pages in English");
			named(context);
			for (int i = context.computeOnClient(client -> book(client).spreads()); i > 0; i--) {
				context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
				context.waitTick();
			}
			context.waitTicks(2);
			context.takeScreenshot("guide_en_boss");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitFor(client -> client.screen == null);
		}
	}

	/** The chapter of recipes: every recipe of the mod is in it, a picture names its item and leads to how it is made. */
	private static void recipes(ClientGameTestContext context, TestSingleplayerContext world) {
		int real = world.getServer().computeOnServer(s -> (int) s.getRecipeManager().getRecipes().stream()
				.filter(r -> r.id().identifier().getNamespace().equals("delversrealm")).count());
		int shown = context.computeOnClient(client -> book(client).recipeCount());
		check(shown == real, "the book shows " + shown + " recipes of " + real);

		while (context.computeOnClient(client -> book(client).spread()) > 0) {
			context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
			context.waitTick();
		}
		check(context.computeOnClient(client -> book(client).contentsFit()), "the contents keep clear of the link to the next ones");
		int[] more = context.computeOnClient(client -> book(client).moreLink());
		point(context, more[0], more[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(client -> book(client).spread()) == 1, "the link goes to the rest of the contents");
		armor(context);
		while (context.computeOnClient(client -> book(client).spread()) > 0) {
			context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
			context.waitTick();
		}
		point(context, more[0], more[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		more = context.computeOnClient(client -> book(client).moreLink());
		point(context, more[0], more[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(client -> book(client).spread()) == 2, "and from there to the last of them");
		click(context, 0, 3); // the weapons and their parts
		GuideScreen.Spot sword = context.computeOnClient(client -> book(client).spots().stream()
				.filter(spot -> spot.stack().is(ModItems.THUNDER_SWORD)).findFirst().orElse(null));
		while (sword == null) {
			context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
			context.waitTicks(2);
			sword = context.computeOnClient(client -> book(client).spots().stream()
					.filter(spot -> spot.stack().is(ModItems.THUNDER_SWORD)).findFirst().orElse(null));
		}
		GuideScreen.Spot blade = context.computeOnClient(client -> book(client).spots().stream()
				.filter(spot -> spot.stack().is(ModItems.THUNDER_BLADE)).findFirst().orElseThrow());
		point(context, blade.x() + 9, blade.y() + 9);
		context.waitTicks(3);
		context.takeScreenshot("guide_recipe_tooltip");
		int before = context.computeOnClient(client -> book(client).spread());
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		if (context.computeOnClient(client -> book(client).spread()) != before) {
			check(context.computeOnClient(client -> book(client).spots().stream().anyMatch(spot -> spot.stack().is(ModItems.THUNDER_BLADE))),
					"the picture of a part leads to its recipe");
		}
		point(context, 1, 1);
	}

	/** The page about a set shows its pieces, and a click on one leads to how it is made. */
	private static void armor(ClientGameTestContext context) {
		click(context, 1, 1); // the set of the verdant king
		context.takeScreenshot("guide_armor_set");
		GuideScreen.Spot helmet = context.computeOnClient(client -> book(client).spots().stream()
				.filter(spot -> spot.stack().is(ArmorSet.VERDANT_KING.get(ArmorType.HELMET))).findFirst().orElseThrow());
		int before = context.computeOnClient(client -> book(client).spread());
		point(context, helmet.x() + 9, helmet.y() + 9);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		check(context.computeOnClient(client -> book(client).spread()) != before, "a piece leads to its recipe");
		check(context.computeOnClient(client -> book(client).spots().stream()
				.anyMatch(spot -> spot.stack().is(ArmorSet.VERDANT_KING.get(ArmorType.HELMET)))), "where its recipe is");
		context.takeScreenshot("guide_armor_recipe");
		point(context, 1, 1);
	}

	/** From the last spread back: a click on the name of an attack and the boss shows it. */
	private static void attacks(ClientGameTestContext context) {
		Bestiary.Entry[] entries = Bestiary.Entry.values();
		for (int i = entries.length - 1; i >= 0; i--) {
			Bestiary.Entry entry = entries[i];
			// how to fight the hidden boss lies between his pages
			while (context.computeOnClient(client -> book(client).bossInView()) != entry) {
				check(context.computeOnClient(client -> book(client).spread()) > 0, "no page about " + entry);
				context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
				context.waitTick();
			}
			context.waitTick();
			for (int n = 0; n < entries[i].attacks.size(); n++) {
				if (entries[i].attacks.get(n).action() == null) {
					continue;
				}
				int attack = n;
				int[] at = context.computeOnClient(client -> book(client).attackLink(attack));
				point(context, at[0], at[1]);
				context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
				sleep(entries[i] == Bestiary.Entry.ABYSS_KING ? 150 : 700); // the picture goes by the clock
				context.takeScreenshot("guide_attack_" + entries[i].id + "_" + entries[i].attacks.get(n).id());
				sleep(1500);
			}
		}
	}

	private static void point(ClientGameTestContext context, int x, int y) {
		double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
		context.getInput().setCursorPos(x * scale, y * scale);
		context.waitTick();
	}

	/** Turns every leaf from the first to the last, saving each spread after the first. */
	private static void readThrough(ClientGameTestContext context, String language) {
		while (context.computeOnClient(client -> book(client).spread()) > 0) {
			context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
			context.waitTick();
		}
		int spreads = context.computeOnClient(client -> book(client).spreads());
		for (int i = 1; i < spreads; i++) {
			context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
			context.waitTicks(2);
			check(context.computeOnClient(client -> book(client).spread()) == i, "the arrow turns a leaf");
			context.takeScreenshot("guide_" + language + "_" + i);
		}
	}

	private static void click(ClientGameTestContext context, int side, int line) {
		double[] at = context.computeOnClient(client -> new double[] {book(client).entryX(side) * (double) client.getWindow().getGuiScale(),
				book(client).entryY(line) * (double) client.getWindow().getGuiScale()});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
	}

	static void language(ClientGameTestContext context, String code) {
		context.runOnClient(client -> {
			client.getLanguageManager().setSelected(code);
			client.options.languageCode = code;
			client.reloadResourcePacks();
		});
		context.waitTicks(5);
		context.waitFor(client -> client.getOverlay() == null, 1200);
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			throw new AssertionError(e);
		}
	}

	private static GuideScreen book(Minecraft client) {
		return (GuideScreen) client.screen;
	}

	/** A key without a text would be shown as it is. */
	private static void named(ClientGameTestContext context) {
		context.runOnClient(client -> {
			for (Bestiary.Entry entry : Bestiary.Entry.values()) {
				for (Bestiary.Attack attack : entry.attacks) {
					check(I18n.exists("guide.delversrealm.attack." + attack.id()), "a name for " + attack.id());
					check(I18n.exists("guide.delversrealm.boss." + entry.id + "." + attack.id()), "a text for " + attack.id() + " of " + entry.id);
				}
			}
		});
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
