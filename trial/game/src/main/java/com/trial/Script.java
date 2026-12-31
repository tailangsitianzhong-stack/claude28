package com.trial;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;

/** What is done: TRIAL=scout, or the names of takes. */
final class Script implements Runnable {
	private final Stage stage;

	Script(Stage stage) {
		this.stage = stage;
	}

	@Override
	public void run() {
		String what = Trial.word("TRIAL", "");
		stage.game(() -> {
			var options = Minecraft.getInstance().options;
			options.pauseOnLostFocus = false;
			options.renderDistance().set(Trial.number("TRIAL_FAR", 8));
			options.simulationDistance().set(6);
			options.enableVsync().set(false);
			options.bobView().set(true);
			options.gamma().set(1.0);
			options.darknessEffectScale().set(Trial.number("TRIAL_DARK", 75) / 100.0);
		});
		world(Trial.word("TRIAL_WORLD", "trial"));
		System.out.println("[trial] in the world");
		if (what.equals("scout")) {
			scout();
		} else if (what.equals("models")) {
			stage.game(Models::write);
		} else {
			new Takes(stage).run(what.split(","));
		}
	}

	private void world(String name) {
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			if (game.getLevelSource().levelExists(name)) {
				game.createWorldOpenFlows().openWorld(name, () -> System.out.println("[trial] FAILED to open the world"));
			} else {
				game.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
						new WorldOptions(Trial.number("TRIAL_SEED", 1), true, false), WorldPresets::createNormalWorldDimensions, game.gui.screen());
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
				System.out.println("[trial] waits at " + screen);
			}
			if (screen != pressed && (screen instanceof net.minecraft.client.gui.screens.ConfirmScreen || screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)) {
				pressed = screen;
				stage.game(() -> screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button).map(c -> (net.minecraft.client.gui.components.Button) c).skip(screen instanceof net.minecraft.client.gui.screens.ConfirmScreen ? 0 : 1).findFirst().ifPresent(b -> b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0))));
			}
		}
		stage.ticks(20);
	}

	/** Finds trial chambers and writes down every block of them. */
	private void scout() {
		String[] from = Trial.word("TRIAL_WHERE", "0 0,1500 0,-1500 0,0 1500").split(",");
		for (int i = 0; i < from.length; i++) {
			String[] at = from[i].split(" ");
			String name = "chamber" + i;
			stage.server(player -> {
				ServerLevel level = player.level();
				var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.TRIAL_CHAMBERS);
				var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), new BlockPos(Integer.parseInt(at[0]), 0, Integer.parseInt(at[1])), 100, false);
				if (found == null) {
					System.out.println("[trial] where\tnowhere");
					return null;
				}
				BlockPos where = found.getFirst();
				var begun = level.getChunk(where.getX() >> 4, where.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(holder.value());
				var box = begun.getBoundingBox();
				System.out.println("[trial] where\t" + name + "\t" + where + "\t" + box);
				write(level, name, box.minX() - 8, -64, box.minZ() - 8, box.maxX() + 8, 16, box.maxZ() + 8);
				return null;
			});
		}
		stage.server(player -> player.level().getServer().saveEverything(true, true, true));
	}

	private static void write(ServerLevel level, String name, int x0, int y0, int z0, int x1, int y1, int z1) {
		Path folder = Path.of(Trial.word("TRIAL_OUT", "out"));
		Map<BlockState, Integer> all = new LinkedHashMap<>();
		folder.toFile().mkdirs();
		try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(folder.resolve(name + ".bin.gz"))))) {
			for (int k : new int[] {x0, y0, z0, x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1}) {
				out.writeInt(k);
			}
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
					for (int y = y0; y <= y1; y++) {
						out.writeShort(all.computeIfAbsent(chunk.getBlockState(new BlockPos(x, y, z)), s -> all.size()));
					}
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		try {
			Files.write(folder.resolve(name + ".txt"), all.keySet().stream().map(Object::toString).toList());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
