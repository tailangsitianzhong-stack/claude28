package com.twist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Crackiness;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** "Strongest weapon?": four weapons against an iron golem, then a mace, then none of them. Each shot is as long as in the film, with a little before and after it. */
final class Weapon extends Scene {
	/** Half a beat of the music. */
	static final double H = 0.29125;
	private static final double MORE = 0.25;
	private static final int GOLD = 0xFFE9A0;

	private record Shot(double lasts, DoubleFunction<double[]> eye, DoubleFunction<Cast.@Nullable Chart> chart, DoubleConsumer tick) {
	}

	private final List<String> where = new ArrayList<>();

	Weapon(Stage stage, Takes takes) {
		super(stage, takes);
	}

	/** Dimension, middle, which way he looks, time of the day. */
	private record Land(String name, Vec3 o, double turn, int time) {
	}

	private static Land land(String set) {
		String[] w = Twist.word("TWIST_LAND_" + set, switch (set) {
			case "GOLEM" -> "overworld 648 64 810 90 12300";
			case "ZOMBIE" -> "overworld 686 64 786 90 15500";
			case "CREEPER" -> "overworld 1102 71 388 90 5000";
			case "ENDER" -> "the_nether -74 89 -118 180 6000";
			case "WARDEN" -> "overworld -1890 -51 1262 270 18000";
			default -> "the_end -30 61 -10 0 6000";
		}).split(" ");
		return new Land(w[0], new Vec3(Integer.parseInt(w[1]) + 0.5, Double.parseDouble(w[2]), Integer.parseInt(w[3]) + 0.5), Double.parseDouble(w[4]), Integer.parseInt(w[5]));
	}

	void run(String take) {
		boolean other = take.endsWith("_p");
		String name = other ? take.substring(0, take.length() - 2) : take;
		Land land = land(switch (name) {
			case "w_zombie1", "w_zombie2", "w_zombie3" -> "ZOMBIE";
			case "w_creeper1", "w_creeper2", "w_creeper3" -> "CREEPER";
			case "w_ender1", "w_ender2", "w_ender3" -> "ENDER";
			case "w_warden1", "w_warden2", "w_warden3" -> "WARDEN";
			case "w_dragon1", "w_dragon2", "w_dragon3", "w_look", "w_dead" -> "END";
			default -> "GOLEM";
		});
		stage.say("gamemode spectator");
		takes.hud(false);
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say("weather clear");
		stage.say("time set " + land.time);
		stage.say(String.format(Locale.ROOT, "execute in minecraft:%s run tp @s %.1f %.1f %.1f", land.name, land.o.x, land.o.y + 2, land.o.z));
		stage.ticks(20);
		even(land);
		Cast.ground = new Cast.Ground(land.o, land.turn);
		Cast.on = true;
		Cast.now = -MORE;
		Shot shot = stage.game(() -> shot(name));
		stage.game(() -> {
			Eye.now = eye(shot, -MORE);
			if (other) {
				Cast.leave(name.equals("w_look"));
				Cast.picture = picture(name);
			}
		});
		stage.ticks(60);
		takes.land();
		film = new Film(stage, take);
		film.camera = (t, part) -> {
			double at = t - MORE;
			Cast.at(at);
			Cast.chart = other && name.equals("w_look") ? null : shot.chart.apply(at);
			Eye eye = eye(shot, at);
			note(at, eye);
			return eye;
		};
		roll(shot.lasts + 2 * MORE, t -> {
			if (!other) {
				shot.tick.accept(t - MORE);
			}
		});
		film.end();
		try {
			Files.write(Path.of(Twist.word("TWIST_OUT", "out"), take, "where.tsv"), where);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		where.clear();
		stage.game(() -> {
			Cast.clear();
			Minecraft.getInstance().setScreenAndShow(null);
		});
	}

	/** Where the corners of the chart are in each picture: the edit lets light come from there. */
	private void note(double t, Eye eye) {
		StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "%.4f", t));
		if (Cast.chart != null) {
			Vec3[] p = Cast.corners(Cast.chart, 0);
			line.append(p[4].dot(eye.at().subtract(p[0])) > 0 ? "\tfront" : "\tback");
			for (int i = 0; i < 4; i++) {
				double[] s = Cast.seen(p[i], eye);
				line.append(String.format(Locale.ROOT, "\t%.5f\t%.5f\t%.3f", s[0], s[1], s[2]));
			}
		}
		where.add(line.toString());
	}

	private static Eye eye(Shot shot, double t) {
		double[] e = shot.eye.apply(t);
		return Eye.look(Cast.ground.at(e[0], e[1], e[2]), Cast.ground.at(e[3], e[4], e[5]), e[6], e[7]);
	}

	/** A few plants and steps are taken away where they stand. */
	private void even(Land land) {
		int x = (int) Math.floor(land.o.x), y = (int) Math.floor(land.o.y), z = (int) Math.floor(land.o.z);
		stage.server(player -> {
			var level = player.level();
			var floor = level.getBlockState(new net.minecraft.core.BlockPos(x, y - 1, z));
			for (int i = -5; i <= 5; i++) {
				for (int k = -5; k <= 5; k++) {
					var at = new net.minecraft.core.BlockPos(x + i, y, z + k);
					if (!level.getBlockState(at.below()).isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) {
						level.setBlock(at.below(), floor, 2);
					}
					for (int h = 0; h < 6; h++) {
						if (!level.getBlockState(at.above(h)).isAir()) {
							level.setBlock(at.above(h), Blocks.AIR.defaultBlockState(), 2 | 16);
						}
					}
				}
			}
			return null;
		});
	}

	// ---- who plays

	private static double out(double t, double from, double lasts) {
		return 1 - Math.pow(1 - Math.clamp((t - from) / lasts, 0, 1), 3);
	}

	private static double[] at(double x, double y, double z, double yaw) {
		return new double[] {x, y, z, yaw};
	}

	private static double[] see(double x, double y, double z, double toX, double toY, double toZ, double roll, double lens) {
		return new double[] {x, y, z, toX, toY, toZ, roll, lens};
	}

	private static double[] mix(double[] a, double[] b, double p) {
		double[] c = new double[a.length];
		for (int i = 0; i < c.length; i++) {
			c[i] = a[i] + (b[i] - a[i]) * p;
		}
		return c;
	}

	private static Cast.Hero hero(@Nullable ItemStack holds, Cast.Path_ path, Cast.Plays<AvatarRenderState> plays) {
		Cast.Hero hero = new Cast.Hero();
		if (holds != null) {
			hero.setItemInHand(InteractionHand.MAIN_HAND, holds);
		}
		Cast.add(hero, path, plays);
		return hero;
	}

	private static <E extends Entity, S extends EntityRenderState> E mob(EntityType<E> kind, Cast.Path_ path, Cast.Plays<S> plays) {
		E one = kind.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
		Cast.add(one, path, plays);
		return one;
	}

	private static void light(EntityRenderState s, int block, int sky) {
		s.lightCoords = LightCoordsUtil.pack(block, sky);
	}

	private static void falls(LivingEntityRenderState s, double t, double from, double fast) {
		if (t > from) {
			s.deathTime = (float) (1 + (t - from) * 20 * fast);
			s.hasRedOverlay = true;
		}
	}

	private static void swings(AvatarRenderState s, double t, double from, double lasts) {
		double p = (t - from) / lasts;
		if (p > 0 && p < 1) {
			s.swingAnimation = (float) p;
			s.currentSwing = new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, 6);
		}
	}

	/** Both hands at the chart; lift: 0 before his chest to 1 above his head; below 0 it hangs down. */
	private static double arm(double lift) {
		return lift < 0 ? 1.0 + 0.75 * lift : 1.0 + 1.6 * lift;
	}

	private static void holds(HumanoidRenderState s, double lift) {
		double a = arm(lift);
		Cast.shape(s, m -> {
			m.rightArm.xRot = m.leftArm.xRot = (float) -a;
			m.rightArm.yRot = (float) (-0.34 + 0.2 * Math.max(0, lift));
			m.leftArm.yRot = -m.rightArm.yRot;
			m.rightArm.zRot = m.leftArm.zRot = 0;
		});
	}

	private static Cast.Chart held(double[] him, double lift, double wide, double glow, double turned, double pitch) {
		double a = arm(lift), y = 1.29 - 0.70 * Math.cos(a) - 0.10 + 0.62 * Math.max(0, lift) - 0.35 * Math.max(0, -lift), z = 0.70 * Math.sin(a) + 0.08, w = Math.toRadians(him[3]);
		return new Cast.Chart(new Vec3(him[0] - Math.sin(w) * z, him[1] + y, him[2] + Math.cos(w) * z), him[3] + turned, pitch, 0, wide, glow, GOLD);
	}

	/** What stands there instead of whoever has seen the chart: the same shot is filmed once more with it (name_p), and the edit goes over from one to the other and back. */
	private static Cast.Picture picture(String name) {
		double[] p = switch (name) { // where, and how wide
			case "w_golem" -> new double[] {-0.35, 2.15, 2.6, 2.6};
			case "w_zombie3" -> new double[] {-0.45, 1.75, 2.2, 2.0};
			case "w_creeper3" -> new double[] {0.45, 1.15, 2.6, 1.9};
			case "w_ender3" -> new double[] {-0.40, 2.35, 2.6, 2.4};
			case "w_warden3" -> new double[] {-0.25, 1.75, 2.2, 2.5};
			case "w_dragon3" -> new double[] {-0.5, 12.4, 15, 10.5};
			default -> new double[] {0, 1.5, 0.15, 0.98};
		};
		return new Cast.Picture(Cast.ground.at(p[0], p[1], p[2]), p[3]);
	}

	// ---- what flies about

	private static void spray(ParticleOptions what, int many, double x, double y, double z, double wide, double fast) {
		var level = Minecraft.getInstance().level;
		var random = level.getRandom();
		for (int i = 0; i < many; i++) {
			Vec3 p = Cast.ground.at(x + (random.nextDouble() - 0.5) * wide, y + (random.nextDouble() - 0.5) * wide, z + (random.nextDouble() - 0.5) * wide);
			level.addAlwaysVisibleParticle(what, true, p.x, p.y, p.z, random.nextGaussian() * fast, random.nextGaussian() * fast, random.nextGaussian() * fast);
		}
	}

	private static void one(ParticleOptions what, double x, double y, double z) {
		Vec3 p = Cast.ground.at(x, y, z);
		Minecraft.getInstance().level.addAlwaysVisibleParticle(what, true, p.x, p.y, p.z, 0, 0, 0);
	}

	private static ParticleOptions iron() {
		return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());
	}

	private static void hit(double y, double z, boolean sweeps) {
		spray(iron(), 34, 0, y, z, 0.5, 0.2);
		spray(ParticleTypes.CRIT, 22, 0, y, z, 0.3, 0.45);
		if (sweeps) {
			one(ParticleTypes.SWEEP_ATTACK, -0.1, y + 0.1, z - 0.35);
		}
	}

	// ---- the shots

	private static ItemStack of(Item item) {
		return new ItemStack(item);
	}

	private static double stops(double t, double hit) {
		return t < hit ? t : Math.max(hit, t - 0.07);
	}

	/** He does not care much. */
	private static void golem(double hit, double z, Crackiness.Level before, Crackiness.Level after, double head) {
		Cast.Path_ path = t -> at(0, 0, z + 0.16 * out(t, hit + 0.07, 0.12) - 0.10 * ease(t, hit + 0.25, 0.4), 180);
		mob(EntityTypes.IRON_GOLEM, path, (double t, IronGolemRenderState s) -> {
			s.crackiness = t < hit ? before : after;
			s.hasRedOverlay = t > hit && t < hit + 0.3;
			s.xRot = (float) (head + (t > hit ? -16 * Math.exp(-(t - hit) / 0.09) : 0) + 14 * ease(t, hit + 0.3, 0.3));
			s.yRot = (float) (6 * Math.sin(t * 2.1));
		});
	}

	/** Runs up to z, jumps so that he comes down with the blow. */
	private static double[] leaps(double t, double hit, double z, double before) {
		double a = stops(t, hit), air = a - (hit - before);
		double y = air < 0 ? 0 : Math.max(0, 8.2 * air - 15.4 * air * air);
		return at(0, y, a < hit ? z - 5.4 * (hit - a) : z - 0.35 * out(a, hit, 0.3), 0);
	}

	private Shot shot(String name) {
		DoubleFunction<Cast.Chart> none = t -> null;
		return switch (name) {
			case "w_axe" -> {
				double hit = 2 * H, z = 0.75;
				golem(hit, 2.1, Crackiness.Level.NONE, Crackiness.Level.LOW, 8);
				hero(of(Items.DIAMOND_AXE), t -> leaps(t, hit, z, 0.40), (t, s) -> swings(s, stops(t, hit), hit - 0.11, 0.34));
				yield new Shot(4 * H, t -> mix(see(-1.5, 0.95, -4.3, 0.1, 1.85, 1.4, -5, 62), see(-2.0, 1.2, -2.3, 0.1, 1.95, 1.4, -2, 60), ease(t, -0.3, 1.8)), none, t -> {
					if (at(t, hit)) {
						hit(1.9, 1.45, false);
					}
				});
			}
			case "w_sword" -> {
				double hit = H;
				golem(hit, 2.1, Crackiness.Level.LOW, Crackiness.Level.MEDIUM, 8);
				hero(of(Items.DIAMOND_SWORD), t -> leaps(t, hit, 0.75, 0.36), (t, s) -> swings(s, stops(t, hit), hit - 0.11, 0.34));
				yield new Shot(3 * H, t -> mix(see(3.6, 0.95, 2.8, 0, 1.85, 1.2, 6, 64), see(3.3, 1.1, 2.7, 0, 1.85, 1.25, 3, 62), ease(t, -0.3, 1.4)), none, t -> {
					if (at(t, hit)) {
						hit(1.8, 1.45, true);
					}
				});
			}
			case "w_spear" -> {
				double hit = H;
				Cast.Path_ runs = t -> at(0, 0, t < hit ? -0.55 - 8.5 * (hit - t) : -0.55 - 0.3 * out(t, hit + 0.07, 0.25), 0);
				golem(hit, 2.1, Crackiness.Level.MEDIUM, Crackiness.Level.MEDIUM, 8);
				hero(of(Items.NETHERITE_SPEAR), runs, (t, s) -> {
					s.rightArmPose = HumanoidModel.ArmPose.SPEAR;
					s.isUsingItem = true;
					s.useItemHand = InteractionHand.MAIN_HAND;
					s.ticksUsingItem = 14;
					s.ticksSinceKineticHitFeedback = t > hit ? (float) ((t - hit) * 20) : 99;
				});
				yield new Shot(3 * H, t -> {
					double z = runs.at(t)[2] + 1.25 + 0.15 * out(t, hit, 0.3);
					return see(-4.8, 1.0, z - 0.45, 0, 1.6, z + 0.15, 3, 66);
				}, none, t -> {
					if (at(t, hit)) {
						hit(1.5, 1.4, false);
					}
				});
			}
			case "w_nsword" -> {
				double hit = H;
				golem(hit, 2.1, Crackiness.Level.MEDIUM, Crackiness.Level.HIGH, -12);
				hero(of(Items.NETHERITE_SWORD), t -> {
					double[] p = leaps(t, hit, 0.9, 0.33);
					p[1] *= 1.35;
					return p;
				}, (t, s) -> swings(s, stops(t, hit), hit - 0.11, 0.34));
				yield new Shot(2 * H, t -> mix(see(2.2, 0.3, 0.0, 0, 2.45, 1.4, -8, 80), see(2.0, 0.45, 0.1, 0, 2.4, 1.45, -4, 76), ease(t, -0.3, 1.2)), none, t -> {
					if (at(t, hit)) {
						hit(2.3, 1.45, true);
					}
				});
			}
			case "w_up" -> {
				ItemStack mace = of(Items.MACE);
				mace.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				double go = 0.12;
				Cast.Path_ flies = t -> at(0, 9.5 * out(t, go, 1.2), 0.2, 0);
				mob(EntityTypes.IRON_GOLEM, t -> at(0, 0, 2.4, 180), (double t, IronGolemRenderState s) -> {
					s.crackiness = Crackiness.Level.HIGH;
					s.xRot = (float) (8 - 60 * ease(t, go + 0.05, 0.4));
				});
				hero(mace, flies, (t, s) -> {
					double p = ease(t, go + 0.1, 0.35);
					Cast.shape(s, m -> {
						m.rightArm.xRot = (float) (-0.35 - 2.5 * p);
						m.leftArm.zRot = (float) (-0.5 * p);
						m.rightLeg.xRot = (float) (-0.7 * p);
						m.leftLeg.xRot = (float) (0.35 * p);
					});
				});
				yield new Shot(2.5 * H, t -> {
					double y = flies.at(t - 0.05)[1];
					return see(-1.2, 0.35, -2.1, 0, 1.3 + y * 0.93, 0.5, 4, 72);
				}, none, t -> {
					if (at(t, 0.1)) {
						one(ParticleTypes.GUST_EMITTER_SMALL, 0, 0.3, 0.2);
						spray(ParticleTypes.CLOUD, 40, 0, 0.2, 0.2, 0.8, 0.22);
					}
				});
			}
			case "w_mace" -> {
				ItemStack mace = of(Items.MACE);
				mace.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				mob(EntityTypes.IRON_GOLEM, t -> at(0, 0, 1.9, 180), (double t, IronGolemRenderState s) -> {
					s.crackiness = Crackiness.Level.HIGH;
					s.xRot = -52;
				});
				double lasts = 2.5 * H;
				Cast.Path_ falls = t -> at(0, 2.45 + 3.6 * Math.pow(1 - Math.clamp((t + 0.12) / (lasts + 0.12), -0.4, 1), 2), 0.75 - 0.35 * (1 - Math.clamp(t / lasts, -0.3, 1)), 0);
				hero(mace, falls, (t, s) -> {
					double p = ease(t, lasts * 0.35, lasts * 0.65);
					s.xRot = 38;
					Cast.shape(s, m -> {
						m.rightArm.xRot = (float) (-3.0 + 0.75 * p);
						m.rightArm.zRot = 0.1f;
						m.leftArm.xRot = (float) (-0.4 - 0.5 * p);
						m.leftArm.zRot = -0.75f;
						m.rightLeg.xRot = -0.95f;
						m.leftLeg.xRot = 0.55f;
					});
				});
				yield new Shot(lasts, t -> {
					double y = falls.at(t)[1];
					return mix(see(-2.0, y - 0.5, 2.3, 0, y + 1.35, 0.7, -10, 66), see(-2.75, 2.35, -0.9, 0.0, 3.35, 1.05, -3, 62), ease(t, -0.1, lasts * 1.05));
				}, none, t -> {
					if (t > 0) {
						spray(ParticleTypes.ELECTRIC_SPARK, 2, -0.3, falls.at(t)[1] + 2.3, 0.6, 0.7, 0.05);
					}
				});
			}
			case "w_drop" -> {
				double drop = 7 * H;
				double[] stands = at(0, 0, -0.6, 0);
				DoubleFunction<Double> lift = t -> t < drop ? -1 + 0.95 * ease(t, -0.2, drop * 1.12) : -0.05 + 0.05 * out(t, drop, 0.14) - 0.04 * Math.sin((t - drop) * 9) * Math.exp(-(t - drop) / 0.12);
				hero(null, t -> stands, (t, s) -> {
					holds(s, lift.apply(t));
					s.xRot = (float) (t < drop ? 24 - 14 * ease(t, 0, drop) : 4);
					light(s, 15, 15);
				});
				yield new Shot(9 * H, t -> t < drop ? mix(see(0, 1.5, 2.7, 0, 1.1, 0, 0, 58), see(0, 1.5, 2.2, 0, 1.02, 0, 0, 54), ease(t, -1, drop + 2)) : mix(see(0.06, 1.5, 2.9, 0, 1.1, 0, -5, 66), see(0, 1.62, 2.1, 0, 1.12, 0, 1, 55), out(t, drop, 0.22)), t -> held(stands, lift.apply(t), 1.15, t < drop ? 0.35 : 1, 0, 0), t -> {});
			}
			case "w_golem" -> {
				double looks = 0.10, dies = 4 * H;
				mob(EntityTypes.IRON_GOLEM, t -> at(0, 0, 2.6, 180), (double t, IronGolemRenderState s) -> {
					s.crackiness = Crackiness.Level.HIGH;
					s.xRot = (float) (-6 + 26 * out(t, looks - 0.05, 0.1) - 40 * out(t, dies, 0.1));
					falls(s, t, dies, 1.45);
					light(s, 15, 12);
				});
				double[] stands = at(0, 0, -0.6, 0);
				hero(null, t -> stands, (t, s) -> holds(s, 0.1));
				yield new Shot(6 * H, t -> mix(see(-2.0, 2.2, -2.9, 0.1, 1.45, 2.6, -4, 62), see(-1.8, 1.9, -2.4, -0.25, 1.1, 2.6, 2, 58), ease(t, dies - 0.3, 0.9)), t -> held(stands, 0.1, 1.15, 0.5, 0, 0), t -> {
					if (at(t, dies)) {
						spray(iron(), 60, 0, 1.6, 2.4, 1.4, 0.25);
					}
					if (at(t, dies + 0.43)) {
						spray(ParticleTypes.POOF, 40, 0.9, 0.7, 2.6, 1.6, 0.06);
					}
				});
			}
			case "w_zombie1" -> {
				Cast.Path_ runs = t -> at(0.12 * Math.sin(t * 7), 0, 3.2 - 2.3 * t, 180);
				mob(EntityTypes.ZOMBIE, runs, (double t, ZombieRenderState s) -> {
					s.isAggressive = true;
					s.xRot = (float) (4 + 5 * Math.sin(t * 9));
					s.yRot = (float) (7 * Math.sin(t * 6));
					light(s, (int) (6 + 9 * ease(t, 0.1, 0.25)), 6);
				});
				yield new Shot(1.5 * H, t -> see(0.35, 1.15, 0.7, runs.at(t)[0] * 0.5, 1.5, 3, 5 - 8 * t, 60), none, t -> {});
			}
			case "w_zombie2" -> {
				double looks = 0.05, dies = 9;
				mob(EntityTypes.ZOMBIE, t -> at(0.25 + (t > looks && t < dies ? 0.03 * Math.sin(t * 190) : 0), 0, 1.75 + 0.35 * out(t, dies, 0.25), 180), (double t, ZombieRenderState s) -> {
					s.isAggressive = t < dies;
					s.xRot = (float) (12 - 40 * out(t, dies, 0.12));
					falls(s, t, dies, 1.9);
					light(s, 11, 6);
				});
				double[] stands = at(0, 0, -0.6, 0);
				hero(null, t -> stands, (t, s) -> {
					holds(s, -0.1 + 0.1 * out(t, -0.12, 0.16));
					light(s, 9, 8);
				});
				yield new Shot(H, t -> mix(see(-0.75, 1.75, 3.7, 0.05, 1.15, 0, 4, 60), see(-0.4, 1.65, 2.7, 0.02, 1.1, 0, 0, 56), ease(t, -0.15, 0.7)), t -> held(stands, -0.1 + 0.1 * out(t, -0.12, 0.16), 1.2, 0.8, 0, 0), t -> {
					if (at(t, 0.4)) {
						spray(ParticleTypes.POOF, 24, 0.9, 0.4, 2.0, 1.0, 0.05);
					}
				});
			}
			case "w_zombie3" -> {
				double dies = 2 * H;
				mob(EntityTypes.ZOMBIE, t -> at(0, 0, 2.2, 180), (double t, ZombieRenderState s) -> {
					s.xRot = (float) (-28 * out(t, dies, 0.12));
					falls(s, t, dies, 1.7);
					light(s, 13, 6);
				});
				double[] stands = at(0, 0, -0.6, 0);
				hero(null, t -> stands, (t, s) -> {
					holds(s, 0.05);
					light(s, 10, 8);
				});
				yield new Shot(3.5 * H, t -> mix(see(-1.9, 1.9, -2.5, 0.0, 1.15, 2.2, 4, 60), see(-1.75, 1.7, -2.1, -0.2, 0.85, 2.2, -1, 58), ease(t, dies - 0.3, 0.8)), t -> held(stands, 0.05, 1.15, 0.8, 0, 0), t -> {
					if (at(t, dies + 0.4)) {
						spray(ParticleTypes.POOF, 26, 0.8, 0.4, 2.2, 1.0, 0.05);
					}
				});
			}
			case "w_creeper1" -> {
				double lasts = 1.5 * H;
				mob(EntityTypes.CREEPER, t -> at(0, 0, 3.0 - 1.1 * Math.min(t, 0.15), 180), (double t, CreeperRenderState s) -> {
					s.swelling = (float) (0.95 * Math.clamp((t + 0.1) / (lasts + 0.1), 0, 1));
					s.xRot = 6;
					light(s, 8, 15);
				});
				yield new Shot(lasts, t -> mix(see(0.8, 0.95, 0.9, 0, 1.05, 3, -7, 62), see(0.25, 1.2, 1.35, 0, 1.3, 3, 2, 46), ease(t, -0.1, lasts * 1.2)), none, t -> {
					spray(ParticleTypes.SMOKE, 3, 0, 1.7, 2.9, 0.5, 0.02);
				});
			}
			case "w_creeper2" -> {
				double[] stands = at(0, 0, -0.6, 0);
				DoubleFunction<Double> lift = t -> -1 + 1.0 * out(t, -0.04, 0.15);
				hero(null, t -> stands, (t, s) -> {
					holds(s, lift.apply(t));
					light(s, 12, 15);
				});
				yield new Shot(H, t -> mix(see(-0.25, 1.2, 2.9, 0, 1.05, 0, 9, 66), see(0, 1.55, 2.15, 0, 1.1, 0, -1, 55), out(t, -0.04, 0.22)), t -> held(stands, lift.apply(t), 1.15, 0.8, 0, 0), t -> {});
			}
			case "w_creeper3" -> {
				double dies = 2 * H;
				mob(EntityTypes.CREEPER, t -> at(0, 0, 2.6, 180), (double t, CreeperRenderState s) -> {
					s.swelling = (float) (0.95 * (1 - out(t, dies - 0.08, 0.12)));
					s.xRot = (float) (-25 * out(t, dies, 0.1));
					falls(s, t, dies, 1.9);
					light(s, 12, 15);
				});
				double[] stands = at(0, 0, -0.3, 0);
				hero(null, t -> stands, (t, s) -> {
					holds(s, 0.2);
					light(s, 12, 15);
				});
				yield new Shot(3.5 * H, t -> mix(see(-2.6, 0.5, 0.0, 0.1, 0.85, 2.05, -6, 66), see(-2.3, 0.7, 0.35, 0.1, 0.7, 2.05, 0, 62), ease(t, dies - 0.25, 0.7)), t -> held(stands, 0.2, 1.15, 1.2, 0, 0), t -> {
					if (at(t, dies + 0.27)) {
						spray(ParticleTypes.POOF, 26, 0.8, 0.4, 2.6, 1.0, 0.06);
					}
				});
			}
			case "w_ender1" -> {
				double[] stands = at(0, 0, -0.6, 0);
				mob(EntityTypes.ENDERMAN, t -> at(0, 0, 3.0, 0), (double t, EndermanRenderState s) -> {
					s.yRot = (float) (8 + 62 * ease(t, 0.05, 0.3));
					s.xRot = 4;
					light(s, 11, 0);
				});
				hero(null, t -> stands, (t, s) -> {
					holds(s, 0.1);
					light(s, 8, 0);
				});
				yield new Shot(H, t -> mix(see(1.9, 1.9, -2.6, 0.1, 1.75, 2.8, 5, 66), see(1.7, 1.8, -2.1, 0.1, 1.85, 2.8, 1, 60), ease(t, -0.15, 0.6)), t -> held(stands, 0.1, 1.15, 0.5, 0, 0), t -> spray(ParticleTypes.PORTAL, 3, 0, 1.6, 3.0, 1.2, 0.3));
			}
			case "w_ender2" -> {
				double snap = 0.10;
				mob(EntityTypes.ENDERMAN, t -> at(0, 0, 3.0, 180), (double t, EndermanRenderState s) -> {
					s.yRot = (float) (75 * (1 - out(t, snap, 0.07)));
					s.xRot = (float) (10 * (1 - out(t, snap, 0.07)));
					s.isCreepy = t > snap + 0.05;
					light(s, 13, 0);
				});
				yield new Shot(1.3 * H, t -> t < snap ? see(0.35, 2.5, 0.7, 0, 2.62, 3, -4, 44) : mix(see(0.3, 2.5, 0.7, 0, 2.62, 3, -4, 44), see(0.0, 2.45, 1.3, 0, 2.66, 3, 3, 47), out(t, snap, 0.12)), none, t -> spray(ParticleTypes.PORTAL, 3, 0, 1.9, 2.9, 1.2, 0.3));
			}
			case "w_ender3" -> {
				double dies = 2 * H;
				mob(EntityTypes.ENDERMAN, t -> at(0, 0, 2.6, 180), (double t, EndermanRenderState s) -> {
					s.isCreepy = t < dies + 0.1;
					s.xRot = (float) (-30 * out(t, dies, 0.1));
					falls(s, t, dies, 1.6);
					light(s, 13, 0);
				});
				double[] stands = at(0, 0, -0.6, 0);
				hero(null, t -> stands, (t, s) -> {
					holds(s, 0.1);
					light(s, 9, 0);
				});
				yield new Shot(4 * H, t -> mix(see(-2.0, 1.9, -2.9, 0.0, 1.75, 2.6, -4, 62), see(-1.8, 1.7, -2.4, -0.2, 1.15, 2.6, 1, 60), ease(t, dies - 0.3, 0.8)), t -> held(stands, 0.1, 1.15, 0.8, 0, 0), t -> {
					spray(ParticleTypes.PORTAL, 5, 0, 1.4, 2.6, 1.4, 0.4);
					if (at(t, dies + 0.35)) {
						spray(ParticleTypes.POOF, 26, 1.2, 0.4, 2.6, 1.6, 0.06);
						spray(ParticleTypes.REVERSE_PORTAL, 50, 1.2, 0.5, 2.6, 1.5, 0.15);
					}
				});
			}
			case "w_warden1", "w_warden2", "w_warden3" -> warden(name);
			case "w_dragon1", "w_dragon2", "w_dragon3" -> dragon(name);
			case "w_look" -> {
				double turns = 0.18, dies = 5 * H;
				double[] stands = at(0, 0, 0, 0);
				hero(null, t -> stands, (t, s) -> {
					holds(s, -0.12);
					s.xRot = (float) (30 * ease(t, turns, 0.25) - 45 * out(t, dies, 0.1));
					s.yRot = (float) (14 * Math.sin(Math.PI * Math.clamp((t - 0.05) / 0.35, 0, 1)));
					falls(s, t, dies, 1.7);
					light(s, (int) (7 + 8 * ease(t, turns, 0.3)), 0);
				});
				yield new Shot(6.5 * H, t -> mix(see(0.85, 1.75, 2.5, 0, 1.3, 0.1, 3, 58), t < dies ? see(0.55, 1.85, 1.95, 0, 1.4, 0.1, -2, 50) : see(0.75, 1.75, 2.5, 0.95, 0.35, 0.2, 6, 62), t < dies ? ease(t, 0, 3 * H) : out(t, dies, 0.3)), t -> {
					double fall = Math.max(0, t - dies);
					Cast.Chart c = held(stands, -0.12, 1.0, 0.45, 180 * ease(t, turns, 0.32), 0);
					return new Cast.Chart(c.centre().add(-0.5 * fall, -Math.min(9 * fall * fall, 0.75), 0.25 * fall), c.yaw() + 30 * fall, 80 * Math.min(1, fall * 3.2), 0, c.wide(), c.glow() * (1 - Math.min(1, fall * 3)), GOLD);
				}, t -> {});
			}
			case "w_dead" -> {
				double[] lies = at(0, 0, 0, 0);
				hero(null, t -> lies, (t, s) -> {
					s.deathTime = 20;
					s.hasRedOverlay = true;
				});
				Minecraft.getInstance().getWindow().setGuiScale(Math.max(1, Minecraft.getInstance().getWindow().getWidth() / 216));
				Minecraft.getInstance().setScreenAndShow(new DeathScreen(Component.literal("friend learned about hypergamy"), false, Minecraft.getInstance().player));
				yield new Shot(6 * H, t -> see(0.35, 3.3 - 0.1 * t, 2.5, 0.45, 0.0, -0.75, 4 - t, 62), t -> new Cast.Chart(new Vec3(0.25, 0.06, 1.3), 12, -89, 0, 0.95, 0.25, GOLD), t -> {});
			}
			default -> throw new IllegalArgumentException(name);
		};
	}

	private Shot warden(String name) {
		double[] stands = at(0, 0, -0.6, 0);
		double from = switch (name) {
			case "w_warden1" -> 0;
			case "w_warden2" -> 2 * H;
			default -> 4 * H;
		};
		boolean end = name.equals("w_warden3");
		double dies = end ? 2 * H : 99;
		mob(EntityTypes.WARDEN, t -> at(0, 0, name.equals("w_warden2") ? 1.55 : 2.2, 180), (double t, WardenRenderState s) -> {
			double a = from + t;
			s.tendrilAnimation = (float) Math.max(0, Math.sin(a * 11));
			s.heartAnimation = (float) Math.pow(Math.max(0, Math.cos(a * 2 * Math.PI / (2 * H))), 3);
			if (!end || t < dies) {
				s.ageInTicks = (float) (1000 + a * 20 * 2.3);
				s.sniffAnimationState.start(1000 + (int) (0.5 * 20 * 2.3));
			} else {
				s.xRot = (float) (-30 * out(t, dies, 0.1));
				falls(s, t, dies, 1.35);
			}
			light(s, end ? 15 : 8, 0);
		});
		double lift = name.equals("w_warden2") ? 0.5 : 0.15;
		hero(null, t -> stands, (t, s) -> {
			holds(s, lift + (name.equals("w_warden1") ? -0.5 + 0.5 * out(t, 0, 0.25) : 0));
			s.xRot = -14;
			light(s, 7, 0);
		});
		DoubleFunction<double[]> eye = switch (name) {
			case "w_warden1" -> t -> mix(see(-2.0, 1.5, -3.0, 0.1, 1.55, 2.2, -3, 66), see(-1.8, 1.45, -2.5, 0.1, 1.6, 2.2, -1, 62), ease(t, -0.2, 1));
			case "w_warden2" -> t -> mix(see(3.8, 1.65, 1.15, 0, 1.7, 0.75, 3, 60), see(3.1, 1.75, 1.2, 0, 1.8, 0.75, 1, 57), ease(t, -0.2, 1));
			default -> t -> mix(see(-2.5, 0.5, -1.6, 0.0, 1.5, 1.8, -9, 74), see(-2.7, 0.8, -2.0, -0.2, 0.95, 1.9, -2, 68), ease(t, dies, 0.6));
		};
		return new Shot((end ? 4 : 2) * H, eye, t -> held(stands, lift + (name.equals("w_warden1") ? -0.5 + 0.5 * out(t, 0, 0.25) : 0), 1.2, end ? 0.9 : 0.4, 0, 0), t -> {
			if (end && at(t, dies + 0.02)) {
				spray(ParticleTypes.SCULK_SOUL, 26, 0, 1.6, 2.0, 1.6, 0.08);
				one(ParticleTypes.SONIC_BOOM, 0, 1.6, 1.4);
			}
			if (end && at(t, dies + 0.46)) {
				spray(ParticleTypes.POOF, 40, 1.2, 0.6, 2.0, 1.8, 0.07);
			}
		});
	}

	private Shot dragon(String name) {
		double[] stands = at(0, 0, 0, 0);
		int k = name.charAt(name.length() - 1) - '1';
		double from = 2 * H * k, still = k == 2 ? 2 * H : 0; // one flight through the three shots; it is the picture for a while
		Cast.Path_ flies = t -> {
			double a = from + Math.max(k == 2 ? 0 : -9, t - still), p = Math.clamp((a + 0.3) / (4 * H + 0.3), 0, 1), far = 1 - Math.pow(p, 0.9);
			double rises = Math.max(0, a - 4 * H);
			return at(6 * Math.sin(far * 3.2), 8.2 + 14 * Math.pow(far, 1.4) + 1.1 * rises, 15 + 27 * far + 0.8 * rises, 0);
		};
		mob(EntityTypes.ENDER_DRAGON, flies, (double t0, EnderDragonRenderState s) -> {
			double t = k == 2 ? Math.max(0, t0 - still) : t0, a = from + t;
			s.flapTime = (float) (a * (k == 2 ? 2.2 : 1.5));
			s.partialTicks = 0;
			s.hasRedOverlay = k == 2 && t0 >= still && t < 0.2;
			s.deathTime = k == 2 && t > 0.05 ? (float) Math.min(199, 28 + 172 * Math.pow((t - 0.05) / (4 * H - 0.05), 1.1)) : 0;
			double[] me = flies.at(t0);
			Cast.behind = new Cast.Glow(Cast.ground.at(me[0] * 1.35, me[1] * 1.35, me[2] * 1.4), 13, 0xA030E0, 0.62);
			for (int i = 63; i >= 0; i--) {
				double b = t0 - i / 20.0;
				double[] p = flies.at(b), q = flies.at(b + 0.05);
				double yaw = Math.toDegrees(Math.atan2(q[0] - p[0], -(q[2] - p[2]) + 1e-6)) * (from + b - still < 4 * H ? 0.9 : 0);
				s.flightHistory.record(p[1] * 0.35, (float) (Cast.ground.turn() + yaw));
			}
			light(s, 13, 15);
		});
		double lift = 0.28;
		hero(null, t -> stands, (t, s) -> {
			holds(s, lift);
			s.xRot = -18;
			light(s, 13, 0);
		});
		DoubleFunction<double[]> eye = switch (k) {
			case 0 -> t -> mix(see(-1.0, 0.8, -4.2, 0.4, 5.6, 12, 4, 70), see(-0.7, 0.7, -3.6, 0.3, 5.6, 12, 1, 66), ease(t, -0.2, 1));
			case 1 -> t -> {
				double[] d = flies.at(t);
				return see(0.85, 1.9, 0.9, d[0], d[1] + 0.6, d[2] - 3, -6 + 8 * t, 60 - 4 * t);
			};
			default -> t -> mix(see(-0.7, 0.6, -3.2, 0, 6.4, 12, -5, 74), see(-0.4, 0.7, -4.0, 0, 7.0, 12, 2, 80), ease(t, still, 1.3));
		};
		return new Shot((k == 2 ? 6 : 2) * H, eye, t -> held(stands, lift, 1.25, 0.6 + (k == 2 ? 0.6 * ease(t, still, 1) : 0), 0, -12), t -> {
			if (k == 2 && t > still + 0.6 && Math.round(t * 20) % 2 == 0) {
				double[] d = flies.at(t);
				spray(ParticleTypes.EXPLOSION_EMITTER, 1, d[0], d[1] + 1.5, d[2] - 1, 9, 0);
			}
		});
	}
}
