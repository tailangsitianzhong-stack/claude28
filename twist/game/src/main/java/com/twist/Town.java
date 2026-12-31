package com.twist;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JigsawBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * "In this town": a street out of the game's own village houses, full of people whose looks one can see.
 * x across the street, z along it; he comes towards +z.
 */
final class Town extends Scene {
	private static final int X = Twist.number("TWIST_X", 232), Y = Twist.number("TWIST_Y", 72), Z = Twist.number("TWIST_Z", 941);
	/** Steps of the recordings before the first picture. */
	private static final int BEFORE = 15;
	private final List<Folk> folk = new ArrayList<>();

	Town(Stage stage, Takes takes) {
		super(stage, takes);
	}

	void run(String name) {
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		stage.say("time set " + Twist.word("TWIST_TIME", "2500"));
		stage.say("weather clear");
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X, Y + 40, Z - 15));
		stage.ticks(20);
		stage.server(player -> {
			build(player.level());
			return null;
		});
		villagers();
		stage.game(() -> Eye.now = street(0));
		stage.ticks(20);
		takes.land();
		List<Folk.Track> tracks = Folk.Track.read(Path.of(Twist.word("TWIST_FOLK", "folk.tsv")));
		stage.game(() -> {
			Folk.now = 0;
			for (Folk.Track track : tracks) {
				Folk one = new Folk(track, X + 0.5, Y, Z + 0.5);
				one.setId(900000 + folk.size());
				Minecraft.getInstance().level.addEntity(one);
				folk.add(one);
			}
		});
		for (int i = 1; i <= BEFORE; i++) {
			Folk.now = i;
			stage.tick();
		}
		film = new Film(stage, name);
		film.camera = (t, part) -> {
			Rays.part = part;
			return t < CUT - 1e-6 ? street(t) : close(t);
		};
		roll(Twist.number("TWIST_LONG", 520) / 100.0, t -> Folk.now = BEFORE + 1 + (int) Math.round(t * 20));
		film.end();
		Rays.part = Float.NaN;
	}

	// ---- the camera

	/** When it is cut to his face. */
	private static final double CUT = Twist.number("TWIST_CUT", 310) / 100.0;

	private Folk.Track he() {
		return folk.getFirst().track;
	}

	private Vec3 him(double t) {
		if (folk.isEmpty()) {
			return new Vec3(X + 0.5, Y, Z + 0.5);
		}
		double s = BEFORE + t * 20;
		double[][] steps = he().steps();
		int i = Math.clamp((int) s, 0, steps.length - 2);
		double p = s - i;
		return new Vec3(X + 0.5 + steps[i][0] + (steps[i + 1][0] - steps[i][0]) * p, Y, Z + 0.5 + steps[i][2] + (steps[i + 1][2] - steps[i][2]) * p);
	}

	/** Goes back before him and then up, until the whole street is there. */
	private Eye street(double t) {
		double up = ease(t, 0.75, 2.1);
		Vec3 him = him(Math.min(t, CUT - 0.05));
		Vec3 at = new Vec3(X + 0.5 + 0.9 * (1 - up) + 1.5 * up, Y + 1.15 + 17.1 * up, him.z + 2.9 + 10.2 * up);
		Vec3 to = new Vec3(X + 0.5 + (him.x - X - 0.5) * (1 - up), Y + 1.3 * (1 - up) + 0.5 * up, him.z - 13 * up);
		return Eye.look(at, to, 0, 62 + 6 * up);
	}

	/** His face. */
	private Eye close(double t) {
		Vec3 him = him(t);
		double p = (t - CUT) / 2, side = Math.toRadians(33), far = 2.45 - 0.35 * p;
		return Eye.look(him.add(Math.sin(side) * far, 1.5, Math.cos(side) * far), him.add(0.12, 1.52, 0), 0, 44);
	}

	// ---- the town

	private void villagers() {
		Random random = new Random(4);
		for (int i = 0; i < 7; i++) {
			double x = (random.nextBoolean() ? 1 : -1) * (3.5 + random.nextDouble());
			stage.say(String.format(Locale.ROOT, "summon minecraft:villager %.1f %d %.1f {VillagerData:{profession:\"minecraft:%s\",level:2,type:\"minecraft:plains\"},Rotation:[%df,0f]}", X + 0.5 + x, Y, Z - 6 - i * 5.5, new String[] {"farmer", "librarian", "cleric", "butcher", "armorer", "fletcher", "mason"}[i], random.nextInt(360)));
		}
	}

	private static void build(ServerLevel level) {
		int quiet = 2 | 16;
		var pos = new BlockPos.MutableBlockPos();
		for (int x = -54; x <= 54; x++) {
			for (int z = -82; z <= 40; z++) {
				int off = Math.max(Math.max(Math.abs(x) - 38, 0), Math.max(-66 - z, z - 24)); // how far outside the town: there it slopes to the land around
				boolean street = off <= 0 && (Math.abs(x) <= 2 || Math.abs(x) == 3 && Math.floorMod(x * 31 + z * z * 7 + z * 13, 10) > 3 || Math.abs(Math.abs(x) - 24) <= 2 || z >= -34 && z <= -31 || z >= 2 && z <= 5);
				int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, X + x, Z + z) - 1;
				while (!level.getBlockState(pos.set(X + x, ground, Z + z)).is(BlockTags.DIRT) && !level.getBlockState(pos).is(Blocks.GRASS_BLOCK) && ground > Y - 20) {
					ground--;
				}
				int top = Math.clamp(ground, Y - 1 - Math.max(off, 0), Y - 1 + Math.max(off, 0));
				if (off > 0 && top == ground) {
					continue;
				}
				for (int y = Math.min(ground, top) - 2; y < Y + 34; y++) {
					pos.set(X + x, y, Z + z);
					var what = y > top ? Blocks.AIR : y < top ? Blocks.DIRT : street ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK;
					if (!level.getBlockState(pos).is(what)) {
						level.setBlock(pos, what.defaultBlockState(), quiet);
					}
				}
			}
		}
		row(level, -5, Direction.EAST, -65, -35, "plains_library_1", "plains_small_house_3", "plains_big_house_1", "plains_small_house_6", "plains_medium_house_1");
		row(level, -5, Direction.EAST, -30, 1, "plains_medium_house_2", "plains_small_house_1", "plains_butcher_shop_1");
		row(level, -5, Direction.EAST, 7, 24, "plains_small_house_5", "plains_tool_smith_1", "plains_small_house_2");
		row(level, 5, Direction.WEST, -65, -35, "plains_small_house_7", "plains_medium_house_1", "plains_small_house_8", "plains_tannery_1", "plains_small_house_4");
		row(level, 5, Direction.WEST, -30, 1, "plains_fletcher_house_1", "plains_small_house_2", "plains_big_house_1");
		row(level, 5, Direction.WEST, 7, 24, "plains_cartographer_1", "plains_small_house_4");
		row(level, -27, Direction.EAST, -64, 24, "plains_temple_3", "plains_small_house_2", "plains_medium_house_1", "plains_library_2", "plains_small_house_1", "plains_weaponsmith_1", "plains_small_house_4", "plains_medium_house_2", "plains_small_house_8", "plains_big_house_1");
		row(level, 27, Direction.WEST, -64, 24, "plains_medium_house_2", "plains_small_house_1", "plains_temple_4", "plains_small_house_3", "plains_armorer_house_1", "plains_small_house_6", "plains_library_1", "plains_small_house_5", "plains_medium_house_1");
		Random random = new Random(7);
		for (int i = 0; i < 1500; i++) { // what grows beside the ways
			BlockPos at = new BlockPos(X + random.nextInt(77) - 38, Y, Z - 66 + random.nextInt(91));
			if (level.getBlockState(at).isAir() && level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK)) {
				level.setBlock(at, new Block[] {Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY}[random.nextInt(6)].defaultBlockState(), 2);
			}
		}
		for (int z = -72; z < 20; z += 13) { // lamps
			for (int x : new int[] {-4, 4}) {
				BlockPos foot = new BlockPos(X + x, Y, Z + z + (x > 0 ? 6 : 0));
				if (level.getBlockState(foot).isAir()) {
					for (int y = 0; y < 3; y++) {
						level.setBlock(foot.above(y), Blocks.OAK_FENCE.defaultBlockState(), 2);
					}
					level.setBlock(foot.above(3), Blocks.LANTERN.defaultBlockState(), 2);
				}
			}
		}
	}

	/** Village houses side by side between two places of a street, their doors to it. */
	private static void row(ServerLevel level, int x, Direction to, int from, int until, String... names) {
		int z = from;
		for (String name : names) {
			var template = level.getServer().getStructureTemplateManager().getOrCreate(Identifier.withDefaultNamespace("village/plains/houses/" + name));
			BlockPos best = null;
			Rotation turn = Rotation.NONE;
			for (Rotation r : Rotation.values()) {
				for (var jigsaw : template.getJigsaws(BlockPos.ZERO, r)) {
					if (jigsaw.name() != null && jigsaw.name().getPath().equals("building_entrance") && JigsawBlock.getFrontFacing(jigsaw.state()) == to) {
						best = jigsaw.pos();
						turn = r;
					}
				}
			}
			if (best == null) {
				System.out.println("[twist] no door: " + name);
				continue;
			}
			BoundingBox box = template.getBoundingBox(BlockPos.ZERO, turn, BlockPos.ZERO, Mirror.NONE);
			if (z + box.getZSpan() > until) {
				System.out.println("[twist] no room: " + name);
				continue;
			}
			BlockPos at = new BlockPos(X + x - best.getX(), Y - 1 - best.getY(), Z + z - box.minZ());
			z += box.getZSpan() + 1;
			var settings = new StructurePlaceSettings().setRotation(turn).setIgnoreEntities(true);
			template.placeInWorld(level, at, at, settings, RandomSource.create(z), 2);
			for (var jigsaw : template.filterBlocks(at, settings, Blocks.JIGSAW)) {
				try {
					level.setBlock(jigsaw.pos(), BlockStateParser.parseForBlock(level.holderLookup(Registries.BLOCK), jigsaw.nbt().getStringOr("final_state", "minecraft:air"), false).blockState().rotate(turn), 2);
				} catch (CommandSyntaxException e) {
					throw new IllegalStateException(e);
				}
			}
		}
	}
}
