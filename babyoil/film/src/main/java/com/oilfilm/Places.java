package com.oilfilm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Looks in the next village for even ground: the boss needs it to the south, the iron golem to the east. And houses behind both of them. */
final class Places {
	private record Spot(double worth, BlockPos at) {
	}

	private final Stage stage;

	Places(Stage stage) {
		this.stage = stage;
	}

	void run() {
		stage.say("gamemode spectator");
		stage.say("gamerule minecraft:spawn_mobs false");
		stage.say("gamerule minecraft:advance_time false");
		stage.say("gamerule minecraft:advance_weather false");
		stage.say("time set 3000");
		BlockPos village = stage.server(p -> p.level().findNearestMapStructure(StructureTags.VILLAGE, p.blockPosition(), 100, false));
		System.out.println("[film] village " + village.toShortString());
		stage.say("tp @s " + village.getX() + " 110 " + village.getZ());
		stage.ticks(80);
		List<Spot> best = stage.server(p -> spots(p.level(), village));
		stage.game(() -> Minecraft.getInstance().options.hideGui = true);
		Film film = new Film(stage, "places");
		for (int i = 0; i < best.size(); i++) {
			BlockPos at = best.get(i).at;
			System.out.printf(Locale.ROOT, "[film] spot %d: %s %.1f%n", i, at.toShortString(), best.get(i).worth);
			stage.say(String.format("tp @s %d %d %d", at.getX(), at.getY(), at.getZ()));
			for (int yaw : new int[] {0, -90}) {
				Eye eye = new Eye(new Vec3(at.getX() + 0.5, at.getY() + 1.62, at.getZ() + 0.5), yaw, 0, 0, 80);
				stage.game(() -> Eye.now = eye);
				stage.ticks(10);
				Main.land(stage);
				film.still(i + (yaw == 0 ? "_boss" : "_golem"), eye, 0);
			}
		}
		film.end();
		stage.server(p -> p.level().getServer().saveEverything(true, true, true));
	}

	private static List<Spot> spots(ServerLevel level, BlockPos village) {
		List<Spot> all = new ArrayList<>();
		for (int x = village.getX() - 64; x <= village.getX() + 64; x++) {
			next:
			for (int z = village.getZ() - 64; z <= village.getZ() + 64; z++) {
				int y = top(level, x, z), bad = 0;
				for (int dx = -1; dx <= 5; dx++) {
					for (int dz = -2; dz <= (dx < 3 ? 16 : 4); dz++) {
						int off = Math.abs(top(level, x + dx, z + dz) - y);
						boolean near = dz <= 4;
						BlockState floor = level.getBlockState(new BlockPos(x + dx, y - 1, z + dz));
						if (near && (off != 0 || !floor.isFaceSturdy(level, new BlockPos(x + dx, y - 1, z + dz), Direction.UP)) || off > 1) {
							continue next;
						}
						bad += off;
					}
				}
				double houses = -0.4 * bad;
				for (int i = -9; i <= 9; i += 2) {
					for (int far = 9; far <= 27; far += 2) {
						houses += house(level, x + far, y, z + i) + (far > 18 ? 1.4 * house(level, x + i, y, z + far) : 0);
					}
				}
				all.add(new Spot(houses, new BlockPos(x, y, z)));
			}
		}
		all.sort(Comparator.comparingDouble(s -> -s.worth));
		List<Spot> best = new ArrayList<>();
		for (Spot s : all) {
			if (best.size() < 6 && best.stream().allMatch(b -> b.at.distSqr(s.at) > 60)) {
				best.add(s);
			}
		}
		System.out.println("[film] even places: " + all.size());
		return best;
	}

	private static double house(ServerLevel level, int x, int y, int z) {
		double sum = 0;
		for (int up = 1; up < 7; up += 2) {
			BlockState state = level.getBlockState(new BlockPos(x, y + up, z));
			sum += state.is(BlockTags.PLANKS) || state.is(Blocks.COBBLESTONE) || state.is(BlockTags.STAIRS) ? 1 : 0;
		}
		return sum;
	}

	private static int top(ServerLevel level, int x, int z) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
	}
}
