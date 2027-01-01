package com.twist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** "All of them": whoever lives in this world is black and white and has the same face, and the village is full of bottles. Everybody in it is grown up. */
final class Diddy extends Scene {
	private static final double WIDE = 70;
	private Human me;
	/** Whom they all look at. */
	private Vec3 seen = Vec3.ZERO;

	Diddy(Stage stage, Takes takes) {
		super(stage, takes);
	}

	void run(String name) {
		if (name.equals("d_map")) {
			map();
			return;
		}
		Skins.friend = stage.game(() -> Minecraft.getInstance().player.getUUID());
		stage.say("gamemode spectator");
		takes.hud(false);
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "random_tick_speed")) {
			stage.say("gamerule minecraft:" + rule + (rule.equals("random_tick_speed") ? " 0" : " false"));
		}
		stage.say("weather clear");
		stage.say("time set " + Twist.word("TWIST_TIME", "3000"));
		Cast.ground = new Cast.Ground(Vec3.ZERO, 0);
		Cast.on = true;
		Cast.now = 0;
		film = new Film(stage, name);
		switch (name) {
			case "d_rage" -> rage();
			case "d_all" -> all();
			case "d_crowd" -> crowd();
			case "d_gift" -> gift();
			case "d_street" -> street();
			case "d_near" -> near();
			default -> throw new IllegalArgumentException(name);
		}
		stage.game(Scene::rests);
		film.end();
		stage.game(() -> {
			Cast.clear();
			Eye.zoom = Double.NaN;
			Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		takes.hud(false);
	}

	// ---- who is there

	private static double yawTo(Vec3 from, Vec3 to) {
		return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	private static double pitchTo(Vec3 from, Vec3 to) {
		return -Math.toDegrees(Math.atan2(to.y - from.y, Math.hypot(to.x - from.x, to.z - from.z)));
	}

	private static double[] at(double x, double y, double z, double yaw) {
		return new double[] {x, y, z, yaw};
	}

	/** How high one stands there. */
	private static double ground(double x, double z) {
		return Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
	}

	/** Goes straight on, and up and down the steps without a jerk. */
	private static double[] goes(double x, double z, double yaw) {
		double a = Math.toRadians(yaw), y = 0;
		for (int i = -3; i <= 3; i++) {
			y += ground(x - Math.sin(a) * i * 0.1, z + Math.cos(a) * i * 0.1) / 7;
		}
		return at(x, y, z, yaw);
	}

	/** Without the grass, which would stand before the eyes. */
	private void mown(int x0, int z0, int x1, int z1) {
		stage.say(String.format(Locale.ROOT, "tp @s %d 72 %d", (x0 + x1) / 2, (z0 + z1) / 2));
		stage.ticks(20);
		stage.server(player -> {
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					for (int y = 67; y >= 62; y--) {
						BlockPos at = new BlockPos(x, y, z);
						if (player.level().getBlockState(at).is(Blocks.SHORT_GRASS) || player.level().getBlockState(at).is(Blocks.TALL_GRASS)) {
							player.level().setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
						}
					}
				}
			}
			return null;
		});
	}

	private static ItemStack oil() {
		return new ItemStack(Oil.ITEM.get());
	}

	/** Somebody who looks where he looks, until he notices who is there; from then on he stares. aside: where his head is before. */
	private <E extends LivingEntity> E mob(EntityType<E> kind, double notices, double aside, double down, Cast.Path_ path) {
		E one = kind.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
		Cast.<LivingEntityRenderState>add(one, path, (t, s) -> stares(one, t, s, notices, aside, down, path));
		return one;
	}

	private void stares(LivingEntity one, double t, LivingEntityRenderState s, double notices, double aside, double down, Cast.Path_ path) {
		double[] p = path.at(t);
		Vec3 eye = new Vec3(p[0], p[1] + one.getEyeHeight(), p[2]);
		double yaw = Math.clamp(Mth.wrapDegrees(yawTo(eye, seen) - p[3]), -72, 72), pitch = Math.clamp(pitchTo(eye, seen), -40, 40), turned = ease(t, notices, 0.22);
		s.yRot = (float) (aside + (yaw - aside) * turned);
		s.xRot = (float) (down + (pitch - down) * turned);
	}

	private <E extends LivingEntity> E stands(EntityType<E> kind, double notices, double aside, double down, double x, double z, double yaw) {
		double y = ground(x, z);
		return mob(kind, notices, aside, down, t -> at(x, y, z, yaw));
	}

	private static Villager works(Villager one, ResourceKey<VillagerProfession> as) {
		var all = Minecraft.getInstance().level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
		one.setVillagerData(one.getVillagerData().withProfession(all.getOrThrow(as)));
		return one;
	}

	// ---- seen with his own eyes

	private static Vec3 eyes() {
		return Minecraft.getInstance().player.getEyePosition();
	}

	private void sees(double x, double y, double z) {
		Vec3 what = new Vec3(x, y, z);
		me.look(yawTo(eyes(), what), pitchTo(eyes(), what));
	}

	/** Stands there, and we are behind his eyes. */
	private void behind(double x, double y, double z, Vec3 sees, long seed, Runnable who) {
		Vec3 eye = new Vec3(x, y + 1.62, z);
		double yaw = yawTo(eye, sees), pitch = pitchTo(eye, sees);
		stage.say(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.1f %.1f", x, y, z, yaw, pitch));
		stage.say("gamemode adventure");
		stage.ticks(10);
		me = new Human(seed, yaw, pitch);
		film.mouse = this::hand;
		film.camera = null;
		stage.game(() -> {
			who.run();
			hand(0);
			Eye.now = null;
			Eye.zoom = WIDE;
			Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
		});
		takes.hud(true);
		stage.ticks(5);
		takes.land();
	}

	private void hand(double t) {
		LocalPlayer who = Minecraft.getInstance().player;
		double[] to = me.at(t);
		who.setYRot((float) to[0]);
		who.setXRot((float) to[1]);
		who.yRotO = who.getYRot();
		who.xRotO = who.getXRot();
		who.yHeadRot = who.yHeadRotO = who.getYRot();
		seen = who.getEyePosition();
		Cast.at(t);
	}

	private void feet() {
		LocalPlayer who = Minecraft.getInstance().player;
		me.keys(who.getX(), who.getZ(), who.getYRot(), Math.hypot(who.getX() - who.xo, who.getZ() - who.zo));
		Options keys = Minecraft.getInstance().options;
		keys.keyUp.setDown(me.forward);
		keys.keyLeft.setDown(me.strafe < 0);
		keys.keyRight.setDown(me.strafe > 0);
	}

	// ---- seen from before him, as with F5

	/** How long ago he has hit, at a click that is never quite even. */
	private static double[] clicks(long seed, double from, double to) {
		Random random = new Random(seed);
		List<Double> all = new ArrayList<>();
		for (double t = from; t < to; t += 0.165 + 0.035 * random.nextDouble()) {
			all.add(t);
		}
		return all.stream().mapToDouble(Double::doubleValue).toArray();
	}

	private interface Front {
		/** yaw and pitch he wants, and how far the camera is. */
		double[] at(double t);
	}

	private void front(double x, double y, double z, double yaw, double pitch, long seed, double[] clicks, Front front, Runnable who, double lasts, DoubleConsumer tick) {
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f", x + 6, y + 3, z));
		stage.ticks(20);
		me = new Human(seed, yaw, pitch);
		double[] is = {yaw, pitch, yaw};
		Vec3 eye = new Vec3(x, y + 1.62, z);
		DoubleFunction<Eye> camera = t -> {
			double far = front.at(t)[2];
			Vec3 from = eye.add(Vec3.directionFromRotation((float) is[1], (float) is[0]).scale(far));
			return new Eye(from, (float) is[0] + 180, (float) -is[1], 0, (float) WIDE);
		};
		stage.game(() -> {
			Cast.Hero hero = new Cast.Hero();
			Cast.<AvatarRenderState>add(hero, t -> at(x, y, z, is[2]), (t, s) -> {
				s.yRot = (float) Mth.wrapDegrees(is[0] - is[2]);
				s.xRot = (float) is[1];
				double last = -9;
				for (double c : clicks) {
					last = c <= t ? c : last;
				}
				double p = (t - last) / 0.3;
				if (p > 0 && p < 1) {
					s.swingAnimation = (float) p;
					s.currentSwing = new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, 6);
				}
			});
			who.run();
			Eye.now = camera.apply(0);
			seen = Eye.now.at();
		});
		stage.ticks(20);
		takes.land();
		film.camera = (t, part) -> {
			double[] wants = front.at(t);
			me.look(wants[0], wants[1]);
			double[] now = me.at(t);
			is[0] = now[0];
			is[1] = now[1];
			is[2] += Mth.wrapDegrees(now[0] - is[2]) * 0.16; // the body comes after the head
			Eye from = camera.apply(t);
			seen = from.at();
			Cast.at(t);
			return from;
		};
		roll(lasts, tick);
	}

	// ---- the story

	/** What is going on with his world? */
	private void rage() {
		mown(622, 796, 640, 814);
		front(630.5, 64, 808.5, 6, -2, 3, clicks(1, 0.05, 9), t -> new double[] {t < 0.55 ? 6 : t < 0.95 ? -22 : t < 1.4 ? 24 : -2, t < 1.4 ? 1 : -5, 2.45}, () -> {
		}, 2.2, t -> {
		});
	}

	/** The cows, the pigs, the villagers; and the golem stands behind him. */
	private void all() {
		mown(622, 786, 640, 814);
		behind(630.3, 64, 794.6, new Vec3(633.4, 65.0, 799.0), 5, () -> {
			stands(EntityTypes.COW, 0.1, 40, 20, 632.7, 798.3, 156);
			stands(EntityTypes.PIG, 0.8, -50, 10, 627.9, 800.6, -165);
			works(stands(EntityTypes.VILLAGER, 1.6, 55, 5, 630.9, 803.2, 172), VillagerProfession.FARMER);
			mob(EntityTypes.IRON_GOLEM, -1, 0, 0, t -> goes(630.6, 790.5 + 1.5 * Math.clamp(t, 0, 2.55), 4));
		});
		roll(4.2, t -> {
			if (at(t, 0.5)) {
				me.go(new double[] {630.3, 794.6}, new double[] {630.4, 796.3}, new double[] {630.5, 797.9});
			}
			if (t < 0.72) {
				sees(632.35, 65.15, 797.5);
			} else if (t < 1.75) {
				sees(628.1, 65.2, 799.9);
			} else if (t < 2.7) {
				sees(630.9, 65.5, 803.2);
			} else {
				sees(630.6, 66.2, 794.3);
			}
			feet();
		});
	}

	/** They all are. */
	private void crowd() {
		mown(620, 790, 642, 816);
		front(630.5, 64, 810.5, 0, -12, 8, clicks(4, 0.1, 9), t -> new double[] {t < 0.5 ? 2 : t < 1.2 ? -5 : 3, -16, 2.3 + 1.9 * ease(t, 0.05, 0.8)}, () -> {
			Random random = new Random(6);
			double[][] places = {{628.9, 808.9}, {632.3, 808.3}, {630.6, 806.2}, {628.0, 804.9}, {626.2, 806.2}, {629.2, 804.2}, {631.3, 803.6}, {626.0, 808.8}, {629.3, 801.2}, {627.6, 802.0}, {634.9, 808.6}, {628.9, 798.8}, {631.3, 798.0}, {625.6, 804.4}, {631.0, 800.2}, {634.6, 811.2}, {626.4, 811.4}};
			List<EntityType<? extends LivingEntity>> kinds = List.of(EntityTypes.PIG, EntityTypes.COW, EntityTypes.VILLAGER, EntityTypes.IRON_GOLEM, EntityTypes.VILLAGER, EntityTypes.SHEEP, EntityTypes.VILLAGER, EntityTypes.COW, EntityTypes.HORSE, EntityTypes.VILLAGER, EntityTypes.SHEEP, EntityTypes.VILLAGER, EntityTypes.COW, EntityTypes.IRON_GOLEM, EntityTypes.VILLAGER, EntityTypes.CHICKEN, EntityTypes.CHICKEN);
			List<ResourceKey<VillagerProfession>> jobs = List.of(VillagerProfession.LIBRARIAN, VillagerProfession.FARMER, VillagerProfession.BUTCHER, VillagerProfession.NONE, VillagerProfession.CLERIC);
			for (int i = 0, k = 0; i < places.length; i++) {
				LivingEntity one = stands(kinds.get(i), -1, 0, 0, places[i][0], places[i][1], 18 * random.nextGaussian());
				if (one instanceof Villager villager) {
					works(villager, jobs.get(k++ % jobs.size()));
				}
			}
		}, 2.0, t -> {
		});
	}

	/** The golem has a present, and not a flower. */
	private void gift() {
		double gx = 634.5, vx = 636.35, z = 812.3, vz = 813.1;
		mown(628, 806, 642, 820);
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f", 636.0, 68.0, 819.0));
		stage.ticks(20);
		stage.game(() -> {
			Cast.Path_ comes = t -> at(gx - 1.0 * (1 - Math.clamp(t / 0.8, -1, 1)), 64, z - 0.5 * (1 - Math.clamp(t / 0.8, -1, 1)), -60);
			var golem = EntityTypes.IRON_GOLEM.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
			golem.handleEntityEvent((byte) 11);
			Cast.<IronGolemRenderState>add(golem, comes, (t, s) -> {
				s.offerFlowerTick = 400 - (int) (t * 20);
				s.xRot = (float) (12 + 6 * ease(t, 0.9, 0.3));
				s.yRot = 6;
			});
			var villager = EntityTypes.VILLAGER.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
			Cast.<LivingEntityRenderState>add(villager, t -> at(vx, 64, vz, 38), (t, s) -> {
				s.yRot = (float) (-30 + 45 * ease(t, 0.35, 0.25));
				s.xRot = (float) (-16 * ease(t, 0.35, 0.25) + 30 * (ease(t, 1.0, 0.2) - ease(t, 1.6, 0.2)));
			});
			works(villager, VillagerProfession.NONE);
			Eye.now = gifts(0);
		});
		stage.ticks(20);
		takes.land();
		film.camera = (t, part) -> {
			Cast.at(t);
			return gifts(t);
		};
		Random random = new Random(2);
		roll(3.1, t -> {
			var level = Minecraft.getInstance().level;
			int step = (int) Math.round(t * 20);
			if (t > 0.75 && t < 2.0 && step % 4 == 0) {
				level.addParticle(ParticleTypes.HEART, gx + random.nextDouble() * 1.4 - 0.7, 66.4 + random.nextDouble() * 0.5, z + random.nextDouble() * 0.8 - 0.6, 0, 0, 0);
			}
			if (t > 1.3 && step % 3 == 0) {
				level.addParticle(ParticleTypes.HEART, vx + random.nextDouble() * 1.3 - 0.65, 65.5 + random.nextDouble() * 0.9, vz + random.nextDouble() * 0.8 - 0.6, 0, 0, 0);
			}
		});
	}

	private static Eye gifts(double t) {
		double p = ease(t, 0, 3.4);
		return Eye.look(new Vec3(635.75, 65.5, 818.1 - 0.7 * p), new Vec3(635.35, 65.5, 812.6), 0, 58);
	}

	/** A street with a bottle on it, and another one; and then he opens the doors of a house. */
	private void street() {
		mown(622, 786, 645, 814);
		stage.server(player -> {
			bottles(player.level());
			return null;
		});
		BlockPos[] doors = {new BlockPos(633, 65, 803), new BlockPos(633, 65, 802)};
		behind(630.4, 64, 811.8, new Vec3(630.5, 64.2, 806.8), 9, () -> {
		});
		double[] opens = {Double.NaN};
		boolean[] did = new boolean[2];
		roll(4.8, t -> {
			LocalPlayer who = Minecraft.getInstance().player;
			if (at(t, 0.3)) {
				me.go(new double[] {630.4, 811.8}, new double[] {631.5, 807.0}, new double[] {630.9, 804.4}, new double[] {630.3, 802.9});
			}
			if (t < 0.7) {
				sees(630.5, 64.4, 806.5);
			} else if (t < 1.35) {
				sees(627.0, 65.6, 796.0);
			} else if (who.getZ() > 804.6) {
				sees(632.6, 65.9, 799.0);
			} else {
				sees(633.5, 66.0, 803.0);
			}
			if (Double.isNaN(opens[0]) && me.left() < 0.4 && t > 1.5) {
				opens[0] = t + 0.25;
			}
			for (int i = 0; i < 2; i++) {
				if (!did[i] && t >= opens[0] + 0.3 * i) {
					did[i] = true;
					Minecraft.getInstance().gameMode.useItemOn(who, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(doors[i]), Direction.WEST, doors[i], false));
					swing();
					film.note("opens");
				}
			}
			feet();
		});
	}

	private static void put(ServerLevel level, int x, int y, int z, Direction to) {
		level.setBlock(new BlockPos(x, y, z), Oil.BLOCK.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, to), 2 | 16);
	}

	/** One on the way, more and more beside it, and the house is full. */
	private static void bottles(ServerLevel level) {
		Random random = new Random(12);
		put(level, 630, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 630, 806), 806, Direction.SOUTH);
		for (int x = 617; x <= 643; x++) {
			for (int z = 776; z <= 808; z++) {
				boolean way = x >= 629 && x <= 631 || x == 632 && z >= 800 && z <= 805;
				if (way || random.nextDouble() > 0.1 + 0.022 * (808 - z)) {
					continue;
				}
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (level.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty() && level.getBlockState(new BlockPos(x, y, z)).canBeReplaced()) {
					put(level, x, y, z, random.nextInt(4) > 0 ? Direction.SOUTH : Direction.EAST);
				}
			}
		}
		for (int x = 634; x <= 641; x++) {
			for (int z = 800; z <= 805; z++) {
				for (int y = 65; y <= 69; y++) {
					if (level.getBlockState(new BlockPos(x, y, z)).isAir()) {
						put(level, x, y, z, Direction.WEST);
					}
				}
			}
		}
	}

	/** In the middle of the village somebody has one in his hands. */
	private void near() {
		mown(624, 806, 646, 828);
		stage.server(player -> {
			for (int[] p : new int[][] {{632, 817}, {638, 816}, {633, 823}, {638, 825}, {630, 819}, {640, 818}}) {
				put(player.level(), p[0], player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p[0], p[1]), p[1], Direction.NORTH);
			}
			return null;
		});
		behind(636.6, 64, 811.4, new Vec3(636.6, 65.4, 820), 14, () -> {
			// from, to, when he starts
			double[][] goes = {{637.6, 819.2, 636.6, 812.85, 0.35}, {630.6, 820.6, 635.4, 814.3, 1.0}, {641.6, 820.8, 637.9, 814.2, 1.2}, {637.6, 824.5, 636.8, 815.6, 1.4}};
			for (int i = 0; i < goes.length; i++) {
				double[] f = goes[i];
				double far = Math.hypot(f[2] - f[0], f[3] - f[1]), yaw = Math.toDegrees(Math.atan2(-(f[2] - f[0]), f[3] - f[1]));
				Villager one = mob(EntityTypes.VILLAGER, f[4], 60, 0, t -> {
					double p = Math.clamp((t - f[4] - 0.15) * 2.4, 0, far) / far;
					return goes(f[0] + (f[2] - f[0]) * p, f[1] + (f[3] - f[1]) * p, yaw);
				});
				one.setItemInHand(InteractionHand.MAIN_HAND, oil());
				works(one, i == 0 ? VillagerProfession.NONE : i == 1 ? VillagerProfession.LIBRARIAN : i == 2 ? VillagerProfession.CLERIC : VillagerProfession.FARMER);
			}
		});
		roll(3.5, t -> {
			double p = Math.clamp((t - 0.5) * 2.4 / 6.43, 0, 1);
			sees(637.5 - p, 65.3, 819.2 - 6.35 * p);
			feet();
		});
	}

	/** What the ground is made of and how high it is: x, z, height, block; TWIST_WHERE="x0 z0 x1 z1". */
	private void map() {
		String[] w = Twist.word("TWIST_WHERE", "596 760 690 850").split(" ");
		int x0 = Integer.parseInt(w[0]), z0 = Integer.parseInt(w[1]), x1 = Integer.parseInt(w[2]), z1 = Integer.parseInt(w[3]);
		stage.say("gamemode spectator");
		stage.say(String.format(Locale.ROOT, "tp @s %d 100 %d", (x0 + x1) / 2, (z0 + z1) / 2));
		stage.ticks(60);
		List<String> out = stage.server(player -> {
			var level = player.level();
			List<String> all = new ArrayList<>();
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					level.getChunk(x >> 4, z >> 4);
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					StringBuilder column = new StringBuilder(x + "\t" + z + "\t" + y);
					for (int h = y; h > y - 12; h--) {
						column.append('\t').append(BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(x, h, z)).getBlock()).getPath());
					}
					all.add(column.toString());
					for (int h = y + 2; h > y - 12; h--) {
						var state = level.getBlockState(new BlockPos(x, h, z));
						String its = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
						if (its.contains("door") || its.contains("bell") || its.contains("chest") || its.contains("torch")) {
							System.out.println("[twist] there " + x + " " + h + " " + z + " " + state);
						}
					}
				}
			}
			return all;
		});
		try {
			Files.createDirectories(Path.of(Twist.word("TWIST_OUT", "out")));
			Files.write(Path.of(Twist.word("TWIST_OUT", "out"), "map.tsv"), out);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
