package com.twist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** "In this town, everyone is AI": a street where nothing is quite right, a friend who agrees with everything, and an interview with Karen. When everything happens stands in the files of tools/karen_voice.py (TWIST_PLAN). */
final class Karen extends Scene {
	private static final int X = 232, Y = 72, Z = 941;
	/** How high above the road the two rooms of the interview are: behind them stand the towers. */
	private static final int UP = 21;
	private final Map<String, Double> plan = new HashMap<>();
	private final List<Boolean> mouth = new ArrayList<>();
	private final List<String> where = new ArrayList<>();
	/** Points that the edit has to find in the picture. */
	private final Map<String, DoubleFunction<Vec3>> marks = new HashMap<>();

	private record Shot(double from, double to, DoubleFunction<double[]> eye, DoubleConsumer tick) {
	}

	Karen(Stage stage, Takes takes) {
		super(stage, takes);
		try {
			Path folder = Path.of(Twist.word("TWIST_PLAN", "plan"));
			for (String line : Files.readAllLines(folder.resolve("plan.tsv"))) {
				String[] w = line.split("\t");
				plan.put(w[0], Double.parseDouble(w[1]));
			}
			Files.readAllLines(folder.resolve("mouth.tsv")).forEach(l -> mouth.add(l.trim().equals("1")));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private double when(String name) {
		return plan.get(name);
	}

	private boolean speaks(double t) {
		int i = (int) Math.round(t * 60);
		return i >= 0 && i < mouth.size() && mouth.get(i);
	}

	void run(String name) {
		boolean other = name.endsWith("_p");
		String take = other ? name.substring(0, name.length() - 2) : name;
		boolean room = take.equals("k_her") || take.equals("k_him");
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say("weather clear");
		stage.say("time set " + (room ? "4500" : "2500"));
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X, Y + (room ? UP + 8 : 30), Z - (room ? 46 : 14)));
		stage.ticks(40);
		if (room) {
			boolean hers = take.equals("k_her");
			stage.server(player -> {
				built = player.level();
				if (hers) {
					library();
				} else {
					bedroom();
				}
				return null;
			});
		} else {
			wrong();
			if (take.equals("k_cow") && !other) { // what stands over the shop melts with him
				word(SPELLS.get("SALON"), "SALON");
			}
		}
		Cast.ground = new Cast.Ground(room ? new Vec3(X + 0.5, Y + UP, Z - 45 + 0.5) : new Vec3(X + 0.5, Y, Z + 0.5), 0);
		Cast.town = true;
		Cast.on = true;
		Shot shot = stage.game(() -> {
			Cast.now = when(take.equals("k_open") ? "start" : take.equals("k_cow") ? "cow" : take.equals("k_friend") ? "friend" : "call");
			return shot(take, other);
		});
		double from = Twist.number("TWIST_FROM", -1) >= 0 ? Twist.number("TWIST_FROM", 0) / 100.0 : shot.from;
		double to = Twist.number("TWIST_TO", -1) >= 0 ? Twist.number("TWIST_TO", 0) / 100.0 : shot.to;
		stage.game(() -> Eye.now = eye(shot, from));
		if (!room) { // the cars where they belong, long before anybody looks
			shot.tick.accept(from);
		}
		stage.ticks(room ? 60 : 160);
		takes.land();
		film = new Film(stage, name);
		film.camera = (t, part) -> {
			Cast.at(from + t);
			Eye eye = eye(shot, from + t);
			note(from + t, eye);
			return eye;
		};
		roll(to - from, t -> shot.tick.accept(from + t));
		film.end();
		try {
			Files.write(Path.of(Twist.word("TWIST_OUT", "out"), name, "where.tsv"), where);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		where.clear();
		sky = -1;
		marks.clear();
		stage.game(Cast::clear);
	}

	private void note(double t, Eye eye) {
		StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%.4f", t));
		marks.forEach((name, at) -> {
			Vec3 p = at.apply(t);
			double[] s = Cast.seen(Cast.ground.at(p.x, p.y, p.z), eye);
			line.append(String.format(Locale.ROOT, "\t%s\t%.5f\t%.5f\t%.3f", name, s[0], s[1], s[2]));
		});
		where.add(line.toString());
	}

	private static Eye eye(Shot shot, double t) {
		double[] e = shot.eye.apply(t);
		return Eye.look(Cast.ground.at(e[0], e[1], e[2]), Cast.ground.at(e[3], e[4], e[5]), e[6], e[7]);
	}

	// ---- who plays

	private static double[] at(double x, double y, double z, double yaw) {
		return new double[] {x, y, z, yaw};
	}

	private static double[] see(double x, double y, double z, double toX, double toY, double toZ, double roll, double lens) {
		return new double[] {x, y, z, toX, toY, toZ, roll, lens};
	}

	private static double between(double a, double b, double p) {
		return a + (b - a) * p;
	}

	/** Small things that nobody does on purpose: slow, never the same. */
	private static double sway(double t, double seed) {
		return 0.55 * Math.sin(t * 0.9 + seed) + 0.3 * Math.sin(t * 1.73 + seed * 2.3) + 0.15 * Math.sin(t * 3.1 + seed * 5.1);
	}

	private static void whole(HumanoidModel<?> m) {
		m.head.visible = m.body.visible = m.rightArm.visible = m.leftArm.visible = m.rightLeg.visible = m.leftLeg.visible = true;
	}

	private interface Limbs {
		void of(double t, HumanoidModel<?> m);
	}

	private interface Head {
		/** yaw and pitch against the body, in degrees. */
		double[] of(double t);
	}

	/** Above 0: no lamp, only the sky, from that moment on. */
	private static double sky = -1;

	private static Entity person(DoubleFunction<String> skin, Cast.Path_ path, Head head, Limbs limbs) {
		Cast.Someone one = new Cast.Someone(skin);
		Cast.<AvatarRenderState>add(one, path, (t, s) -> {
			double[] h = head.of(t);
			s.yRot = (float) h[0];
			s.xRot = (float) h[1];
			if (sky >= 0 && t >= sky) {
				s.lightCoords = LightCoordsUtil.pack(0, 15);
			}
			Cast.shape(s, m -> {
				whole(m);
				limbs.of(t, m);
			});
		});
		return one;
	}

	private static void person(String skin, Cast.Path_ path) {
		double seed = skin.hashCode() % 97;
		person(t -> skin, path, t -> new double[] {9 * sway(t, seed), 4 * sway(t, seed + 3)}, (t, m) -> {
		});
	}

	/** Goes along z, so many metres in a second. */
	private static Cast.Path_ goes(double x, double z, double fast, double from) {
		return t -> at(x, 0, z + fast * (t - from), fast < 0 ? 180 : 0);
	}

	private static void arms(HumanoidModel<?> m, double right, double rightOut, double left, double leftOut) {
		m.rightArm.xRot = (float) Math.toRadians(-right);
		m.leftArm.xRot = (float) Math.toRadians(-left);
		m.rightArm.zRot = (float) Math.toRadians(rightOut);
		m.leftArm.zRot = (float) Math.toRadians(-leftOut);
		m.rightArm.yRot = m.leftArm.yRot = 0;
	}

	/** Nothing of somebody but the arms. */
	private static void onlyArms(HumanoidModel<?> m, boolean right, boolean left) {
		m.head.visible = m.body.visible = m.rightLeg.visible = m.leftLeg.visible = false;
		m.rightArm.visible = right;
		m.leftArm.visible = left;
	}

	private static void spray(ParticleOptions what, int many, double x, double y, double z, double wide, double fast) {
		var level = Minecraft.getInstance().level;
		var random = level.getRandom();
		for (int i = 0; i < many; i++) {
			Vec3 p = Cast.ground.at(x + (random.nextDouble() - 0.5) * wide, y + (random.nextDouble() - 0.5) * wide, z + (random.nextDouble() - 0.5) * wide);
			level.addAlwaysVisibleParticle(what, true, p.x, p.y, p.z, random.nextGaussian() * fast, random.nextGaussian() * fast, random.nextGaussian() * fast);
		}
	}

	// ---- what the edit sees

	private Shot shot(String name, boolean other) {
		return switch (name) {
			case "k_open" -> open();
			case "k_cow" -> cow(other);
			case "k_friend" -> friend();
			case "k_her" -> her();
			case "k_him" -> him();
			default -> throw new IllegalArgumentException(name);
		};
	}

	private static final double WALKS = 3.9;

	/** He goes along the shops; whoever he passes is not quite right. */
	private Shot open() {
		double to = when("cow");
		DoubleFunction<double[]> him = t -> at(6.45 + 0.05 * Math.sin(t * 1.3), 0, -21.4 + WALKS * t, 0);
		person(t -> "friend", him::apply, t -> new double[] {-34 * bell(t, 0.75, 0.45) + 30 * bell(t, 1.75, 0.45) + 3 * sway(t, 2), 3 + 3 * sway(t, 5)}, (t, m) -> {
		});
		// many arms, and all of them wave
		for (int i = 0; i < 3; i++) {
			int k = i;
			person(t -> "ai02_s", t -> at(7.75, 0, -20.5, 22), t -> new double[] {-10 + 3 * sway(t, 8), 2 + 2 * sway(t, 3)}, (t, m) -> {
				if (k > 0) {
					onlyArms(m, true, true);
				}
				double w = 14 * Math.sin(t * 10 + k * 1.3);
				arms(m, 8 * k, 150 - 46 * k + w, 8 * k, 150 - 46 * k - w);
			});
		}
		// two legs with nobody on them
		person(t -> "ai08x", goes(5.15, -19.4, 2.3, 0), t -> new double[] {0, 0}, (t, m) -> {
			m.head.visible = m.body.visible = m.rightArm.visible = m.leftArm.visible = false;
		});
		// her head turns round and round
		person(t -> "ai09_s", t -> at(7.9, 0, -15.6, 30), t -> new double[] {(t * 430) % 360, 0}, (t, m) -> {
		});
		// stands in the air with his arms out, and glides
		person(t -> "ai12x", t -> at(3.9, 0.75 + 0.05 * Math.sin(t * 3), -24 + 3.4 * t, 0), t -> new double[] {0, 0}, (t, m) -> {
			arms(m, 0, 90, 0, 90);
			m.rightLeg.xRot = m.leftLeg.xRot = 0;
		});
		person("ai07x", goes(5.9, -27, 1.4, 0));
		person("ai13_s", goes(7.6, -30, 1.3, 0));
		person("ai15x", goes(6.9, -26, -1.5, 0));
		person("ai22_s", goes(5.3, -38, 1.5, 0));
		DoubleFunction<double[]> eye = t -> {
			double z = him.apply(t)[2];
			return see(6.3, 1.45 + 0.01 * Math.sin(t * 4), z + 3.6, 6.5, 1.2, z - 0.6, 0.4 * sway(t, 1), 62);
		};
		return new Shot(0, to, eye, this::traffic);
	}

	private static double bell(double t, double at, double wide) {
		return Math.exp(-Math.pow((t - at) / wide, 2) * 2);
	}

	/** Somebody crosses, and is a cow. Filmed twice: as he is before, and as it is after. */
	private Shot cow(boolean other) {
		double from = when("cow"), to = when("friend"), turns = when("turns");
		Cast.Path_ way = t -> at(6.7, 0, -17.1 + 1.6 * (t - from), 0);
		if (other) {
			Entity cow = EntityTypes.COW.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
			Cast.<LivingEntityRenderState>add(cow, way, (t, s) -> {
				s.yRot = (float) (62 * ease(t, turns + 0.4, 0.3));
				s.xRot = 2;
			});
		} else {
			person(t -> "ai21x", way, t -> new double[] {4, 2}, (t, m) -> {
			});
		}
		person(t -> "friend", t -> at(5.5, 0, -13.85, 148), t -> new double[] {between(4, 34, Math.clamp((t - from) / 1.8, 0, 1)) + 2 * sway(t, 3), 2 + 7 * ease(t, turns + 0.35, 0.3)}, (t, m) -> {
		});
		return new Shot(from, to, t -> see(-0.55, 1.7, -15.1, 8, 2.45, -15.1, 0, 60), t -> traffic(t - from + 3.4));
	}

	/** He has an answer to everything, until he has none. */
	private Shot friend() {
		double from = when("friend"), to = when("call"), right = when("right"), stuck = when("stuck"), lava = when("lava"), what = when("what");
		person(t -> "friend", t -> at(5.84 + 0.012 * sway(t, 1), 0, -12.6, -36),
				t -> new double[] {-16 + 4 * sway(t, 4) + 46 * ease(t, stuck + 1.0, 0.35), 2 + 3 * sway(t, 7) + 5 * bell(t, lava + 0.5, 0.3) - 5 * ease(t, what, 0.2) + 4 * ease(t, stuck + 1.0, 0.4)}, (t, m) -> {
					double tells = ease(t, lava - 0.05, 0.3) * (1 - ease(t, lava + 1.1, 0.4));
					arms(m, 48 * tells + 2 * sway(t, 2), 4 + 8 * tells, 3 * sway(t, 9), 4);
				});
		for (int i = 0; i < 2; i++) {
			int k = i;
			person(t -> t < stuck ? "pal" : "pal_stuck", t -> at(7.0 + 0.012 * sway(Math.min(t, stuck), 11), 0, -12.6, 36), t0 -> {
				double t = Math.min(t0, stuck);
				double nods = ease(t, right, 0.15) * (1 - ease(t, right + 1.2, 0.2));
				return new double[] {15 + 4 * sway(t, 14), 1 + 2 * sway(t, 17) + 9 * nods * Math.sin((t - right) * 13) - 7 * ease(t, stuck - 0.15, 0.15)};
			}, (t0, m) -> {
				double t = Math.min(t0, stuck), up = ease(t, right - 0.05, 0.28) * (1 - 0.75 * ease(t, right + 1.35, 0.35)), w = Math.sin((t - right) * 9);
				if (k == 0) {
					arms(m, 62 * up + 8 * w * up, 12 * up + 4, 50 * up - 9 * w * up, 10 * up + 4);
				} else { // and one more, which waves all the time
					onlyArms(m, true, false);
					arms(m, 6, 132 + 20 * Math.sin(t * 8.5), 0, 0);
				}
			});
		}
		person("ai00x", goes(8.1, -24, 1.3, from));
		person("ai17x", goes(-6.2, -18, 1.3, from));
		person("ai16_s", goes(5.5, -38, 1.3, from));
		return new Shot(from, to, t -> see(6.42, 1.58, -8.55 - 0.05 * (t - from) - 0.25 * ease(t, stuck, 0.25), 6.42, 1.16, -12.6, 0, 56), this::traffic);
	}

	/** Once more whether it is there: each moment of the plan happens in one tick. */
	private static boolean now(double t, double moment) {
		return at(t, moment);
	}

	/** How long after the beginning of a blink the light comes. */
	static final double SHUT = 0.2;

	private String mood(double t) {
		double one = when("blink1") + SHUT, two = when("blink2") + SHUT, three = when("blink3") + SHUT;
		String mood = t < one + 0.1 ? "smile" : t < one + 0.9 ? "shock" : t < two + 0.1 ? "stiff" : t < two + 0.7 ? "shock" : t < three + 0.05 ? "cross"
				: t < when("do") - 0.55 ? "shock_soot" : t < when("good") - 0.35 ? "rage_soot" : t < when("blink4") + 0.12 ? "smile_soot" : "shock_soot";
		return "karen_" + mood + (speaks(t) ? 1 : 0) + "_s";
	}

	/** What he looks at behind her: a pot on a pillar, the shelves, the whole wall. In her room's own measure. */
	private static final Vec3 POT = new Vec3(1.25, 1.62, -2.0), SHELF = new Vec3(-1.75, 1.9, -3.4), WALL = new Vec3(0, 2.6, -4.5);

	private Shot her() {
		double one = when("blink1") + SHUT, two = when("blink2") + SHUT, three = when("blink3") + SHUT, back = when("do") - 0.5, good = when("good"), hired = when("hired"), last = when("blink4");
		sky = three + 0.15;
		Cast.Path_ sits = t -> at(0.02 * sway(t, 3), -0.02 - 0.05 * bell(t, three + 0.15, 0.2), 0.42 * ease(t, when("do") - 0.2, 2.1) - 0.4 * ease(t, good - 0.1, 0.5) - 0.10 * ease(t, last + 0.1, 0.2), 2 * sway(t, 8));
		person(this::mood, sits, t -> {
			double talks = speaks(t) ? 1 : 0;
			double yaw = 5 * sway(t, 1), pitch = 1 + 2.5 * sway(t, 6);
			yaw += -58 * (ease(t, one + 0.15, 0.22) - ease(t, when("fine") - 0.25, 0.35)); // to the pot and back
			yaw += 52 * (ease(t, two + 0.15, 0.22) - ease(t, when("burn") - 0.3, 0.35));
			yaw += 70 * (ease(t, three + 0.9, 0.5) - ease(t, back, 0.5));
			pitch += 10 * (ease(t, back - 0.3, 0.4) - ease(t, good, 0.5)); // from below
			pitch += 5 * bell(t, when("hi") + 0.25, 0.25) + 5 * bell(t, hired + 0.3, 0.2) + 4 * bell(t, when("stop") + 0.3, 0.2);
			pitch += 1.6 * talks * Math.sin(t * 9);
			if (t > when("do") && t < good) {
				yaw *= 0.25;
			}
			return new double[] {yaw, pitch};
		}, (t, m) -> arms(m, 30, 4, 30, 4));
		marks.put("pot", t -> POT);
		marks.put("shelf", t -> SHELF.add(1.2 * ease(t, two, 0.35) - 0.6, 0.25, 0));
		marks.put("wall", t -> WALL.add(-2.6 + 5.2 * ease(t, three, 0.6), 0.5 * Math.sin((t - three) * 14), 0));
		marks.put("head", t -> new Vec3(sits.at(t)[0], 1.6, sits.at(t)[2]));
		Random random = new Random(4);
		return new Shot(when("call"), when("end"), t -> see(0, 1.60, 1.95, 0, 1.56, 0, 0.5 * bell(t, three + 0.1, 0.3) * Math.sin(t * 50), 47), t -> {
			if (now(t, one)) {
				here(1, 1, -2, Blocks.AIR.defaultBlockState());
				spray(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DECORATED_POT.defaultBlockState()), 40, POT.x, POT.y, POT.z, 0.5, 0.15);
				spray(ParticleTypes.POOF, 14, POT.x, POT.y, POT.z, 0.4, 0.04);
				spray(ParticleTypes.LAVA, 8, POT.x, POT.y, POT.z, 0.3, 0.1);
			}
			if (t > one && t < when("blink3")) {
				spray(ParticleTypes.SMOKE, 1, POT.x, 1.1, POT.z, 0.25, 0.01);
			}
			for (int i = 0; i < 4; i++) { // it catches along the way of the light
				if (now(t, two + 0.05 + 0.1 * i)) {
					int x = -4 + i;
					for (int y = 0; y < 4; y++) {
						here(x, y, -3, fire(y));
					}
					spray(ParticleTypes.FLAME, 30, x, 2, -3.2, 1.1, 0.05);
					spray(ParticleTypes.LAVA, 5, x, 2, -3.0, 0.9, 0.1);
				}
			}
			if (t > two + 0.3 && t < three) {
				spray(ParticleTypes.LARGE_SMOKE, 1, -2.4, 3.2, -3.2, 2.2, 0.02);
				if (random.nextInt(3) == 0) {
					spray(ParticleTypes.LAVA, 1, -2.2, 1.5, -2.9, 2.0, 0.1);
				}
			}
			for (int i = 0; i < 6; i++) { // the wall goes from one side to the other, and the ceiling with it
				if (now(t, three + 0.1 * i)) {
					for (int x = -5 + 2 * i; x < -3 + 2 * i && x <= 5; x++) {
						for (int z = -6; z <= 1; z++) {
							for (int y = 0; y <= 5; y++) {
								int left = switch (x) { case -5 -> 2; case -4 -> 1; case 4 -> 1; case 5 -> 2; default -> 0; };
								boolean stays = z < -2 && y < left || z >= -2 && Math.abs(x) == 5 && y < 3 + (z + x & 1);
								if (!stays && Minecraft.getInstance().level.getBlockState(pos(x, y, z)).getBlock() != Blocks.AIR) {
									here(x, y, z, Blocks.AIR.defaultBlockState());
									if (z <= -3 && random.nextInt(3) == 0) {
										spray(new BlockParticleOption(ParticleTypes.BLOCK, random.nextBoolean() ? Blocks.BOOKSHELF.defaultBlockState() : Blocks.DARK_OAK_PLANKS.defaultBlockState()), 8, x, y, z, 1, 0.3);
									}
								}
							}
						}
					}
					double x = -4.5 + 1.8 * i;
					spray(ParticleTypes.EXPLOSION, 3, x, 2.2, -3.6, 2, 0);
					spray(ParticleTypes.LARGE_SMOKE, 24, x, 1.5, -3.8, 2.4, 0.06);
					spray(ParticleTypes.LAVA, 8, x, 1.5, -3, 1.6, 0.2);
				}
			}
			if (now(t, three + 0.65)) { // what is left still burns
				for (int[] p : new int[][] {{-4, 1, -4}, {3, 0, -4}, {-2, 0, -5}, {4, 1, -5}}) {
					if (!Minecraft.getInstance().level.getBlockState(pos(p[0], p[1] - 1, p[2])).isAir()) {
						here(p[0], p[1], p[2], Blocks.FIRE.defaultBlockState());
					}
				}
			}
			if (t > three + 0.3) {
				double[] h = sits.at(t);
				if (Math.floorMod(Math.round(t * 20), 3) == 0) { // her hair smokes
					spray(ParticleTypes.SMOKE, 1, h[0], 1.98, h[2] - 0.05, 0.3, 0.006);
				}
				spray(ParticleTypes.ASH, 3, 0, 2.2, -2, 4, 0);
				if (random.nextInt(4) == 0) {
					spray(ParticleTypes.LARGE_SMOKE, 1, -3 + 6 * random.nextDouble(), 0.5, -4, 0.6, 0.01);
				}
			}
		});
	}

	private String eyes(double t) {
		for (int i = 1; i <= 4; i++) {
			double b = when("blink" + i), shut = i == 4 ? when("white") - b : SHUT, hot = i == 3 ? 0.65 : i == 2 ? 0.45 : 0.32;
			if (t >= b - 0.05 && t < b) {
				return "me_half";
			}
			if (t >= b && t < b + shut) {
				return "me_shut";
			}
			if (i < 4 && t >= b + shut && t < b + shut + hot) {
				return "me_hot";
			}
		}
		double s = when("stare"), e = when("relief");
		if (t > s + 1.1 && t < e) { // it gets harder and harder
			double p = (t - s - 1.1) / (e - s - 1.1);
			double w = Math.sin(t * 23) * Math.sin(t * 7.1 + 1);
			return w > 1 - 1.15 * p ? "me_half" : w < -0.5 ? "me_wide" : "friend";
		}
		return "friend";
	}

	private Shot him() {
		double stare = when("stare"), relief = when("relief"), why = when("why_end"), last = when("blink4");
		sky = 0;
		person(this::eyes, t -> at(0.02 * sway(t, 5), -0.03 - 0.04 * ease(t, relief + 0.1, 0.5), 0, 2 * sway(t, 2)), t -> {
			double yaw = 4 * sway(t, 9), pitch = 2 * sway(t, 12);
			yaw += 16 * (ease(t, why - 0.1, 0.3) - ease(t, when("blink1") - 0.15, 0.2)); // thinks about it
			pitch += -9 * (ease(t, why - 0.1, 0.3) - ease(t, when("blink1") - 0.15, 0.2));
			for (String w : new String[] {"sorry1", "sorry2", "blinked", "cant", "thanks"}) {
				pitch += 8 * bell(t, when(w) + 0.22, 0.2);
			}
			pitch += 4 * bell(t, when("hi_end"), 0.25);
			for (int i = 1; i <= 3; i++) { // the light pushes his head back
				pitch += -11 * bell(t, when("blink" + i) + SHUT + 0.12, 0.16);
			}
			if (t > stare && t < relief) {
				double p = Math.pow((t - stare) / (relief - stare), 1.6);
				yaw = yaw * 0.1 + 2.6 * p * Math.sin(t * 61);
				pitch = pitch * 0.1 + 1.8 * p * Math.sin(t * 47 + 1);
			}
			pitch += -6 * (ease(t, relief + 0.1, 0.4) - ease(t, relief + 0.9, 0.4));
			return new double[] {yaw, pitch};
		}, (t, m) -> arms(m, 24, 4, 24, 4));
		for (int s = -1; s <= 1; s += 2) {
			int k = s;
			marks.put(s < 0 ? "left" : "right", t -> new Vec3(k * 0.088, 1.645, 0.25));
		}
		return new Shot(when("call"), when("end"), t -> {
			double near = ease(t, stare + 0.3, relief - stare - 0.6) * (1 - ease(t, relief + 0.05, 0.35));
			return see(0, 1.60, 1.95, 0, between(1.56, 1.64, near), 0, 0, between(47, 19, near));
		}, t -> {
		});
	}

	// ---- the rooms

	private Level built;

	private static Block of(String name) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name));
	}

	private static BlockPos pos(int x, int y, int z) {
		return new BlockPos(X + x, Y + UP + y, Z - 45 + z);
	}

	private void set(int x, int y, int z, BlockState what) {
		built.setBlock(pos(x, y, z), what, 2 | 16);
	}

	private void set(int x, int y, int z, Block what) {
		set(x, y, z, what.defaultBlockState());
	}

	/** Only in the picture. */
	private static void here(int x, int y, int z, BlockState what) {
		Minecraft.getInstance().level.setBlock(pos(x, y, z), what, 2 | 16);
	}

	private static BlockState fire(int y) {
		return Blocks.FIRE.defaultBlockState().setValue(FireBlock.NORTH, true);
	}

	private void shell(Block floor, Block wall, Block ceiling) {
		for (int x = -6; x <= 6; x++) {
			for (int z = -7; z <= 4; z++) {
				for (int y = -1; y <= 6; y++) {
					boolean in = Math.abs(x) <= 5 && z >= -5 && z <= 3;
					set(x, y, z, y == -1 && in ? floor : y == 5 && in ? ceiling : y >= 0 && y < 5 && (Math.abs(x) == 5 || z == -5 || z == 3) && in ? wall : Blocks.AIR);
				}
			}
		}
	}

	private void library() {
		shell(Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS);
		for (int y = 0; y < 5; y++) {
			for (int x = -4; x <= 4; x++) {
				if (x < 0 || x > 2) {
					set(x, y, -4, y == 4 ? Blocks.DARK_OAK_PLANKS : Blocks.BOOKSHELF);
				}
			}
			for (int z = -3; z <= 1; z++) {
				set(5, y, z, z == -1 ? Blocks.DARK_OAK_LOG : Blocks.BOOKSHELF);
				set(-5, y, z, z == -1 ? Blocks.DARK_OAK_LOG : Blocks.BOOKSHELF);
			}
		}
		for (int x = 0; x <= 2; x++) { // a window
			for (int y = 1; y <= 3; y++) {
				set(x, y, -5, Blocks.GLASS);
			}
		}
		set(1, 0, -2, Blocks.QUARTZ_PILLAR);
		set(1, 1, -2, Blocks.DECORATED_POT);
		for (int[] p : new int[][] {{-2, 4, -1}, {2, 4, -1}, {0, 4, 2}}) {
			set(p[0], p[1], p[2], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		set(0, 3, 2, Blocks.LIGHT);
	}

	private void bedroom() {
		shell(Blocks.OAK_PLANKS, of("light_blue_concrete"), of("white_concrete"));
		for (int x = -4; x <= 4; x++) { // the day comes in from above, where nobody looks
			for (int z = -4; z <= 2; z++) {
				set(x, 5, z, Blocks.AIR);
			}
		}
		for (int x = -3; x <= -2; x++) { // a window to the town
			for (int y = 1; y <= 2; y++) {
				set(x, y, -5, Blocks.GLASS);
			}
		}
		for (int i = 0; i < 2; i++) { // his bed
			set(3, 0, -4 + i, of("red_bed").defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.NORTH)
					.setValue(net.minecraft.world.level.block.BedBlock.PART, i == 0 ? net.minecraft.world.level.block.state.properties.BedPart.HEAD : net.minecraft.world.level.block.state.properties.BedPart.FOOT));
		}
		for (int[] p : new int[][] {{-4, 3, -2}, {4, 3, -2}, {0, 4, -2}, {-3, 1, 0}, {3, 1, 0}}) {
			set(p[0], p[1], p[2], Blocks.LIGHT);
		}
		set(0, 0, -4, Blocks.JUKEBOX);
		set(-4, 0, -4, Blocks.BOOKSHELF);
		set(-4, 1, -4, of("green_wool"));
		for (int x = 1; x <= 3; x++) { // a shelf
			set(x, 2, -4, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
		}
		set(1, 3, -4, Blocks.CREEPER_HEAD);
		set(2, 3, -4, Blocks.POTTED_CACTUS);
		set(3, 3, -4, Blocks.BOOKSHELF);
	}

	// ---- the town

	private static final Map<String, String> SPELLS = Map.ofEntries(Map.entry("COFFEE", "CFOFEE"), Map.entry("PIZZA", "PZZIAA"), Map.entry("BOOKS", "BOKOSS"), Map.entry("GAMES", "GMAEES"), Map.entry("BURGER", "BUGRRER"), Map.entry("SHOES", "SHOEOES"),
			Map.entry("FLOWERS", "FLWOERRS"), Map.entry("PHONES", "PHOENHS"), Map.entry("SUSHI", "SUHISH"), Map.entry("MUSIC", "MUISCC"), Map.entry("BAKERY", "BAEKRYY"), Map.entry("TOYS", "TOTYS"), Map.entry("GYM", "GYMM"), Map.entry("CINEMA", "CNIEMAA"), Map.entry("SALON", "SLAONN"), Map.entry("MARKET", "MRAKETT"));

	/** What stands over the shops is nearly a word. */
	private void wrong() {
		SPELLS.forEach(this::word);
	}

	private void word(String is, String will) {
		stage.say("execute as @e[type=text_display,nbt={text:{text:\"" + is + "\"}}] run data modify entity @s text.text set value \"" + will + "\"");
	}

	private static final Map<java.util.UUID, Double> parked = new java.util.concurrent.ConcurrentHashMap<>();

	private void traffic(double t) {
		stage.soon(player -> {
			List<Entity> all = new ArrayList<>();
			player.level().getAllEntities().forEach(all::add);
			for (Entity e : all) {
				boolean up = e.entityTags().contains("lane_up");
				if (up || e.entityTags().contains("lane_down")) {
					double z = parked.computeIfAbsent(e.getUUID(), k -> e.getZ());
					e.setPos(e.getX(), e.getY(), z + t * 7 * (up ? -1 : 1));
				}
			}
		});
	}
}
