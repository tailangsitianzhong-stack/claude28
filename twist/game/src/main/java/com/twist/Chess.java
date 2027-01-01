package com.twist;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleFunction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * "In this town, if you larp at chess, you explode": the man in the suit on the green, the one in the café, the loud one upstairs, and the one with the
 * white skin who walks past them all. How people walk and look is cut out of recordings by tools/chess.py.
 */
final class Chess extends Scene {
	private static final int X = 0, Y = -60, Z = 0;
	private static final int BEFORE = 15;
	private final List<Folk> folk = new ArrayList<>();
	private final List<Runnable> later = new ArrayList<>();

	private interface Shot {
		Eye at(double t);
	}

	/** Once, in the tick in which its moment comes. */
	private record Event(double t, Runnable what) {
	}

	private final List<Event> events = new ArrayList<>();

	Chess(Stage stage, Takes takes) {
		super(stage, takes);
	}

	void run(String name) {
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say("weather clear");
		stage.say("time set " + Twist.word("TWIST_TIME", "2600"));
		stage.server(player -> {
			java.util.List<net.minecraft.world.entity.Entity> wild = new java.util.ArrayList<>();
			player.level().getAllEntities().forEach(wild::add);
			wild.stream().filter(e -> e instanceof net.minecraft.world.entity.Mob).forEach(net.minecraft.world.entity.Entity::discard); // slimes like flat land
			return null;
		});
		if (name.equals("c_build")) {
			for (int z = -140; z <= 160; z += 75) { // so that all of it is there
				stage.say(String.format(Locale.ROOT, "tp @s 0 20 %d", z));
				stage.ticks(60);
			}
			stage.say("tp @s 0 0 0");
			stage.ticks(20);
			stage.server(player -> {
				for (int x = -11; x <= 11; x++) {
					for (int z = -12; z <= 13; z++) {
						player.level().getChunk(x, z);
					}
				}
				return null;
			});
			new Burg(stage, X, Y, Z).build();
			stage.server(player -> player.level().getServer().saveEverything(true, true, true));
			stage.ticks(40);
			return;
		}
		Cast.ground = new Cast.Ground(new Vec3(X + 0.5, Y, Z + 0.5), 0);
		Cast.life = Cast.on = true;
		double[] long_ = {3};
		List<Folk.Track> tracks = new ArrayList<>();
		Path file = Path.of(Twist.word("TWIST_FOLK", "folk"), name + ".tsv");
		if (Files.exists(file)) {
			tracks.addAll(Folk.Track.read(file));
		}
		Folk.Track lead = tracks.stream().filter(Folk.Track::leads).findFirst().orElse(null);
		tracks.remove(lead);
		Hero hero = lead == null ? null : new Hero(lead);
		double[] at = switch (name) {
			case "c_open", "c_bang" -> new double[] {8, 6, -13};
			case "c_cafe", "c_bob", "c_blast", "c_alien" -> new double[] {8, 7.5, 8};
			case "c_board" -> new double[] {-15, 2, 28};
			default -> new double[] {0, 6, 29};
		};
		stage.say(String.format(Locale.ROOT, "tp @s %.1f %.1f %.1f", at[0], Y + at[1], at[2]));
		stage.ticks(10);
		Shot shot = stage.game(() -> {
			Cast.now = 0;
			return switch (name) {
				case "c_open" -> open(hero, long_);
				case "c_bang" -> bang(hero, long_);
				case "c_cafe" -> cafe(hero, long_);
				case "c_bob" -> bob(long_);
				case "c_blast" -> blast(hero, long_);
				case "c_alien" -> alien(hero, long_);
				case "c_house" -> house(hero, long_);
				case "c_fly" -> fly(long_);
				case "c_board" -> board(long_);
				default -> throw new IllegalArgumentException(name);
			};
		});
		stage.game(() -> Eye.now = shot.at(0));
		stage.ticks(60);
		takes.land();
		stage.game(() -> {
			Folk.now = 0;
			var level = Minecraft.getInstance().level;
			for (Folk.Track track : tracks) {
				Folk one = new Folk(track, X + 0.5, Y, Z + 0.5);
				one.setId(900000 + folk.size());
				level.addEntity(one);
				folk.add(one);
			}
		});
		for (int i = 1; i <= BEFORE; i++) {
			Folk.now = i;
			stage.tick();
		}
		film = new Film(stage, name);
		film.camera = (t, part) -> {
			Cast.at(t);
			if (Twist.word("TWIST_VIEW", "").isEmpty()) {
				return shot.at(t);
			}
			String[] v = Twist.word("TWIST_VIEW", "").split(" "); // to check how somebody sits: from there, to there, lens
			return eye(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]), Double.parseDouble(v[3]), Double.parseDouble(v[4]), Double.parseDouble(v[5]), 0, Double.parseDouble(v[6]));
		};
		roll(Twist.number("TWIST_LONG", 0) > 0 ? Twist.number("TWIST_LONG", 0) / 100.0 : long_[0], t -> {
			Folk.now = BEFORE + 1 + (int) Math.round(t * 20);
			for (Event e : events) {
				if (at(t, e.t)) {
					e.what.run();
				}
			}
		});
		film.end();
		stage.game(() -> {
			folk.forEach(Folk::discard);
			Cast.clear();
			Bits.ALL.clear();
		});
	}

	// ---- the camera

	private static Eye eye(double x, double y, double z, double toX, double toY, double toZ, double roll, double lens) {
		return Eye.look(Cast.ground.at(x, y, z), Cast.ground.at(toX, toY, toZ), roll, lens);
	}

	private static double mix(double a, double b, double p) {
		return a + (b - a) * p;
	}

	private static double[] mix(double[] a, double[] b, double p) {
		double[] c = new double[a.length];
		for (int i = 0; i < a.length; i++) {
			c[i] = mix(a[i], b[i], p);
		}
		return c;
	}

	private static Eye eye(double[] e) {
		return eye(e[0], e[1], e[2], e[3], e[4], e[5], e[6], e[7]);
	}

	/** Held in the hand, and shaken by a bang at that moment. */
	private static Eye held(Eye e, double t, double bang, double strong) {
		double a = t - bang, k = a < 0 ? 0 : strong * Math.exp(-a * 5.5);
		double yaw = .22 * Math.sin(t * 1.9 + 1) + .1 * Math.sin(t * 4.7) + k * 2.6 * Math.sin(a * 61);
		double pitch = .18 * Math.sin(t * 2.3 + 3) + .08 * Math.sin(t * 5.9 + 2) + k * 3.2 * Math.sin(a * 73 + 1);
		return new Eye(e.at(), (float) (e.yaw() + yaw), (float) (e.pitch() + pitch), (float) (e.roll() + k * 2.2 * Math.sin(a * 53 + 2)), e.lens());
	}

	// ---- who plays

	private static double sway(double t, double seed) {
		return 0.55 * Math.sin(t * 0.9 + seed) + 0.3 * Math.sin(t * 1.73 + seed * 2.3) + 0.15 * Math.sin(t * 3.1 + seed * 5.1);
	}

	/** Goes as a player once did; the body follows the feet and the head as the game does it. */
	private static final class Hero {
		final double[][] steps;
		final double[] body;

		Hero(Folk.Track track) {
			steps = track.steps();
			body = new double[steps.length];
			body[0] = steps[0][3];
			for (int i = 1; i < steps.length; i++) {
				double dx = steps[i][0] - steps[i - 1][0], dz = steps[i][2] - steps[i - 1][2], head = steps[i][3], b = body[i - 1], to = b;
				if (dx * dx + dz * dz > 0.0025) {
					double way = Math.toDegrees(Math.atan2(-dx, dz)), off = Math.abs(Mth.wrapDegrees(way - head));
					to = off > 95 && off < 265 ? way - 180 : way;
				}
				b += Mth.wrapDegrees(to - b) * 0.3;
				double off = Mth.wrapDegrees(head - b);
				if (Math.abs(off) > 50) {
					b += off - Math.signum(off) * 50;
				}
				body[i] = b;
			}
		}

		/** x, y, z, body, head, pitch. */
		double[] at(double t) {
			double s = Math.clamp(BEFORE + t * 20, 0, steps.length - 1.001);
			int i = (int) s;
			double p = s - i;
			double[] a = steps[i], b = steps[i + 1];
			return new double[] {mix(a[0], b[0], p), mix(a[1], b[1], p), mix(a[2], b[2], p), mix(body[i], body[i + 1], p), mix(a[3], b[3], p), mix(a[4], b[4], p)};
		}
	}

	private interface Limbs {
		void of(double t, HumanoidModel<?> m);
	}

	/** head: yaw and pitch of the world; there: below 0 when he is not there any more. */
	private static void person(DoubleFunction<String> skin, Cast.Path_ path, DoubleFunction<double[]> head, Limbs limbs, DoubleFunction<Double> there, boolean sits) {
		Cast.Someone one = new Cast.Someone(skin);
		Cast.<AvatarRenderState>add(one, path, (t, s) -> {
			double[] h = head.apply(t);
			s.yRot = (float) Mth.wrapDegrees(h[0] - s.bodyRot);
			s.xRot = (float) h[1];
			s.isPassenger = sits;
			if (there.apply(t) < 0) {
				s.isInvisible = true;
				s.scale = 0.001f;
				s.shadowRadius = 0;
				return;
			}
			Cast.shape(s, m -> limbs.of(t, m));
		});
	}

	private static double gone(double t, double bang) {
		return t >= bang ? -1 : 0;
	}

	private static void hero(Hero hero, Limbs limbs) {
		person(t -> "friend", hero::at, t -> new double[] {hero.at(t)[4], hero.at(t)[5]}, limbs, t -> 0.0, false);
	}

	private static final Limbs FREE = (t, m) -> {
	};

	// ---- bangs

	/**
	 * A real explosion of the game. What stood there flies: every block of a ball around it either falls apart or goes off on its own way. along: the
	 * direction most of it takes.
	 */
	private void boom(double x, double y, double z, double wide, double low, double power, double flies, Vec3 along, float strength) {
		stage.soon(player -> {
			var level = player.level();
			Vec3 o = Cast.ground.at(x, y, z);
			Random random = new Random(9);
			int r = (int) Math.ceil(wide);
			BlockPos m = BlockPos.containing(o);
			for (Display d : level.getEntitiesOfClass(Display.class, AABB.ofSize(o, 2 * wide, 2 * wide, 2 * wide))) {
				d.discard();
			}
			List<BlockPos> all = new ArrayList<>();
			for (BlockPos p : BlockPos.betweenClosed(m.offset(-r, -r, -r), m.offset(r, r, r))) {
				Vec3 c = Vec3.atCenterOf(p);
				if (c.distanceTo(o) < wide * (0.82 + 0.3 * random.nextDouble()) && p.getY() >= Y + low && !level.getBlockState(p).isAir()) {
					all.add(p.immutable());
				}
			}
			for (BlockPos p : all) {
				BlockState state = level.getBlockState(p);
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
				if (random.nextDouble() < flies && state.getFluidState().isEmpty()) {
					FallingBlockEntity one = FallingBlockEntity.fall(level, p, state);
					level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
					one.dropItem = false;
					one.disableDrop();
					Vec3 way = Vec3.atCenterOf(p).subtract(o).normalize();
					double k = power * (0.55 + 0.75 * random.nextDouble());
					one.setDeltaMovement(way.scale(k).add(along.scale(k * 1.3)).add(0.06 * random.nextGaussian(), 0.12 + 0.3 * random.nextDouble() * power, 0.06 * random.nextGaussian()));
				}
			}
			if (strength > 0) {
				level.explode(null, o.x, o.y, o.z, strength, false, Level.ExplosionInteraction.NONE);
			}
		});
	}

	private void sound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> what, double x, double y, double z, float loud, float high) {
		stage.soon(player -> {
			Vec3 o = Cast.ground.at(x, y, z);
			player.level().playSound(null, o.x, o.y, o.z, what, SoundSource.BLOCKS, loud, high);
		});
	}

	private void event(double t, Runnable what) {
		events.add(new Event(t, what));
	}

	/** Thrown up, it turns, comes down and stays where it falls. */
	private static DoubleFunction<Bits.Place> thrown(Vec3 from, Vec3 speed, double t0, double spin, Random random, double floor, double scale) {
		org.joml.Vector3f axis = new org.joml.Vector3f((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian()).normalize();
		double g = 15, drop = speed.y + Math.sqrt(speed.y * speed.y + 2 * g * (from.y - floor)), land = drop / g;
		double turn = random.nextDouble() * 360;
		return t -> {
			double a = t - t0;
			if (a < 0) {
				return null;
			}
			double f = Math.min(a, land), on = Math.max(0, a - land), hop = on > 0 && on < 0.28 ? 1.9 * on - 6.8 * on * on : 0, slide = land + 0.16 * (1 - Math.exp(-on * 7));
			Vec3 p = new Vec3(from.x + speed.x * slide, on > 0 ? floor + Math.max(0, hop) : from.y + speed.y * f - g * f * f / 2, from.z + speed.z * slide);
			Quaternionf free = new Quaternionf().rotateAxis((float) Math.toRadians(spin * f), axis), lies = new Quaternionf().rotateY((float) Math.toRadians(turn + 60 * (1 - Math.exp(-on * 6)))).rotateZ((float) (Math.PI / 2));
			return new Bits.Place(Cast.ground.at(p), on > 0 ? free.slerp(lies, (float) Math.min(1, on / 0.2)) : free, scale);
		};
	}

	// ---- the man in the suit, on the green

	private static final double TX = Burg.TABLES[0][0], TZ = Burg.TABLES[0][1];
	private static final double SIT = -0.086; // the seats are half a block high: so he sits on one, not in it

	private static void suited(DoubleFunction<Double> there, double seed, double looks, double when) {
		person(t -> "larper", t -> new double[] {TX + 1.13, SIT, TZ, 90}, t -> new double[] {90 + 3 * sway(t, seed), mix(16, looks, ease(t, when, .28)) + 1.5 * sway(t, seed + 2)}, (t, m) -> {
			m.rightArm.xRot = -1.38f + 0.02f * (float) sway(t, 4); // his hands at the edge of the table
			m.rightArm.yRot = -0.42f;
			m.rightArm.zRot = 0;
			m.leftArm.xRot = -1.38f;
			m.leftArm.yRot = 0.42f;
			m.leftArm.zRot = 0;
		}, there, true);
	}

	/** What stands on his board: column, row, kind, white. */
	private static final String[] GAME = {"r.bqkb.r", "pp...ppp", "..n.pn..", "..pp....", "...P....", "..N.PN..", "PPP..PPP", "R.BQKB.R"};

	private static List<double[]> spots(List<Character> kinds) {
		List<double[]> all = new ArrayList<>();
		for (int r = 0; r < 8; r++) {
			for (int c = 0; c < 8; c++) {
				char k = GAME[r].charAt(c);
				if (k != '.') {
					kinds.add(k);
					all.add(new double[] {TX - .385 + .11 * (7 - r), .99, TZ - .385 + .11 * c}); // his own men are white
				}
			}
		}
		return all;
	}

	private static List<Bits.Box> man(char k) {
		return Bits.man(Character.toLowerCase(k), Character.isUpperCase(k) ? 0x2B2422 : 0xF3ECDD);
	}

	private static void men(double bang) {
		List<Character> kinds = new ArrayList<>();
		List<double[]> spots = spots(kinds);
		Random random = new Random(21);
		for (int i = 0; i < spots.size(); i++) {
			double[] s = spots.get(i);
			Vec3 from = new Vec3(s[0], s[1], s[2]);
			double way = random.nextDouble() * 2 * Math.PI, far = .8 + 3.1 * random.nextDouble();
			var flies = thrown(from, new Vec3(Math.cos(way) * far - 1.6, 5.2 + 4.2 * random.nextDouble(), Math.sin(way) * far), bang, 500 + 700 * random.nextDouble(), random, 0.06, 1.25);
			Quaternionf stands = new Quaternionf().rotateY((float) (Character.isUpperCase(kinds.get(i)) ? Math.PI / 2 : -Math.PI / 2));
			Bits.add(man(kinds.get(i)), t -> t < bang ? new Bits.Place(Cast.ground.at(from), stands, .9) : flies.apply(t));
		}
	}

	private Shot open(Hero hero, double[] long_) {
		long_[0] = 3.3;
		hero(hero, FREE);
		suited(t -> 0.0, 2, -7, 1.7);
		men(99);
		return t -> {
			double[] h = hero.at(t);
			double go = ease(t, .72, 1.1), near = ease(t, 1.5, .95);
			double[] with = {4.9, 1.45, h[2] + 3.5, h[0] - .15, 1.28, h[2], 0, 62};
			double[] to = {mix(8.9, 9.6, near), mix(2.0, 1.9, near), TZ, TX + 1.1, mix(1.2, 1.44, near), TZ, 0, mix(50, 27, near)};
			double[] e = mix(with, to, go);
			e[3] = mix(with[3], to[3], ease(t, .6, .9));
			return held(eye(e), t, 99, 0);
		};
	}

	private Shot bang(Hero hero, double[] long_) {
		double bang = .6;
		long_[0] = 1.7;
		hero(hero, FREE);
		suited(t -> gone(t, bang), 2, -7, -1);
		men(bang);
		event(bang, () -> boom(TX + .9, .9, TZ, 2.1, -1, .34, .55, new Vec3(-.25, .2, 0), 2.6f));
		return t -> {
			double back = ease(t, 0, .5);
			double[] near = {TX - .45, 1.72, TZ, TX + 1.0, 1.53, TZ, 0, 27}, far = {2.9, 1.75, -10.9, TX - .2, 1.35, TZ + .25, 0, 54};
			return held(eye(mix(near, far, back)), t, bang, 1);
		};
	}

	// ---- the café

	private static final double CX = Burg.FRONT + 5, CZ = Burg.CAFE[0] + 6;
	/** One turn of the knight around his head, as long as two beats of the music; tools/chess_edit.py cuts to it. */
	static final double TURN = Twist.number("TWIST_TURN", 665) / 1000.0;

	private static void bobs(DoubleFunction<Double> there, double from) {
		person(t -> "streamer", t -> new double[] {CX + .87 + .02 * Math.sin(2 * Math.PI * (t + from) / TURN), SIT + .012 * Math.cos(4 * Math.PI * (t + from) / TURN), CZ, 90},
				t -> new double[] {90 + 7 * Math.sin(2 * Math.PI * (t + from) / TURN + .6), 2 + 5 * Math.cos(4 * Math.PI * (t + from) / TURN)}, (t, m) -> {
					double a = 2 * Math.PI * (t + from) / TURN;
					float lean = (float) (.13 * Math.sin(a));
					m.body.zRot = lean;
					m.head.zRot = (float) (.30 * Math.sin(a + .25));
					float up = 12; // the body leans from the hips, and takes all above it along
					for (var p : List.of(m.head, m.leftArm, m.rightArm, m.body)) {
						p.x += (float) Math.sin(lean) * up;
					}
					m.body.x = (float) Math.sin(lean) * up;
					m.head.y += (float) (.5 * Math.cos(2 * a));
					m.rightArm.xRot = m.leftArm.xRot = -1.5f;
					m.rightArm.yRot = -.36f;
					m.leftArm.yRot = .36f;
					m.rightArm.zRot = m.leftArm.zRot = 0;
				}, there, true);
	}

	private static Quaternionf towards(double yaw, double tilt) {
		return new Quaternionf().rotateY((float) Math.toRadians(-yaw)).rotateZ((float) Math.toRadians(tilt));
	}

	/** The knight and the "!!" go round his head, one always opposite the other, and turn to whoever looks. */
	private static void circling(double from, double until) {
		for (int k = 0; k < 2; k++) {
			double off = k * Math.PI;
			Bits.add(k == 0 ? Bits.knight() : Bits.brilliant(), t -> {
				double a = 2 * Math.PI * (t + from) / TURN + off;
				return t >= until ? null : new Bits.Place(Cast.ground.at(CX + .82 - .58 * Math.cos(a), 1.61 + .05 * Math.sin(a * 2), CZ + .66 * Math.sin(a)), towards(90, -14 + 10 * Math.sin(a)), 1);
			});
		}
	}

	/** So long the shot before them lasts: they go on with the same turn. */
	private static final double WALK = 3.0, BOB = 2.6;

	private Shot cafe(Hero hero, double[] long_) {
		long_[0] = WALK;
		hero(hero, FREE);
		bobs(t -> 0.0, 0);
		circling(0, 99);
		return t -> {
			double[] h = hero.at(t);
			double near = ease(t, 1.75, 1.25);
			double[] with = {.9, 1.45, h[2] - .2, 8, 1.5, h[2] + .5, 0, 56}, to = {7.55, 1.62, 7.0, CX + .8, 1.42, CZ - .08, 0, 44};
			return held(eye(mix(with, to, near)), t, 99, 0);
		};
	}

	private Shot bob(double[] long_) {
		long_[0] = BOB;
		bobs(t -> 0.0, WALK);
		circling(WALK, 99);
		return t -> {
			double p = ease(t, 0, BOB);
			return held(eye(CX - mix(2.15, 1.8, p), 1.56, CZ, CX + .82, 1.48, CZ - .06, 0, mix(56, 52, p)), t, 99, 0);
		};
	}

	private Shot blast(Hero hero, double[] long_) {
		long_[0] = 1.9;
		hero(hero, (t, m) -> {
			float up = (float) (ease(t, .1, .22) * (1 - ease(t, .8, .35))); // an arm before his face
			m.leftArm.xRot = Mth.lerp(up, m.leftArm.xRot, -1.9f);
			m.leftArm.yRot = Mth.lerp(up, m.leftArm.yRot, .5f);
		});
		event(.05, () -> {
			boom(CX - .5, 1.3, CZ, 5.6, 0, .42, .34, new Vec3(-.75, .1, 0), 4);
			sound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.GLASS_BREAK), 9, 1.5, CZ, 2, .9f);
			sound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.GLASS_BREAK), 9, 1.5, CZ + 3, 2, 1.1f);
		});
		Random random = new Random(4);
		for (int i = 0; i < 240; i++) { // the pane, in little pieces
			double s = .03 + .09 * random.nextDouble();
			Bits.add(List.of(Bits.box(0, 0, 0, s, s * (.5 + random.nextDouble()), .012, random.nextInt(3) == 0 ? 0xFFFFFF : 0xCFE6EA)),
					thrown(new Vec3(Burg.FRONT - .5, .3 + 4 * random.nextDouble(), Burg.CAFE[0] + 1 + 10 * random.nextDouble()), new Vec3(-3 - 7 * random.nextDouble(), 1 + 4 * random.nextDouble(), 2.5 * random.nextGaussian()), .05, 900, random, .01, 1));
		}
		Vec3 from = new Vec3(9, 1.6, CZ);
		Bits.add(Bits.brilliant(), t -> { // it comes out on its edge and rolls away
			double a = t - .08;
			if (a < 0) {
				return null;
			}
			double x = mix(from.x, 5.3, Math.min(1, a / .55)), y = a < .5 ? 1.6 + 2.2 * a - 9.2 * a * a : .27 + Math.max(0, 2.0 * (a - .5) - 7.5 * (a - .5) * (a - .5)), z = CZ + 1.2 * a + 3.1 * a * a;
			return new Bits.Place(Cast.ground.at(x, Math.max(.27, y), z), new Quaternionf().rotateY((float) Math.toRadians(-90 - 20 * Math.max(0, 1 - a))).rotateZ((float) (-(z - CZ) / .27)), 1);
		});
		return t -> held(eye(.3 - .1 * t, 1.55, 13.0 + .4 * t, 7.1, 1.75, 6.9 + 1.1 * ease(t, .9, 1), 0, 62), t, .05, 1.25);
	}

	// ---- the green one

	/** He is seen, the lane again, and the bang: on the beats of his song, like in tools/chess_edit.py. */
	private static final double SEEN = 1.45, WIDE = 4.56, GREEN = 4.99;
	private static final double AX = .6, AY = 2.3, AZ = 24, TURNED = 17; // degrees: so the sky is behind him, and not the tower

	/** He does not move at all: he is pushed past, as in the clip. */
	private static double[] glides(double t) {
		double[] a = beside(.17 - .36 * (t - SEEN) / (WIDE - SEEN), 0);
		return new double[] {a[0], AY, a[1], 180 - TURNED};
	}

	/** So far to the left and so far behind him, for whoever stands before him. */
	private static double[] beside(double left, double behind) {
		double a = Math.toRadians(TURNED), c = Math.cos(a), s = Math.sin(a);
		return new double[] {AX + left * c + behind * s, AZ - left * s + behind * c};
	}

	private Shot alien(Hero hero, double[] long_) {
		long_[0] = 5.9;
		hero(hero, FREE);
		person(t -> "alien", Chess::glides, t -> new double[] {180 - TURNED, 2}, (t, m) -> {
			for (var p : List.of(m.rightArm, m.leftArm, m.rightLeg, m.leftLeg)) {
				p.xRot = p.yRot = p.zRot = 0;
			}
			m.rightArm.zRot = .05f;
			m.leftArm.zRot = -.05f;
		}, t -> gone(t, GREEN), false);
		Quaternionf facing = new Quaternionf().rotateY((float) Math.toRadians(TURNED));
		Bits.add(Bits.feelers(), t -> {
			double[] a = glides(t);
			return t >= GREEN ? null : new Bits.Place(Cast.ground.at(a[0], a[1] + 1.87, a[2]), facing, 1);
		});
		Bits.add(Bits.small(), t -> { // the small one goes the same way, nearer and faster
			double[] a = beside(.60 - 1.05 * (t - SEEN) / (WIDE - SEEN), -.75);
			return t >= GREEN ? null : new Bits.Place(Cast.ground.at(a[0], AY + .87, a[1]), facing, 1);
		});
		Bits.add(Bits.saucer(), t -> {
			double[] a = beside(1.35 - 2.3 * (t - SEEN) / (WIDE - SEEN), 2.4);
			return t >= GREEN ? null : new Bits.Place(Cast.ground.at(a[0], AY + 3.35 + .05 * Math.sin(t * 2), a[1]), new Quaternionf().rotateZ((float) (.3 - .1 * Math.sin(t * 1.3))).rotateY((float) (t * 2)), 1);
		});
		Bits.add(Bits.brilliant(), t -> { // still rolling
			double z = hero.at(0)[2] - 1.5 + 4.1 * t;
			return t >= SEEN ? null : new Bits.Place(Cast.ground.at(4.75 + .1 * Math.sin(t * 3), .27, z), new Quaternionf().rotateY((float) Math.toRadians(-90)).rotateZ((float) (-z / .27)), 1);
		});
		event(GREEN, () -> boom(AX, AY + .9, AZ, .5, 1, 0, 0, Vec3.ZERO, 3));
		Random random = new Random(31);
		int[] colours = {0x58B35C, 0x6CC46A, 0x1D1D22, 0x1D1D22, 0xB9C0C8, 0x8E96A0, 0x8C9A62, 0xE08A3C};
		for (int i = 0; i < 90; i++) { // what is left of the three
			double s = .04 + .1 * random.nextDouble(), way = random.nextDouble() * 2 * Math.PI, far = 1 + 4 * random.nextDouble();
			Bits.add(List.of(Bits.box(0, 0, 0, s, s, s, colours[random.nextInt(colours.length)])),
					thrown(new Vec3(AX + .3 * random.nextGaussian(), AY + .3 + 1.4 * random.nextDouble(), AZ), new Vec3(Math.cos(way) * far, 1 + 5 * random.nextDouble(), Math.sin(way) * far - 1), GREEN, 700, random, .02, 1));
		}
		return t -> {
			double[] h = hero.at(t);
			if (t < SEEN) {
				return held(eye(2.5, 1.0, h[2] + 3.5, h[0] - .15, 1.35, h[2] + .1, 0, 60), t, 99, 0);
			}
			if (t < WIDE) {
				double[] a = beside(0, -2.15);
				return held(eye(a[0], AY + 1.0, a[1], AX, AY + 1.55, AZ, 0, 46), t, 99, 0);
			}
			return held(eye(6.9, 1.15, h[2] - 3.3, 1.3, 2.5, h[2] + 6.2, 0, 62), t, GREEN, 1.1);
		};
	}

	// ---- the house with the loud one upstairs

	private static final double LZ = (Burg.LOUD[0] + Burg.LOUD[1]) / 2.0;

	private static void loud(double until) {
		person(t -> "caster", t -> new double[] {Burg.FRONT + .1, 4.2, LZ, -90}, t -> new double[] {-90 + 10 * Math.sin(t * 6.1), -4 + 5 * Math.sin(t * 9.1)}, (t, m) -> { // his back to the lane: nobody sees who it is
			float wild = (float) ease(t, .75, .25);
			m.rightArm.xRot = Mth.lerp(wild, -.3f, -2.85f + .25f * (float) Math.sin(t * 19));
			m.leftArm.xRot = Mth.lerp(wild, -.3f, -2.85f + .25f * (float) Math.sin(t * 19 + 1.1));
			m.rightArm.zRot = -.2f * wild;
			m.leftArm.zRot = .2f * wild;
		}, t -> t >= until ? -1.0 : 0.0, false);
		Bits.add(man('r'), t -> t >= until ? null : new Bits.Place(Cast.ground.at(Burg.FRONT + .1, 6.2 + .05 * Math.sin(t * 19), LZ + .3), new Quaternionf().rotateZ((float) (.2 * Math.sin(t * 19))), 2.2 * ease(t, .8, .2)));
	}

	/** When the house goes off, in the shot before it. */
	private static final double ROOK = 3.0;

	private void burst() {
		boom(Burg.FRONT + 3, 6.2, LZ, 5.9, 3.6, .5, .55, new Vec3(-.45, .25, 0), 5);
	}

	private Shot house(Hero hero, double[] long_) {
		long_[0] = ROOK + .3;
		Hero h = hero;
		person(t -> "friend", t -> {
			double[] p = h.at(t);
			double a = Math.max(0, t - ROOK - .03);
			return new double[] {p[0] - 17 * a, p[1] + 5.5 * a - 8 * a * a, p[2] - .6 * a, p[3]};
		}, t -> new double[] {h.at(t)[4], h.at(t)[5]}, (t, m) -> flung(m, t - ROOK - .03), t -> 0.0, false);
		loud(ROOK + .04);
		event(ROOK, this::burst);
		double lies = 29.0;
		Bits.add(Bits.brilliant(), t -> { // it rolls beside him, leans, and lies down
			double roll = Math.min(t, 1.15), p = roll / 1.15, z = lies - 7.2 * (1 - p) * (1 - p * .25), lean = 90 * Math.pow(Math.clamp((t - .85) / .5, 0, 1), 2.2), shiver = t > 1.35 ? 9 * Math.exp(-(t - 1.35) * 8) * Math.abs(Math.sin((t - 1.35) * 30)) : 0;
			return new Bits.Place(Cast.ground.at(5.2 + .2 * Math.sin(p * 3), .05 + .22 * Math.cos(Math.toRadians(lean)), z), new Quaternionf().rotateY((float) Math.toRadians(-90 + 25 * p * p)).rotateX((float) Math.toRadians(lean - shiver)).rotateZ((float) (-(z - lies) / .27)), 1);
		});
		return t -> {
			double[] p = h.at(Math.min(t, ROOK));
			double up = ease(t, 1.3, .7);
			double[] low = {1.9, .8, p[2] + 4.3, p[0] - .1, 1.15, p[2] + .3, 0, 62}, high = {.2, .95, p[2] + 4.7, 7.3, 3.95, p[2] + .5, 0, 60};
			return held(eye(mix(low, high, up)), t, ROOK, 1.3);
		};
	}

	/** Arms and legs of somebody who has no say in where he goes. */
	private static void flung(HumanoidModel<?> m, double a) {
		if (a <= 0) {
			return;
		}
		float on = (float) Math.min(1, a / .12);
		m.root().zRot = on * (float) (-.35 - 2.2 * a);
		m.root().xRot = on * (float) (-.5 - 1.2 * a);
		m.rightArm.xRot = Mth.lerp(on, m.rightArm.xRot, (float) (-2.3 + .6 * Math.sin(a * 23)));
		m.leftArm.xRot = Mth.lerp(on, m.leftArm.xRot, (float) (-1.9 + .6 * Math.sin(a * 19 + 1)));
		m.rightArm.zRot = on * .7f;
		m.leftArm.zRot = on * -.7f;
		m.rightLeg.xRot = Mth.lerp(on, m.rightLeg.xRot, (float) (-.7 + .5 * Math.sin(a * 21)));
		m.leftLeg.xRot = Mth.lerp(on, m.leftLeg.xRot, (float) (.35 + .5 * Math.sin(a * 17 + 2)));
	}

	private static final double WZ = Burg.BOARD;

	/** From across the lane: the house goes up, and he goes through the window of the school. */
	private Shot fly(double[] long_) {
		long_[0] = 1.05;
		double go = .06, hit = .58;
		person(t -> "friend", t -> {
			double p = Math.clamp((t - go) / (hit - go), 0, 1.5);
			return new double[] {mix(6.2, -Burg.FRONT, p), 2.6 * 4 * p * (1 - p) * .42 + mix(.9, 1.0, p), mix(28.8, WZ, p), 90};
		}, t -> new double[] {90 + 60 * Math.sin(t * 9), -20}, (t, m) -> flung(m, t - go + .1), t -> 0.0, false);
		event(0, this::burst);
		event(hit - .03, () -> {
			boom(-Burg.FRONT, 2, WZ, 2.0, 1, .3, .5, new Vec3(-.8, 0, 0), 0);
			sound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.GLASS_BREAK), -9, 1.5, WZ, 2, .9f);
			sound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.GLASS_BREAK), -9, 1.5, WZ + 1, 2, 1.15f);
		});
		Random random = new Random(8);
		for (int i = 0; i < 130; i++) {
			double s = .04 + .1 * random.nextDouble();
			Bits.add(List.of(Bits.box(0, 0, 0, s, s, .012, 0xDDEEF0)), thrown(new Vec3(-Burg.FRONT + .5, 1 + 2.2 * random.nextDouble(), WZ + 1.6 * random.nextGaussian()), new Vec3(1 + 3 * random.nextGaussian(), 1 + 3 * random.nextDouble(), 1.6 * random.nextGaussian()), hit, 900, random, .01, 1));
		}
		return t -> {
			double p = ease(t, .1, .52);
			return held(eye(-2.4, 1.5, 37.4, mix(5.5, -8.2, p), mix(4.4, 1.9, p), mix(29, 28.2, p), 0, mix(68, 60, p)), t, .02, 1.1);
		};
	}

	// ---- before the blackboard

	/** When he sits as in the photograph, and when he goes off in the middle of the word. */
	static final double POSE = 1.0, END = Twist.number("TWIST_END", 205) / 100.0;

	private Shot board(double[] long_) {
		long_[0] = END + .5;
		double hit = .16, slide = .42, sits = .85, wall = Burg.WALL + .42;
		person(t -> "friend", t -> {
			double down = Math.pow(Math.clamp((t - slide) / (sits - slide), 0, 1), 1.7);
			double in = Math.clamp(t / hit, 0, 1);
			return new double[] {mix(-10.5, wall - .1 + .1 * down, in), mix(mix(1.5, 1.35, in), -.56, down) + (t > sits ? .05 * Math.exp(-(t - sits) * 14) * Math.sin((t - sits) * 40) : 0), WZ + .55, mix(-90, -150, ease(t, slide, .45))};
		}, t -> {
			double p = ease(t, slide + .1, .5);
			return new double[] {mix(-90, -147, p), mix(mix(-10, 24, ease(t, slide, .2)), -5, ease(t, sits, .3)) + 3.5 * Math.sin((t - 1.3) * 11) * ease(t, 1.25, .1) * (1 - ease(t, 1.85, .15))};
		}, (t, m) -> {
			float p = (float) ease(t, slide, .48), splat = 1 - p, in = (float) Math.clamp(t / hit, 0, 1);
			m.rightArm.xRot = Mth.lerp(p, -.2f, .16f); // it hangs down to the cup
			m.rightArm.zRot = Mth.lerp(p, 1.9f, .42f);
			m.rightArm.yRot = 0;
			m.leftArm.xRot = Mth.lerp(p, -.2f, .34f);
			m.leftArm.zRot = Mth.lerp(p, -1.9f, -.3f);
			m.leftArm.yRot = 0;
			m.rightLeg.xRot = Mth.lerp(p, .1f, -1.47f);
			m.rightLeg.yRot = Mth.lerp(p, 0, .36f);
			m.rightLeg.zRot = Mth.lerp(p, .6f, 0);
			m.leftLeg.xRot = Mth.lerp(p, .1f, -1.52f);
			m.leftLeg.yRot = Mth.lerp(p, 0, -.18f);
			m.leftLeg.zRot = Mth.lerp(p, -.6f, 0);
			float lean = -.24f * p; // against the wall
			m.body.xRot = lean;
			for (var q : List.of(m.head, m.leftArm, m.rightArm, m.body)) {
				q.y += 12 * (1 - Mth.cos(lean));
				q.z -= 12 * Mth.sin(lean); // the whole of him above the hips goes back, and the hips stay on the legs
			}
			m.head.zRot = .1f * p;
			m.root().xRot = (1 - in) * -1.2f;
		}, t -> gone(t, END), false);
		event(.13, () -> sound(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_BIG_FALL), -21, 1, WZ, 1.4f, .8f));
		event(END, () -> boom(Burg.WALL + .6, .6, WZ, 3.1, 0, .5, .5, new Vec3(.5, .2, 0), 3));
		Bits.add(Bits.cup(), t -> { // flew in with him, and stands, of all things
			double a = t - .12, x = Burg.WALL + .92, z = WZ + 1.02;
			if (a < 0 || t >= END) {
				return null;
			}
			double y = a < .55 ? Math.max(0, 1.7 + 1.0 * a - 7.4 * a * a) : Math.max(0, 1.1 * (a - .55) - 6 * (a - .55) * (a - .55));
			return new Bits.Place(Cast.ground.at(x + .5 * Math.max(0, .55 - a), y, z), new Quaternionf().rotateX((float) (Math.max(0, .55 - a) * 14)), 1.25);
		});
		Random random = new Random(12);
		for (int i = 0; i < 90; i++) { // the window comes with him
			double s = .03 + .08 * random.nextDouble();
			Bits.add(List.of(Bits.box(0, 0, 0, s, s, .012, 0xDDEEF0)), thrown(new Vec3(-12.5, 1 + 1.8 * random.nextDouble(), WZ + 1.3 * random.nextGaussian()), new Vec3(-5 - 6 * random.nextDouble(), 1 + 2 * random.nextDouble(), 1.3 * random.nextGaussian()), 0, 900, random, .01, 1));
		}
		return t -> held(eye(Burg.WALL + 5.0, 1.2, WZ + .6, Burg.WALL, 1.3, WZ + .1, 0, 55), t, t >= END ? END : .13, t >= END ? 1.4 : .5);
	}
}
