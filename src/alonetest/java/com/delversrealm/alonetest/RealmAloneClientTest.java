package com.delversrealm.alonetest;

import com.delversrealm.client.guide.GuideContents;
import com.delversrealm.client.guide.GuideScreen;
import com.delversrealm.dungeon.DungeonRecord;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.lwjgl.glfw.GLFW;

/**
 * The mod on its own, without Delvers' Companions: nothing speaks of companions, a first victory gives a drill core,
 * and monsters go about their business.
 *
 *   xvfb-run -a ./gradlew :runClientGameTest -Palone
 */
public class RealmAloneClientTest implements FabricClientGameTest {
	/** What only the other mod has to say, in the language of the tests (English). */
	private static final List<String> THEIRS = List.of("ompanion", "Party Charter", "Contract", "delversrealm.");

	@Override
	public void runTest(ClientGameTestContext context) {
		check(!FabricLoader.getInstance().isModLoaded("delverscompanions"), "the companions are not there");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			texts(context);
			guide(context);
			reward(context, server);
			monsters(context, server);
		}
	}

	/** Neither a page of the guide nor a line on an item. */
	private static void texts(ClientGameTestContext context) {
		context.runOnClient(client -> {
			List<String> wrong = new ArrayList<>();
			for (GuideContents.Chapter chapter : GuideContents.chapters()) {
				if (chapter.id().equals("allies")) {
					wrong.add("the chapter about allies");
				}
				for (GuideContents.Section section : chapter.sections()) {
					if (section.id().equals("recipes_allies")) {
						wrong.add("their recipes");
					}
					if (section.boss() == null && section.makes() == null) {
						look(wrong, section.id() + " title", section.title());
						look(wrong, section.id(), section.body());
					}
				}
			}
			for (Item item : BuiltInRegistries.ITEM) {
				if (BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("delversrealm")) {
					for (Component line : new ItemStack(item).getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)) {
						look(wrong, BuiltInRegistries.ITEM.getKey(item).getPath(), line);
					}
				}
			}
			check(wrong.isEmpty(), "about companions: " + wrong);
			check(I18n.exists("dungeon.delversrealm.first_win") && !I18n.exists("dungeon.delversrealm.first_win.allies"), "only this mod's words");
		});
	}

	private static void look(List<String> wrong, String where, Component text) {
		String words = text.getString();
		if (THEIRS.stream().anyMatch(words::contains)) {
			wrong.add(where + ": " + words);
		}
	}

	private static void guide(ClientGameTestContext context) {
		context.waitFor(client -> client.player.getMainHandItem().is(ModItems.GUIDE_BOOK));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitFor(client -> client.screen instanceof GuideScreen);
		for (int i = 0; i < 7; i++) {
			context.waitTicks(3);
			context.takeScreenshot("alone_guide_" + i);
			context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitFor(client -> client.screen == null);
	}

	private static void reward(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(s -> {
			check(DungeonRecord.win(player(s), DungeonTheme.RUINS), "the first victory");
			check(player(s).getInventory().countItem(ModItems.DRILL_CORE) == 1, "a drill core");
		});
		context.waitTicks(10);
		context.takeScreenshot("alone_first_win");
	}

	/** Those that keep away from companions, and those that are after them, do without. */
	private static void monsters(ClientGameTestContext context, TestServerContext server) {
		for (String command : new String[] {"gamemode survival @p", "effect give @p minecraft:resistance 600 4", "effect give @p minecraft:regeneration 600 4",
				"summon delversrealm:ruin_acolyte ~3 ~ ~3", "summon delversrealm:ruin_soldier ~-3 ~ ~3"}) {
			server.runCommand(command.startsWith("summon") ? "execute at @p run " + command : command);
		}
		context.waitTicks(100);
		context.takeScreenshot("alone_monsters");
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static void check(boolean fine, String what) {
		if (!fine) {
			throw new AssertionError(what);
		}
	}
}
