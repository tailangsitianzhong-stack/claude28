package com.delversrealm.companion.test;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionItems;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.companion.PartyLimit;
import com.delversrealm.companion.client.CompanionScreen;
import com.delversrealm.companion.client.CompanionWheelScreen;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * The mod on its own, without Delvers' Realm: recruiting, the screen, orders, the charter and travelling.
 *
 *   xvfb-run -a ./gradlew :companions:runClientGameTest -Palone
 */
public class AloneClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		check(!FabricLoader.getInstance().isModLoaded("delversrealm"), "Delvers' Realm is not there");
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientLevel().waitForChunksRender();
			TestServerContext server = world.getServer();
			for (String command : new String[] {"time set noon", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false", "kill @e[type=!player]",
					"gamemode survival @p", "tp @p 0.5 -60 0.5 0 45"}) {
				server.runCommand(command);
			}
			names(context);
			recipes(server);
			recruit(context, server);
			look(context, server);
			charter(context, server);
			travel(context, server);
		}
	}

	/** Every item has a name and a picture. */
	private static void names(ClientGameTestContext context) {
		context.runOnClient(client -> {
			for (Item item : CompanionItems.ALL) {
				check(I18n.exists(item.getDescriptionId()), "a name for " + item);
			}
			check(I18n.exists(ModEntities.COMPANION.getDescriptionId()) && I18n.exists("key.delversrealm.companion_wheel") && I18n.exists("item.delversrealm.party_charter.lore"), "the other names");
		});
	}

	private static void recipes(TestServerContext server) {
		server.runOnServer(s -> {
			for (Item item : CompanionItems.ALL) {
				boolean known = player(s).getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, item.builtInRegistryHolder().key().identifier()));
				check(known == (item != CompanionItems.SEALED_CONTRACT), "the recipe of " + item);
			}
		});
	}

	private static void recruit(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("item replace entity @p weapon.mainhand with delversrealm:contract_warrior");
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(20);
		server.runOnServer(s -> {
			check(companions(player(s).level()).size() == 1, "she has come");
			check(player(s).getInventory().countItem(CompanionItems.EMPTY_CONTRACT) == 1, "and left an empty contract");
		});
	}

	private static void look(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("clear @p");
		int slot = 0;
		for (Item item : CompanionItems.ALL) {
			server.runCommand("item replace entity @p hotbar." + slot++ + " with " + item.builtInRegistryHolder().key().identifier() + " 1");
		}
		context.getInput().pressKey(options -> options.keyHotbarSlots[8]); // an empty hand
		server.runCommand("tp @e[type=delversrealm:companion] 0.5 -60 2.5 180 0");
		server.runCommand("tp @p 0.5 -60 0.5 0 25");
		context.waitTicks(10);
		context.takeScreenshot("alone_companion");
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitFor(client -> client.screen instanceof CompanionScreen, 100);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(5);
		context.takeScreenshot("alone_screen");
		context.setScreen(() -> null);
		context.waitTicks(5);
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_G);
		context.waitFor(client -> client.screen instanceof CompanionWheelScreen, 100);
		context.takeScreenshot("alone_wheel");
		context.setScreen(() -> null);
		context.runOnClient(client -> client.setScreen(new InventoryScreen(client.player)));
		context.waitTicks(5);
		context.takeScreenshot("alone_items");
		context.setScreen(() -> null);
	}

	private static void charter(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("tp @p 0.5 -60 0.5 0 -60"); // used in the air: a companion in front would be handed it instead
		context.waitTicks(5);
		server.runOnServer(s -> check(PartyLimit.limit(player(s)) == PartyLimit.BASE, "two at first"));
		context.getInput().pressKey(options -> options.keyHotbarSlots[CompanionItems.ALL.indexOf(CompanionItems.PARTY_CHARTER)]);
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		server.runOnServer(s -> check(PartyLimit.limit(player(s)) == PartyLimit.BASE + 1, "and one more"));
	}

	/** She comes along to the Nether. */
	private static void travel(ClientGameTestContext context, TestServerContext server) {
		server.runCommand("execute in minecraft:the_nether run fill -3 99 -3 3 99 3 minecraft:stone");
		server.runCommand("execute in minecraft:the_nether run fill -3 100 -3 3 103 3 minecraft:air");
		server.runCommand("execute in minecraft:the_nether run tp @p 0.5 100 0.5");
		context.waitTicks(60);
		server.runOnServer(s -> {
			check(player(s).level().dimension() == Level.NETHER, "in the Nether");
			check(companions(player(s).level()).size() == 1, "with her");
		});
	}

	private static List<CompanionEntity> companions(ServerLevel level) {
		List<CompanionEntity> all = new ArrayList<>();
		level.getAllEntities().forEach(e -> {
			if (e instanceof CompanionEntity companion) {
				all.add(companion);
			}
		});
		return all;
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
