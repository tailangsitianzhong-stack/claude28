package com.twist;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** "All of them": whoever lives in this world is black and white and has the same face, and the village is full of bottles. Everybody in it is grown up. They are the game's own and walk and look about by themselves; and he has nothing but a mouse and keys. */
final class Diddy extends Scene {
	private static final double WIDE = 70;
	private Human me;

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
			Eye.zoom = Double.NaN;
			Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		takes.hud(false);
	}

	// ---- who is there: they live, and what they do the game does

	private static double yawTo(Vec3 from, Vec3 to) {
		return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	private static double pitchTo(Vec3 from, Vec3 to) {
		return -Math.toDegrees(Math.atan2(to.y - from.y, Math.hypot(to.x - from.x, to.z - from.z)));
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

	/** Goes to somebody until he stands before him. */
	private static final class Comes extends Goal {
		private final Mob one;
		private final Supplier<Entity> to;
		private final double speed, near;

		Comes(Mob one, Supplier<Entity> to, double speed, double near) {
			this.one = one;
			this.to = to;
			this.speed = speed;
			this.near = near;
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return one.distanceTo(to.get()) > near;
		}

		@Override
		public void start() {
			one.getNavigation().moveTo(to.get(), speed);
		}

		@Override
		public void tick() {
			if (one.getNavigation().isDone()) {
				start();
			}
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void stop() {
			one.getNavigation().stop();
		}
	}

	/** Looks at him and at nobody else. */
	private static final class Stares extends Goal {
		private final Mob one;
		private final Supplier<Entity> at;

		Stares(Mob one, Supplier<Entity> at) {
			this.one = one;
			this.at = at;
			setFlags(EnumSet.of(Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return true;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			one.getLookControl().setLookAt(at.get());
		}
	}

	private static void wants(Mob one, Goal... what) {
		one.goalSelector.removeAllGoals(g -> true);
		for (int i = 0; i < what.length; i++) {
			one.goalSelector.addGoal(i, what[i]);
		}
	}

	/** Somebody grown up who stands there and has nothing in mind yet. */
	private static <E extends Mob> E lives(ServerPlayer player, EntityType<E> kind, double x, double z, double yaw) {
		ServerLevel level = player.level();
		E one = kind.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		one.snapTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)), z, (float) yaw, 0);
		one.yHeadRot = one.yHeadRotO = one.yBodyRot = one.yBodyRotO = (float) yaw;
		one.setPersistenceRequired();
		one.targetSelector.removeAllGoals(g -> true);
		wants(one);
		level.addFreshEntity(one);
		return one;
	}

	private static Villager villager(ServerPlayer player, ResourceKey<VillagerProfession> as, double x, double z, double yaw) {
		Villager one = lives(player, EntityTypes.VILLAGER, x, z, yaw);
		one.setVillagerData(one.getVillagerData().withProfession(player.level().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(as)));
		one.getBrain().removeAllBehaviors();
		return one;
	}

	/** Those who lived here before are gone; and whoever is wanted is there. */
	private void people(Consumer<ServerPlayer> who) {
		stage.server(player -> {
			player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(180)).forEach(Entity::discard);
			who.accept(player);
			return null;
		});
	}

	// ---- he himself: a mouse and keys

	private static LocalPlayer he() {
		return Minecraft.getInstance().player;
	}

	private void sees(double x, double y, double z) {
		Vec3 what = new Vec3(x, y, z);
		me.look(yawTo(he().getEyePosition(), what), pitchTo(he().getEyePosition(), what));
	}

	/** Looks somebody in the face. */
	private void sees(Entity one, double lower) {
		Entity seen = Minecraft.getInstance().level.getEntity(one.getId());
		if (seen != null) {
			sees(seen.getX(), seen.getEyeY() - lower, seen.getZ());
		}
	}

	/** Stands there; seen with his own eyes, or from before him as with F5. */
	private void stands(double x, double z, double yaw, double pitch, String mode, CameraType from, double wide, long seed, Consumer<ServerPlayer> who) {
		double y = stage.server(player -> player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)));
		stage.say("gamemode " + mode);
		stage.say(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.1f %.1f", x, y, z, yaw, pitch));
		stage.ticks(10);
		me = new Human(seed, yaw, pitch);
		film.mouse = this::hand;
		film.camera = null;
		stage.game(() -> {
			hand(0);
			Eye.now = null;
			Eye.zoom = wide;
			Minecraft.getInstance().options.setCameraType(from);
		});
		takes.hud(true);
		takes.land();
		people(who);
		stage.ticks(12);
	}

	private void stands(double x, double z, Vec3 sees, long seed, Consumer<ServerPlayer> who) {
		Vec3 eye = new Vec3(x, 65.62, z);
		stands(x, z, yawTo(eye, sees), pitchTo(eye, sees), "adventure", CameraType.FIRST_PERSON, WIDE, seed, who);
	}

	private void hand(double t) {
		LocalPlayer who = he();
		double[] to = me.at(t);
		who.setYRot((float) to[0]);
		who.setXRot((float) to[1]);
		who.yRotO = who.getYRot();
		who.xRotO = who.getXRot();
		who.yHeadRot = who.yHeadRotO = who.getYRot();
	}

	private void feet() {
		LocalPlayer who = he();
		me.keys(who.getX(), who.getZ(), who.getYRot(), Math.hypot(who.getX() - who.xo, who.getZ() - who.zo));
		Options keys = Minecraft.getInstance().options;
		keys.keyUp.setDown(me.forward);
		keys.keyLeft.setDown(me.strafe < 0);
		keys.keyRight.setDown(me.strafe > 0);
	}

	private static void click(KeyMapping key) {
		KeyMapping.click(key.getKey());
	}

	/** Clicks again and again, never quite evenly. */
	private DoubleConsumer punches(long seed, double from) {
		Random random = new Random(seed);
		double[] next = {from};
		return t -> {
			if (t >= next[0] - 1e-6) {
				click(Minecraft.getInstance().options.keyAttack);
				next[0] += 0.15 + 0.05 * random.nextInt(2);
			}
		};
	}

	/** The block in the middle of what he sees, if his arm is long enough. */
	private static BlockPos aims() {
		return Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
	}

	// ---- the story

	/** What is going on with his world? */
	private void rage() {
		mown(622, 796, 640, 818);
		stands(630.5, 808.5, 6, -2, "creative", CameraType.THIRD_PERSON_FRONT, 50, 3, player -> {
		});
		DoubleConsumer hits = punches(1, 0.05);
		roll(2.2, t -> {
			hits.accept(t);
			me.look(t < 0.55 ? 6 : t < 0.95 ? -22 : t < 1.4 ? 24 : -2, t < 1.4 ? 1 : -5);
		});
	}

	/** The cows, the pigs, the villagers; and the golem stands behind him. */
	private void all() {
		mown(622, 786, 640, 814);
		Mob[] they = new Mob[4];
		stands(630.3, 794.6, new Vec3(633.4, 65.0, 799.0), 5, player -> {
			they[0] = lives(player, EntityTypes.COW, 632.7, 798.3, 156);
			they[1] = lives(player, EntityTypes.PIG, 627.9, 800.6, -165);
			they[2] = villager(player, VillagerProfession.FARMER, 630.9, 803.2, 172);
			they[3] = lives(player, EntityTypes.IRON_GOLEM, 630.6, 788.6, 4);
		});
		double[] notices = {0, 0.75, 1.6, 0.2};
		roll(4.2, t -> {
			for (int i = 0; i < 4; i++) {
				if (at(t, notices[i])) {
					Mob one = they[i];
					boolean comes = i == 3;
					soon(player -> wants(one, comes ? new Goal[] {new Stares(one, () -> player), new Comes(one, () -> player, 0.6, 3.6)} : new Goal[] {new Stares(one, () -> player)}));
				}
				if (at(t, new double[] {0.3, 1.2, 2.05, 9}[i])) {
					Mob one = they[i];
					soon(player -> one.playAmbientSound());
				}
			}
			if (at(t, 0.5)) {
				me.go(new double[] {630.3, 794.6}, new double[] {630.4, 796.3}, new double[] {630.5, 797.9});
			}
			if (t < 0.72) {
				sees(they[0], 0.2);
			} else if (t < 1.75) {
				sees(they[1], 0);
			} else if (t < 2.7) {
				sees(they[2], 0.1);
			} else {
				sees(they[3], 0.3);
			}
			feet();
		});
	}

	/** They all are. */
	private void crowd() {
		mown(620, 790, 642, 818);
		stands(630.5, 810.5, 0, -14, "creative", CameraType.THIRD_PERSON_FRONT, WIDE, 8, player -> {
			Random random = new Random(6);
			double[][] places = {{628.9, 808.9}, {632.3, 808.3}, {630.6, 806.2}, {628.0, 804.9}, {626.2, 806.2}, {629.2, 804.2}, {631.3, 803.6}, {626.0, 808.8}, {629.3, 801.2}, {627.6, 802.0}, {634.9, 808.6}, {628.9, 798.8}, {631.3, 798.0}, {625.6, 804.4}, {631.0, 800.2}, {634.6, 811.2}, {626.4, 811.4}};
			List<EntityType<? extends Mob>> kinds = List.of(EntityTypes.PIG, EntityTypes.COW, EntityTypes.VILLAGER, EntityTypes.IRON_GOLEM, EntityTypes.VILLAGER, EntityTypes.SHEEP, EntityTypes.VILLAGER, EntityTypes.COW, EntityTypes.HORSE, EntityTypes.VILLAGER, EntityTypes.SHEEP, EntityTypes.VILLAGER, EntityTypes.COW, EntityTypes.IRON_GOLEM, EntityTypes.VILLAGER, EntityTypes.CHICKEN, EntityTypes.CHICKEN);
			List<ResourceKey<VillagerProfession>> jobs = List.of(VillagerProfession.LIBRARIAN, VillagerProfession.FARMER, VillagerProfession.BUTCHER, VillagerProfession.NONE, VillagerProfession.CLERIC);
			for (int i = 0, k = 0; i < places.length; i++) {
				double yaw = 18 * random.nextGaussian();
				Mob one = kinds.get(i) == EntityTypes.VILLAGER ? villager(player, jobs.get(k++ % jobs.size()), places[i][0], places[i][1], yaw) : lives(player, kinds.get(i), places[i][0], places[i][1], yaw);
				wants(one, new Stares(one, () -> player));
			}
		});
		DoubleConsumer hits = punches(4, 0.1);
		roll(2.0, t -> {
			hits.accept(t);
			me.look(t < 0.5 ? 2 : t < 1.2 ? -9 : 5, -15);
		});
	}

	/** The golem has a present, and not a flower. He comes round the corner and sees it. */
	private void gift() {
		mown(626, 806, 642, 822);
		Mob[] they = new Mob[2];
		stands(635.7, 819.6, new Vec3(635.05, 65.4, 812.6), 11, player -> {
			they[0] = lives(player, EntityTypes.IRON_GOLEM, 633.0, 811.2, -58);
			they[1] = villager(player, VillagerProfession.NONE, 635.9, 813.0, 20);
			wants(they[0], new Stares(they[0], () -> they[1]));
			wants(they[1], new Stares(they[1], () -> player));
		});
		roll(3.4, t -> {
			if (at(t, 0.05)) {
				me.go(new double[] {635.7, 819.6}, new double[] {635.6, 817.8});
				soon(player -> wants(they[0], new Stares(they[0], () -> they[1]), new Comes(they[0], () -> they[1], 0.6, 1.9)));
			}
			if (at(t, 0.95)) { // the villager looks what it has, and back at him
				soon(player -> wants(they[1], new Stares(they[1], () -> they[0])));
			}
			if (at(t, 1.2)) {
				soon(player -> wants(they[1], new Stares(they[1], () -> player)));
			}
			if (at(t, 0.6)) {
				soon(player -> ((IronGolem) they[0]).offerFlower(true));
			}
			if (at(t, 1.3) || at(t, 1.9) || at(t, 2.5)) { // as they do it themselves
				soon(player -> {
					player.level().broadcastEntityEvent(they[1], (byte) 12);
					if (t < 2.2) {
						player.level().sendParticles(ParticleTypes.HEART, they[0].getX(), they[0].getEyeY(), they[0].getZ(), 4, 0.6, 0.4, 0.6, 0);
					}
				});
			}
			if (at(t, 1.6)) {
				soon(player -> they[1].playAmbientSound());
			}
			if (at(t, 2.3)) { // and then the golem sees him too
				soon(player -> wants(they[0], new Stares(they[0], () -> player)));
			}
			sees(635.1, 65.4, 812.6);
			feet();
		});
	}

	/** A street with a bottle on it, and another one; and then he opens the doors of a house, one after the other. */
	private void street() {
		mown(622, 786, 645, 814);
		stage.server(player -> {
			bottles(player.level());
			return null;
		});
		BlockPos[] doors = {new BlockPos(633, 65, 803), new BlockPos(633, 65, 802)};
		stands(630.4, 811.8, new Vec3(630.5, 64.2, 806.8), 9, player -> {
		});
		int[] did = {0, 0}; // doors that are open, and ticks for which he has had the next one before his eyes
		double[] free = {0};
		roll(5.0, t -> {
			LocalPlayer who = he();
			if (at(t, 0.2)) {
				me.go(new double[] {630.4, 811.8}, new double[] {631.5, 807.0}, new double[] {630.9, 804.4}, new double[] {630.6, 803.2});
			}
			if (t < 0.6) {
				sees(630.5, 64.4, 806.5);
			} else if (t < 1.25) {
				sees(627.0, 65.6, 796.0);
			} else if (who.getZ() > 805.2) {
				sees(632.6, 65.9, 799.0);
			} else if (did[0] < 2) {
				sees(633.1, 66.1, doors[did[0]].getZ() + 0.5);
			} else {
				sees(636.0, 65.9, 803.0);
			}
			if (did[0] < 2 && who.getZ() < 805.2) {
				BlockPos at = aims();
				did[1] = at != null && (at.equals(doors[did[0]]) || at.equals(doors[did[0]].above())) ? did[1] + 1 : 0;
				if (did[1] >= 3) { // he has it, and his finger comes a little later
					click(Minecraft.getInstance().options.keyUse);
					film.note("opens");
					did[0]++;
					did[1] = -1;
					free[0] = t + 0.25;
				}
			} else if (did[0] == 2 && t >= free[0] && free[0] > 0) {
				me.go(new double[] {who.getX(), who.getZ()}, new double[] {631.9, 803.0});
				free[0] = 0;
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
		double[][] from = {{636.9, 819.0, 100}, {630.6, 820.6, -60}, {641.6, 820.8, 150}, {637.6, 824.5, 170}};
		double[] notices = {0.3, 1.0, 1.2, 1.4};
		List<ResourceKey<VillagerProfession>> jobs = List.of(VillagerProfession.NONE, VillagerProfession.LIBRARIAN, VillagerProfession.CLERIC, VillagerProfession.FARMER);
		Mob[] they = new Mob[4];
		stands(636.6, 811.4, new Vec3(636.6, 65.4, 820), 14, player -> {
			for (int i = 0; i < 4; i++) {
				they[i] = villager(player, jobs.get(i), from[i][0], from[i][1], from[i][2]);
				they[i].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Oil.ITEM.get()));
			}
		});
		roll(4.0, t -> {
			for (int i = 0; i < 4; i++) {
				if (at(t, notices[i])) {
					Mob one = they[i];
					double near = i == 0 ? 1.6 : 2.8;
					soon(player -> wants(one, new Stares(one, () -> player), new Comes(one, () -> player, 0.5, near)));
				}
			}
			if (at(t, 0.5) || at(t, 1.8) || at(t, 3.0)) {
				soon(player -> they[0].playAmbientSound());
			}
			sees(they[0], 0.25);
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
