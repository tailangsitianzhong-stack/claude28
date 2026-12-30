package com.fight;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import twilightforest.block.BossSpawnerBlock;
import twilightforest.init.TFDimension;

/** What is done: FIGHT=scout, or the names of takes. */
final class Script implements Runnable {
	private final Stage stage;

	Script(Stage stage) {
		this.stage = stage;
	}

	@Override
	public void run() {
		String what = Fight.word("FIGHT", "");
		stage.game(() -> {
			var options = Minecraft.getInstance().options;
			options.pauseOnLostFocus = false;
			options.renderDistance().set(Fight.number("FIGHT_FAR", 8));
			options.simulationDistance().set(6);
			options.enableVsync().set(false);
			options.bobView().set(false);
			options.gamma().set(1.0);
		});
		world(Fight.word("FIGHT_WORLD", "fight"));
		System.out.println("[fight] in the world");
		if (what.equals("scout")) {
			scout();
		} else {
			new Takes(stage).run(what.split(","));
		}
	}

	private void world(String name) {
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			if (game.getLevelSource().levelExists(name)) {
				game.createWorldOpenFlows().openWorld(name, () -> System.out.println("[fight] FAILED to open the world"));
			} else {
				game.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
						new WorldOptions(1, true, false), WorldPresets::createNormalWorldDimensions, game.gui.screen());
			}
		});
		Object pressed = null;
		for (int i = 0; ; i++) {
			stage.tick();
			var screen = stage.game(() -> Minecraft.getInstance().gui.screen());
			if (screen == null && stage.game(() -> Minecraft.getInstance().player != null && Minecraft.getInstance().level != null)) {
				break;
			}
			if (i % 100 == 99) {
				System.out.println("[fight] waits at " + screen);
			}
			if (screen != pressed && (screen instanceof net.minecraft.client.gui.screens.ConfirmScreen || screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)) {
				pressed = screen;
				stage.game(() -> screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button).map(c -> (net.minecraft.client.gui.components.Button) c).skip(screen instanceof net.minecraft.client.gui.screens.ConfirmScreen ? 0 : 1).findFirst().ifPresent(b -> b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0))));
			}
		}
		stage.ticks(20);
	}

	/** Where the bosses live. */
	private void scout() {
		stage.server(player -> {
			ServerLevel level = player.level().getServer().getLevel(TFDimension.DIMENSION_KEY);
			var all = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
			for (String name : Fight.word("FIGHT_WHERE", "naga_courtyard,lich_tower,labyrinth,hydra_lair,knight_stronghold,dark_tower,yeti_cave,aurora_palace").split(",")) {
				long start = System.nanoTime();
				var holder = all.getOrThrow(ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath("twilightforest", name)));
				var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), new BlockPos(0, 60, 0), 100, false);
				if (found == null) {
					System.out.println("[fight] where\t" + name + "\tnowhere");
					continue;
				}
				BlockPos at = found.getFirst();
				var chunk = level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS);
				var begun = chunk.getStartForStructure(holder.value());
				System.out.println("[fight] where\t" + name + "\t" + at + "\t" + (begun == null ? null : begun.getBoundingBox()));
				if (begun == null) {
					continue;
				}
				var box = begun.getBoundingBox();
				List<String> bosses = new ArrayList<>();
				for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
					for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
						LevelChunk full = level.getChunk(x, z);
						for (int i = 0; i < full.getSectionsCount(); i++) {
							var section = full.getSection(i);
							if (!section.maybeHas(state -> state.getBlock() instanceof BossSpawnerBlock)) {
								continue;
							}
							for (BlockPos pos : BlockPos.betweenClosed(x << 4, full.getSectionYFromSectionIndex(i) << 4, z << 4, (x << 4) + 15, (full.getSectionYFromSectionIndex(i) << 4) + 15, (z << 4) + 15)) {
								if (full.getBlockState(pos).getBlock() instanceof BossSpawnerBlock) {
									bosses.add(pos.toShortString() + " " + full.getBlockState(pos).getBlock());
								}
							}
						}
					}
				}
				System.out.printf("[fight] boss\t%s\t%s\t%.1f s%n", name, bosses, (System.nanoTime() - start) / 1e9);
			}
			return null;
		});
		stage.server(player -> player.level().getServer().saveEverything(true, true, true));
	}
}
