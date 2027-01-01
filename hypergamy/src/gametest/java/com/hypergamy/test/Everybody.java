package com.hypergamy.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;

/** Puts one of every mob in front of a white wall, one after another, and takes a picture of each. MOBS=baby takes the young ones, MOBS=behind and MOBS=side look from there. */
public class Everybody implements FabricClientGameTest {
	/** More than what it is by itself. */
	private static final Map<String, String> ALSO = Map.of(
			"zombie", "equipment:{mainhand:{id:diamond_sword},head:{id:golden_helmet},chest:{id:golden_chestplate}}",
			"drowned", "equipment:{mainhand:{id:trident}}",
			"sheep", "Color:14b",
			"enderman", "carriedBlockState:{Name:\"minecraft:grass_block\"}",
			"creeper", "powered:1b",
			"horse", "equipment:{body:{id:diamond_horse_armor},saddle:{id:saddle}}",
			"villager", "VillagerData:{profession:\"minecraft:farmer\",level:5,type:\"minecraft:plains\"}",
			"iron_golem", "Health:20f");

	/** Without a death to be seen. */
	private static void away(net.minecraft.server.MinecraftServer server) {
		List<net.minecraft.world.entity.Entity> all = new ArrayList<>();
		server.overworld().getAllEntities().forEach(all::add);
		all.stream().filter(e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(480, 480);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			var server = world.getServer();
			List<String> mobs = server.computeOnServer(s -> {
				List<String> names = new ArrayList<>();
				BuiltInRegistries.ENTITY_TYPE.forEach(type -> {
					if (type.create(s.overworld(), EntitySpawnReason.COMMAND) instanceof Mob) {
						names.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
					}
				});
				return names;
			});
			for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "mob_griefing false")) {
				server.runCommand("gamerule minecraft:" + rule);
			}
			server.runCommand("gamemode spectator @p");
			server.runCommand("time set 18000");
			server.runCommand("effect give @p night_vision infinite 0 true");
			server.runCommand("difficulty normal");
			server.runCommand("fill -12 99 -8 12 99 12 white_concrete");
			server.runCommand("fill -12 99 12 12 118 12 white_concrete");
			context.runOnClient(client -> client.options.hideGui = true);
			mobs.addAll(List.of("player", "boat", "armor"));
			boolean baby = "baby".equals(System.getenv("MOBS"));
			String turned = "side".equals(System.getenv("MOBS")) ? "95f" : "behind".equals(System.getenv("MOBS")) ? "-30f" : "150f";
			if (baby) {
				mobs.removeIf(name -> !server.computeOnServer(s -> {
					var mob = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name)).create(s.overworld(), EntitySpawnReason.COMMAND);
					if (mob instanceof Mob it) {
						it.setBaby(true);
						return it.isBaby();
					}
					return false;
				}));
			}
			for (String name : mobs) {
				server.runOnServer(Everybody::away);
				double big = server.computeOnServer(s -> {
					var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(name));
					return (double) Math.max(type.getHeight(), type.getWidth());
				});
				String tag = "{NoAI:1b,Silent:1b,Age:" + (baby ? "-9999" : "0") + ",IsBaby:" + (baby ? "1b" : "0b") + ",Rotation:[" + turned + ",0f],NoGravity:1b,PersistenceRequired:1b" + (ALSO.containsKey(name) ? "," + ALSO.get(name) : "") + "}";
				switch (name) {
					case "player" -> server.runCommand("summon mannequin 0 100 0 {Rotation:[160f,0f]}");
					case "boat" -> server.runCommand("summon oak_boat 0 100 0");
					case "armor" -> server.runCommand("summon armor_stand 0 100 0 {Rotation:[160f,0f],equipment:{chest:{id:diamond_chestplate}}}");
					default -> server.runCommand("summon " + name + " 0 100 0 " + tag);
				}
				if (baby) {
					big *= 0.55;
				}
				double far = 1.2 + big * 1.35;
				server.runCommand("tp @p 0 " + (100 + big * 0.55 - 1.62 + 0.3) + " " + -far + " 0 6");
				context.waitTicks(5);
				context.takeScreenshot("mob_" + name);
			}
			server.runOnServer(Everybody::away);
			server.runCommand("summon cow 0 100 0 {NoAI:1b,Rotation:[160f,0f]}");
			server.runCommand("tp @p 0 99.3 -3 0 6");
			context.waitTicks(8);
			server.runCommand("damage @e[type=cow,limit=1] 1");
			context.waitTicks(3);
			context.takeScreenshot("hit_cow");
		}
	}
}
