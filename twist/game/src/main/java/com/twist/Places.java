package com.twist;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Looks for places to film at: even ground with room above it, and something to see around. */
final class Places {
	private final Stage stage;
	private final Takes takes;

	Places(Stage stage, Takes takes) {
		this.stage = stage;
		this.takes = takes;
	}

	/** what: name=dimension;command that prints where it is;from y;to y */
	void run() {
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.say("time set " + Twist.word("TWIST_TIME", "2500"));
		stage.say("weather clear");
		Film film = new Film(stage, "places");
		for (var one : Map.of(
				"village", new String[] {"overworld", "s village_plains", "62", "90"},
				"cherry", new String[] {"overworld", "b cherry_grove", "70", "180"},
				"forest", new String[] {"overworld", "b dark_forest", "62", "110"},
				"warped", new String[] {"the_nether", "b warped_forest", "33", "100"},
				"city", new String[] {"overworld", "s ancient_city", "-52", "-30"},
				"end", new String[] {"the_end", "- 0 58 30", "50", "75"}).entrySet()) {
			if (!Twist.word("TWIST_PLACES", one.getKey()).contains(one.getKey())) {
				continue;
			}
			String[] w = one.getValue();
			try {
				look(film, one.getKey(), w[0], w[1], Integer.parseInt(w[2]), Integer.parseInt(w[3]));
			} catch (RuntimeException e) {
				System.out.println("[twist] FAILED " + one.getKey() + " " + e);
			}
		}
		film.end();
	}

	private void look(Film film, String name, String land, String what, int low, int high) {
		stage.say("execute in minecraft:" + land + " run tp @s 0 100 0");
		stage.ticks(10);
		String[] w = what.split(" ");
		BlockPos at = w[0].equals("-") ? new BlockPos(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3])) : stage.server(player -> {
			ServerLevel level = player.level();
			var from = new BlockPos(0, 70, 0);
			if (w[0].equals("b")) {
				var found = level.findClosestBiome3d(b -> b.is(net.minecraft.resources.Identifier.withDefaultNamespace(w[1])), from, 6000, 32, 64);
				return found == null ? null : found.getFirst();
			}
			var all = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
			var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, net.minecraft.resources.Identifier.withDefaultNamespace(w[1]));
			var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(all.getOrThrow(key)), from, 100, false);
			return found == null ? null : found.getFirst();
		});
		System.out.println("[twist] place " + name + " around " + at);
		if (at == null) {
			return;
		}
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", at.getX(), high, at.getZ()));
		stage.ticks(60);
		List<String> best = stage.server(player -> {
			ServerLevel level = player.level();
			record Spot(double worth, BlockPos at) {
			}
			List<Spot> spots = new ArrayList<>();
			for (int x = at.getX() - 56; x <= at.getX() + 56; x += 2) {
				for (int z = at.getZ() - 56; z <= at.getZ() + 56; z += 2) {
					level.getChunk(x >> 4, z >> 4);
					for (int y = high; y > low; y--) {
						if (stands(level, x, y, z)) {
							double worth = 0;
							for (int i = -5; i <= 5; i++) {
								for (int k = -5; k <= 5; k++) {
									worth += stands(level, x + i, y, z + k) ? 1 : 0;
								}
							}
							if (worth > 100) {
								for (int i = -18; i <= 18; i += 3) {
									for (int k = -18; k <= 18; k += 3) {
										if (Math.abs(i) > 6 || Math.abs(k) > 6) {
											worth += level.getBlockState(new BlockPos(x + i, y + 4, z + k)).isAir() ? 0 : 0.35;
											worth += level.getFluidState(new BlockPos(x + i, y - 1, z + k)).isEmpty() ? 0 : -0.5;
										}
									}
								}
								spots.add(new Spot(worth, new BlockPos(x, y, z)));
							}
							break;
						}
					}
				}
			}
			spots.sort(java.util.Comparator.comparingDouble(s -> -s.worth));
			List<String> back = new ArrayList<>();
			List<BlockPos> taken = new ArrayList<>();
			for (Spot s : spots) {
				if (back.size() < 3 && taken.stream().allMatch(p -> p.distSqr(s.at) > 400)) {
					taken.add(s.at);
					back.add(s.at.getX() + " " + s.at.getY() + " " + s.at.getZ());
					System.out.printf(Locale.ROOT, "[twist] spot %s %s %.1f%n", name, s.at.toShortString(), s.worth);
				}
			}
			return back;
		});
		int k = 0;
		for (String spot : best) {
			String[] p = spot.split(" ");
			Vec3 o = new Vec3(Integer.parseInt(p[0]) + 0.5, Integer.parseInt(p[1]), Integer.parseInt(p[2]) + 0.5);
			stage.say("tp @s " + spot);
			stage.ticks(40);
			for (int turn = 0; turn < 4; turn++) {
				Vec3 way = Vec3.atLowerCornerOf(Direction.from2DDataValue(turn).getUnitVec3i());
				Eye eye = Eye.look(o.add(way.scale(-4)).add(0, 1.6, 0), o.add(way.scale(4)).add(0, 2.2, 0), 0, 70);
				stage.game(() -> Eye.now = eye);
				takes.land();
				film.still(name + k + "_" + turn, eye, 0);
			}
			k++;
		}
	}

	private static boolean stands(ServerLevel level, int x, int y, int z) {
		BlockPos at = new BlockPos(x, y, z);
		BlockState under = level.getBlockState(at.below());
		if (!under.isFaceSturdy(level, at.below(), Direction.UP) || under.is(net.minecraft.tags.BlockTags.LEAVES)) {
			return false;
		}
		for (int i = 0; i < 6; i++) {
			if (!level.getBlockState(at.above(i)).getCollisionShape(level, at.above(i)).isEmpty() || !level.getFluidState(at.above(i)).isEmpty()) {
				return false;
			}
		}
		return true;
	}
}
