package com.twist;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** "In this town": people whose looks one can see. x is across the road, z along it. What they do is in the files that tools/town.py writes. */
final class Town extends Scene {
	private static final int X = Twist.number("TWIST_X", 232), Y = Twist.number("TWIST_Y", 72), Z = Twist.number("TWIST_Z", 941);
	/** Steps of the recordings before the first picture. */
	private static final int BEFORE = 15;
	private static final int UP = City.UP;
	/** Tells that the town stands already. */
	private static final BlockPos MARK = new BlockPos(X, Y - 3, Z);
	private final List<Folk> folk = new ArrayList<>();
	private Woolly woolly;

	private interface Shot {
		Eye at(double t);
	}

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
		boolean inside = name.equals("t_test") || name.startsWith("t_press");
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X, Y + (inside ? UP + 12 : 70), Z + (name.startsWith("t_press") ? -36 : inside ? 0 : -15)));
		stage.ticks(20);
		if (!stage.server(player -> player.level().getBlockState(MARK).is(Blocks.GOLD_BLOCK))) {
			stage.ticks(60);
			new City(stage, X, Y, Z).build();
			stage.server(player -> player.level().setBlock(MARK, Blocks.GOLD_BLOCK.defaultBlockState(), 2));
			stage.server(player -> player.level().getServer().saveEverything(true, true, true));
		}
		if (name.equals("t_build")) {
			stage.ticks(40);
			return;
		}
		double[] long_ = {0};
		Shot shot = switch (name) {
			case "t_open" -> {
				long_[0] = 3.1;
				yield this::street;
			}
			case "t_test" -> {
				long_[0] = 2.7;
				yield t -> eye(0.98, UP + 2.2, 4.75 - 0.13 * t, 0.98, UP + 1.25, 0, 64);
			}
			case "t_date" -> {
				long_[0] = 2.7;
				yield t -> eye(6.1, 1.62, -8.4 - 0.13 * t, 6.48, 1.25, -13, 64);
			}
			case "t_press" -> { // the same three times: all of them, and each of the two from near by
				long_[0] = 4.8;
				yield t -> eye(-0.25, UP + 1.75, -35.0, -0.25, UP + 1.08, -40, 36.5);
			}
			case "t_press_10" -> {
				long_[0] = 4.8;
				yield t -> eye(-0.05, UP + 1.62, -37.2, -0.05, UP + 1.42, -39.95, 21);
			}
			case "t_press_7" -> {
				long_[0] = 4.8;
				yield t -> eye(1.0, UP + 1.62, -37.2, 1.1, UP + 1.42, -39.95, 21);
			}
			case "t_sheep" -> {
				long_[0] = 5.4;
				yield this::sheep;
			}
			default -> throw new IllegalArgumentException(name);
		};
		stage.game(() -> Eye.now = shot.at(0));
		stage.ticks(200); // the towers at the far end come last
		takes.land();
		List<Folk.Track> tracks = Folk.Track.read(Path.of(Twist.word("TWIST_FOLK", "folk"), (name.startsWith("t_press") ? "t_press" : name) + ".tsv"));
		stage.game(() -> {
			Folk.now = 0;
			var level = Minecraft.getInstance().level;
			for (Folk.Track track : tracks) {
				Folk one = new Folk(track, X + 0.5, Y, Z + 0.5);
				one.setId(900000 + folk.size());
				level.addEntity(one);
				folk.add(one);
			}
			if (name.equals("t_sheep")) {
				woolly = new Woolly(X + 0.5, Y, Z + 0.5 + FROM, 0);
				woolly.walks = WALKS;
				woolly.setId(899999);
				level.addEntity(woolly);
			}
		});
		Rays.strong = name.equals("t_sheep") ? 0.3 : name.equals("t_press") ? 0.4 : 1;
		Rays.others = name.equals("t_date") ? 0.35 : name.equals("t_press") ? 0 : 1;
		Rays.gone = name.equals("t_sheep") ? 0.5 : 1.8;
		boolean drives = !name.equals("t_sheep"); // there they all stand
		traffic(0, drives);
		for (int i = 1; i <= BEFORE; i++) {
			Folk.now = i;
			traffic(i, drives);
			stage.tick();
		}
		boolean near = name.startsWith("t_press_");
		film = new Film(stage, name);
		film.camera = (t, part) -> {
			Rays.part = near ? Float.NaN : part;
			Rays.there = woolly == null ? null : new Vec3(X + 0.5, Y + BACK, Z + 0.5 + goes(t) - 0.2);
			return shot.at(t);
		};
		roll(Twist.number("TWIST_LONG", 0) > 0 ? Twist.number("TWIST_LONG", 0) / 100.0 : long_[0], t -> {
			Folk.now = BEFORE + 1 + (int) Math.round(t * 20);
			traffic(Folk.now, drives);
		});
		film.end();
		Rays.part = Float.NaN;
		Rays.there = null;
		stage.game(() -> {
			folk.forEach(Folk::discard);
			if (woolly != null) {
				woolly.discard();
			}
		});
	}

	private static final Map<UUID, Double> parked = new ConcurrentHashMap<>();

	/** The cars on the road: nine metres a second, on the right. */
	private void traffic(int step, boolean drives) {
		stage.soon(player -> {
			for (Entity e : player.level().getAllEntities()) {
				boolean up = e.entityTags().contains("lane_up");
				if (up || e.entityTags().contains("lane_down")) {
					double z = parked.computeIfAbsent(e.getUUID(), k -> e.getZ());
					e.setPos(e.getX(), e.getY(), z + (drives ? step * 0.45 * (up ? -1 : 1) : 0));
				}
			}
		});
	}

	// ---- the camera

	private static Eye eye(double x, double y, double z, double toX, double toY, double toZ, double lens) {
		return Eye.look(new Vec3(X + 0.5 + x, Y + y, Z + 0.5 + z), new Vec3(X + 0.5 + toX, Y + toY, Z + 0.5 + toZ), 0, lens);
	}

	/** Goes back before him, along the kerb, and then up, until the whole road is there. */
	private Eye street(double t) {
		double up = ease(t, 0.75, 2.1), away = ease(t, 1.1, 2.0); // he stays in the picture
		double[] him = {0, 0, -14};
		if (!folk.isEmpty()) {
			double[][] steps = folk.getFirst().track.steps();
			double s = BEFORE + t * 20;
			int i = Math.clamp((int) s, 0, steps.length - 2);
			for (int k = 0; k < 3; k++) {
				him[k] = steps[i][k] + (steps[i + 1][k] - steps[i][k]) * (s - i);
			}
		}
		return eye(5.6 - 4.0 * ease(t, 0.75, 1.9), 1.25 + 17.0 * up, him[2] + 3.3 + 9.8 * up, (him[0] - 0.35) * (1 - away) + 1.9 * away, 1.3 * (1 - up) + 1.5 * up, him[2] - 15 * up, 62 + 6 * up);
	}

	/** The sheep goes over the square, away from them all; tools/town.py knows the same: where it is in step 0, how far it goes in each, how high its back is. */
	private static final double FROM = 29.1, WALKS = 0.06, BACK = 1.2;

	/** Where it is on its way, t seconds after the film began. */
	private static double goes(double t) {
		return FROM + WALKS * (BEFORE + t * 20);
	}

	/** When one sees whom they all look at. */
	private static final double SEEN = 1.95;

	private Eye sheep(double t) {
		double z = goes(t);
		if (t < SEEN - 1e-6) { // from its back: they all turn to it
			return eye(0, 1.75, z - 0.9, 0, 1.75, z - 12, 70);
		}
		double up = ease(t, SEEN + 1.0, 2.3); // before it, and then up: all those looks come after it
		return eye(1.5 - 0.4 * up, 2.3 + 6.95 * up, z + 3.5 + 2.7 * up, 0.05 * (1 - up), 0.95 - 0.3 * up, z + 0.15 - 4.35 * up, 54 + 10 * up);
	}
}
