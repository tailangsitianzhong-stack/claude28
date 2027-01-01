package com.twist;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** What is done: TWIST=scout, or the names of takes. */
final class Script implements Runnable {
	private final Stage stage;

	Script(Stage stage) {
		this.stage = stage;
	}

	@Override
	public void run() {
		String what = Twist.word("TWIST", "");
		stage.game(() -> {
			var options = Minecraft.getInstance().options;
			options.pauseOnLostFocus = false;
			options.renderDistance().set(Twist.number("TWIST_FAR", 8));
			options.simulationDistance().set(6);
			options.enableVsync().set(false);
			options.chunkSectionFadeInTime().set(0.0); // the land is there, or it is not
			options.bobView().set(true);
			options.gamma().set(1.0);
			options.darknessEffectScale().set(Twist.number("TWIST_DARK", 75) / 100.0);
		});
		world(Twist.word("TWIST_WORLD", "twist"));
		System.out.println("[twist] in the world");
		if (what.equals("flat")) {
			flat();
		} else if (what.equals("scout")) {
			scout();
		} else if (what.equals("map")) {
			map();
		} else {
			new Takes(stage).run(what.split(","));
		}
	}

	private void world(String name) {
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			if (game.getLevelSource().levelExists(name)) {
				game.createWorldOpenFlows().openWorld(name, () -> System.out.println("[twist] FAILED to open the world"));
			} else {
				game.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT),
						new WorldOptions(Twist.number("TWIST_SEED", 1), Twist.number("TWIST_FLAT", 0) == 0, false), registries -> Twist.number("TWIST_FLAT", 0) == 1 ? registries.lookupOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions() : WorldPresets.createNormalWorldDimensions(registries), game.gui.screen());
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
				System.out.println("[twist] waits at " + screen);
			}
			if (screen != pressed && (screen instanceof net.minecraft.client.gui.screens.ConfirmScreen || screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)) {
				pressed = screen;
				stage.game(() -> screen.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button).map(c -> (net.minecraft.client.gui.components.Button) c).skip(screen instanceof net.minecraft.client.gui.screens.ConfirmScreen ? 0 : 1).findFirst().ifPresent(b -> b.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0))));
			}
		}
		stage.ticks(20);
	}

	/** Finds a kind of land: TWIST_BIOME. */
	private void scout() {
		for (String from : Twist.word("TWIST_WHERE", "0 0,3000 0,-3000 0,0 3000,0 -3000").split(",")) {
			String[] at = from.split(" ");
			for (String kind : Twist.word("TWIST_BIOME", "pale_garden").split(",")) {
				stage.server(player -> {
					var found = player.level().findClosestBiome3d(b -> b.is(net.minecraft.resources.Identifier.withDefaultNamespace(kind)), new BlockPos(Integer.parseInt(at[0]), 70, Integer.parseInt(at[1])), 4000, 32, 64);
					System.out.println("[twist] where\t" + kind + "\t" + (found == null ? "nowhere" : found.getFirst().toShortString()));
					return null;
				});
			}
		}
	}

	/** The most even places of plains, 100 wide and 150 long, around TWIST_WHERE. */
	private void flat() {
		String[] at = Twist.word("TWIST_WHERE", "0 0").split(" ");
		stage.server(player -> {
			var level = player.level();
			var source = level.getChunkSource();
			int step = 16, many = Twist.number("TWIST_FAR_OFF", 2400) / step;
			int[][] high = new int[many][many];
			for (int i = 0; i < many; i++) {
				for (int k = 0; k < many; k++) {
					int x = Integer.parseInt(at[0]) + (i - many / 2) * step, z = Integer.parseInt(at[1]) + (k - many / 2) * step;
					int y = source.getGenerator().getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, source.randomState());
					String biome = level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2).unwrapKey().map(b -> b.identifier().getPath()).orElse("");
					high[i][k] = biome.equals("plains") && y > 63 ? y : biome.equals("forest") && y > 63 ? y + 1000 : -1000;
				}
			}
			java.util.List<String> all = new java.util.ArrayList<>();
			for (int i = 0; i + 9 < many; i++) {
				for (int k = 0; k + 13 < many; k++) {
					int low = 9999, up = -9999, woods = 0;
					for (int a = 0; a <= 9; a++) {
						for (int b = 0; b <= 13; b++) {
							int y = high[i + a][k + b];
							woods += y > 900 ? 1 : 0;
							y = y > 900 ? y - 1000 : y;
							low = Math.min(low, y);
							up = Math.max(up, y);
						}
					}
					if (low > 0) {
						all.add(String.format("%03d\t%d woods\tfrom %d to %d\tmiddle %d %d", up - low, woods, low, up, Integer.parseInt(at[0]) + (i + 4 - many / 2) * step + 8, Integer.parseInt(at[1]) + (k + 6 - many / 2) * step + 8));
					}
				}
			}
			all.stream().sorted().limit(12).forEach(s -> System.out.println("[twist] flat " + s));
			return null;
		});
	}

	/** The ground as letters: how high it is above the lowest, T where a trunk stands. */
	private void map() {
		String[] at = Twist.word("TWIST_WHERE", "-3288 288").split(" ");
		int x0 = Integer.parseInt(at[0]);
		int z0 = Integer.parseInt(at[1]);
		stage.server(player -> {
			var level = player.level();
			int[][] high = new int[80][80];
			boolean[][] tree = new boolean[80][80];
			for (int i = 0; i < 80; i++) {
				for (int k = 0; k < 80; k++) {
					level.getChunk(x0 - 40 + i >> 4, z0 - 40 + k >> 4);
					var pos = new BlockPos.MutableBlockPos(x0 - 40 + i, 200, z0 - 40 + k);
					while (!level.getBlockState(pos).is(net.minecraft.tags.BlockTags.DIRT) && !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.PALE_MOSS_BLOCK) && !level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && pos.getY() > 40) {
						tree[i][k] |= level.getBlockState(pos).is(net.minecraft.tags.BlockTags.LOGS);
						pos.move(0, -1, 0);
					}
					high[i][k] = pos.getY();
				}
			}
			for (int k = 0; k < 80; k++) {
				StringBuilder row = new StringBuilder();
				for (int i = 0; i < 80; i++) {
					row.append(tree[i][k] ? 'T' : (char) ('a' + Math.clamp(high[i][k] - Twist.number("TWIST_LOW", 90), 0, 25)));
				}
				System.out.println("[twist] " + row + " " + (z0 - 40 + k));
			}
			return null;
		});
	}
}
