package com.fight;

import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import twilightforest.entity.EnforcedHomePoint;
import twilightforest.entity.boss.AlphaYeti;
import twilightforest.entity.boss.Hydra;
import twilightforest.entity.boss.KnightPhantom;
import twilightforest.entity.boss.Lich;
import twilightforest.entity.boss.Minoshroom;
import twilightforest.entity.boss.Naga;
import twilightforest.entity.boss.SnowQueen;
import twilightforest.entity.boss.UrGhast;
import twilightforest.entity.monster.Minotaur;
import twilightforest.entity.projectile.LichBolt;
import twilightforest.init.TFEntities;
import twilightforest.init.TFItems;

final class Takes {
	private final Stage stage;

	Takes(Stage stage) {
		this.stage = stage;
	}

	void run(String[] names) {
		for (String name : names) {
			if (name.startsWith("look:")) {
				look(name.substring(5));
			} else if (name.startsWith("map:")) {
				map(name.substring(4));
			} else if (name.startsWith("probe:")) {
				probe(name.substring(6));
			} else {
				rules();
				switch (name) {
					case "mino" -> maze(name);
					case "still" -> still();
					case "minoshroom" -> minoshroom(name);
					case "naga" -> naga(name);
					case "lich" -> lich(name);
					case "knights" -> knights(name);
					case "yeti" -> yeti(name);
					case "queen" -> queen(name);
					case "ghast" -> ghast(name);
					case "hydra" -> hydra(name);
					default -> throw new IllegalArgumentException(name);
				}
			}
		}
	}

	/** What he wears gets better, in the order in which one goes through the Twilight Forest. */
	private enum Gear {
		IRON("minecraft:iron_sword", null, "minecraft:iron_helmet", "minecraft:iron_chestplate", "minecraft:iron_leggings", "minecraft:iron_boots"),
		LEAF("twilightforest:steeleaf_sword", null, "twilightforest:steeleaf_helmet", "twilightforest:steeleaf_chestplate", "twilightforest:steeleaf_leggings", "twilightforest:steeleaf_boots"),
		DIAMOND("minecraft:diamond_sword", null, "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots"),
		KNIGHT("twilightforest:knightmetal_sword", null, "twilightforest:knightmetal_helmet", "twilightforest:knightmetal_chestplate", "twilightforest:knightmetal_leggings", "twilightforest:knightmetal_boots"),
		YETI("twilightforest:knightmetal_sword", "twilightforest:knightmetal_shield", "twilightforest:yeti_helmet", "twilightforest:yeti_chestplate", "twilightforest:yeti_leggings", "twilightforest:yeti_boots"),
		FIERY("twilightforest:fiery_sword", null, "twilightforest:fiery_helmet", "twilightforest:fiery_chestplate", "twilightforest:fiery_leggings", "twilightforest:fiery_boots");

		final String sword, shield;
		final String[] armour;

		Gear(String sword, String shield, String... armour) {
			this.sword = sword;
			this.shield = shield;
			this.armour = armour;
		}
	}

	private boolean ruled;

	/** He may lose hearts, but he does not die of it. */
	private void rules() {
		if (ruled) {
			return;
		}
		ruled = true;
		net.minecraft.SharedConstants.IS_RUNNING_IN_IDE = false; // the mod's falling ice is more than the game allows while somebody develops
		NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Pre.class, event -> {
			if (event.getEntity() instanceof ServerPlayer player) {
				event.setNewDamage(Math.min(Math.min(event.getNewDamage(), 4), Math.max(0, player.getHealth() - 1)));
			}
		});
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			if (!game.gui.hud.isHidden()) {
				game.gui.hud.toggle();
			}
		});
	}

	/** Stands there with a sword, and everybody else is gone. */
	private void ready(Vec3 at, double yaw, Gear gear) {
		stage.say("effect clear @s");
		stage.say("kill @e[type=!player,distance=..90]");
		stage.say("clear @s");
		stage.say("item replace entity @s weapon.mainhand with " + gear.sword + "[unbreakable={}]");
		String[] slots = {"head", "chest", "legs", "feet"};
		for (int i = 0; i < 4; i++) {
			stage.say("item replace entity @s armor." + slots[i] + " with " + gear.armour[i] + "[unbreakable={}]");
		}
		if (gear.shield != null) {
			stage.say("item replace entity @s weapon.offhand with " + gear.shield + "[unbreakable={}]");
		}
		stage.say("difficulty hard");
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f %.1f 5", at.x, at.y, at.z, yaw));
		stage.say("gamemode survival");
		stage.say("effect give @s minecraft:regeneration infinite 2 true");
		stage.say("effect give @s minecraft:saturation infinite 1 true");
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
	}

	/** Goes there, and takes the spawner away before it wakes up. */
	private void arrive(BlockPos home) {
		go(Vec3.atCenterOf(home));
		fill(home, home, Blocks.AIR.defaultBlockState(), state -> true);
	}

	private void fill(BlockPos from, BlockPos to, BlockState with, java.util.function.Predicate<BlockState> instead) {
		stage.server(player -> {
			for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
				if (instead.test(player.level().getBlockState(pos))) {
					player.level().setBlock(pos, with, 2 | 16 | 32);
				}
			}
			return null;
		});
	}

	/** Light that is not seen itself. */
	private void lights(BlockPos at, int wide, int high, int step, int level) {
		stage.server(player -> {
			for (int x = -wide; x <= wide; x += step) {
				for (int z = -wide; z <= wide; z += step) {
					BlockPos pos = at.offset(x, high, z);
					if (player.level().getBlockState(pos).isAir()) {
						player.level().setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, level), 2);
					}
				}
			}
			return null;
		});
	}

	/** The boss comes as its spawner would let it come. */
	private <T extends Mob> void spawn(EntityType<T> type, Vec3 at, BlockPos home, Consumer<T> more) {
		stage.server(player -> {
			ServerLevel level = player.level();
			if (home != null) {
				level.setBlock(home, Blocks.AIR.defaultBlockState(), 2);
			}
			T mob = type.create(level, EntitySpawnReason.SPAWNER);
			Vec3 way = player.position().subtract(at);
			mob.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0);
			mob.setYBodyRot(mob.getYRot());
			mob.setYHeadRot(mob.getYRot());
			EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.SPAWNER, null);
			if (home != null && mob instanceof EnforcedHomePoint homely) {
				homely.setRestrictionPoint(GlobalPos.of(level.dimension(), home));
			}
			more.accept(mob);
			level.addFreshEntity(mob);
			mob.setTarget(player);
			mob.setNoAi(true);
			return null;
		});
	}

	/** Something done to it in the server's own time. */
	private <T extends Entity> void each(Class<T> kind, Consumer<T> what) {
		stage.server(player -> {
			player.level().getEntitiesOfClass(kind, player.getBoundingBox().inflate(70)).forEach(what);
			return null;
		});
	}

	private Entity near(Class<? extends LivingEntity> kind) {
		return Player.find(kind, 80);
	}

	private void film(String name, double seconds, Player player, Class<? extends LivingEntity> kind, Drone drone, Consumer<Double> also) {
		stage.game(() -> Eye.now = drone.at(0, 0));
		for (int i = 0; i < 80; i++) { // until the light has found its way
			stage.tick();
			Stage.nap(60);
		}
		land();
		each(Mob.class, mob -> mob.setNoAi(false));
		Film film = new Film(stage, name);
		film.camera = drone;
		drone.again();
		film.roll(seconds, t -> {
			if (player.foe == null || player.foe.isRemoved()) {
				player.foe = near(kind);
			}
			also.accept(t);
			player.play(t);
		});
		stage.game(player::rests);
		film.end();
	}

	private static double seconds(double otherwise) {
		return Fight.number("FIGHT_SECONDS", (int) otherwise);
	}

	/** Blocks of quartz: the temple of the old picture. */
	private void quartz() {
		stage.say("gamemode spectator");
		stage.say("execute in minecraft:overworld run tp @s 0.5 203 4.5 180 0");
		stage.say("time set 5200");
		stage.say("weather clear");
		land();
		stage.server(player -> {
			ServerLevel level = player.level();
			BlockPos zero = new BlockPos(0, 200, 0);
			if (!level.getBlockState(zero.below()).isAir()) {
				return null;
			}
			BlockState smooth = Blocks.SMOOTH_QUARTZ.defaultBlockState();
			BlockState[] dots = {Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIME).defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.ORANGE).defaultBlockState(),
					Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.YELLOW).defaultBlockState(), Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState()};
			int wall = 4;
			for (int z = -44; z <= 26; z++) {
				for (int x = -22; x <= 14; x++) {
					set(level, zero, x, -1, z, (x + z & 3) == 0 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : smooth);
					set(level, zero, x, -2, z, smooth);
				}
				set(level, zero, wall - 1, 0, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
				for (int x = wall; x <= 14; x++) {
					set(level, zero, x, 0, z, smooth);
					set(level, zero, x, 6, z, Blocks.QUARTZ_BRICKS.defaultBlockState());
					set(level, zero, x, 7, z, smooth);
					set(level, zero, x, 8, z, smooth);
				}
				set(level, zero, wall, 7, z, z % 2 == 0 ? smooth : dots[Math.floorMod(z / 2, 4)]);
				set(level, zero, wall - 1, 8, z, Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState());
				for (int y = 1; y < 6; y++) {
					set(level, zero, wall + 4, y, z, Blocks.QUARTZ_BRICKS.defaultBlockState());
				}
				if (Math.floorMod(z, 4) == 2) {
					set(level, zero, wall, 1, z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
					for (int y = 2; y < 5; y++) {
						set(level, zero, wall, y, z, Blocks.QUARTZ_PILLAR.defaultBlockState());
					}
					set(level, zero, wall, 5, z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
				}
			}
			return null;
		});
	}

	private static void set(ServerLevel level, BlockPos zero, int x, int y, int z, BlockState state) {
		level.setBlock(zero.offset(x, y, z), state, 2);
	}

	private void bull(Minotaur bull) {
		bull.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.GOLDEN_MINOTAUR_AXE.get()));
		bull.getAttribute(Attributes.SCALE).setBaseValue(1.45);
		bull.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		bull.setHealth(200);
	}

	/** An empty room of the labyrinth, north-east of the minoshroom's. */
	private void maze(String name) {
		BlockPos home = new BlockPos(288, -22, -520);
		arrive(home);
		open(home, 26, 2, 21);
		lights(home, 24, 1, 4, 13);
		ready(new Vec3(288, -23, -515.5), 180, Gear.LEAF);
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		spawn(TFEntities.MINOTAUR.get(), new Vec3(288, -23, -523.5), null, this::bull);
		Player player = new Player(3);
		player.middle = new Vec3(288, 0, -519.5);
		Drone drone = new Drone(-18, () -> near(Minotaur.class));
		drone.least = 5.4;
		drone.gives = 0.7;
		drone.pitch = 42;
		film(name, seconds(11), player, Minotaur.class, drone, t -> {});
	}

	/** The old picture, with the two of them in it. */
	private void still() {
		quartz();
		ready(new Vec3(1.06, 200, 0.62), 153, Gear.IRON);
		spawn(TFEntities.MINOTAUR.get(), new Vec3(-0.44, 200, -2), null, bull -> {
			bull(bull);
			bull.setNoAi(true);
		});
		Vec3 at = new Vec3(0.25, 202.5, 8);
		stage.game(() -> Eye.now = Eye.look(at, new Vec3(0.6, 201.47, 0), 0, 33));
		land();
		stage.together(true);
		stage.ticks(3);
		Film film = new Film(stage, "still");
		for (int k = 0; k < 6; k++) {
			int kind = k;
			stage.game(() -> {
				var me = Minecraft.getInstance().player;
				me.snapTo(1.06, 200, 0.62, 153, -8);
				me.setOldPosAndRot();
				me.yBodyRot = me.yBodyRotO = kind < 3 ? 135 : 165;
				me.yHeadRot = me.yHeadRotO = 153;
				legs(me, 0.95f, kind % 2 == 0);
				if (near(Minotaur.class) instanceof LivingEntity bull) {
					bull.snapTo(-0.44, 200, -2, -18, 12);
					bull.setOldPosAndRot();
					bull.yBodyRot = bull.yBodyRotO = kind < 3 ? -18 : 5;
					bull.yHeadRot = bull.yHeadRotO = -24;
					legs(bull, 0.6f, kind % 2 == 1);
				}
			});
			film.still("still" + k, Eye.look(at, new Vec3(0.6, 201.47, 0), 0, 33), 1);
		}
		film.end();
	}

	/** In the middle of a step. */
	private static void legs(LivingEntity who, float much, boolean left) {
		for (int i = 0; i < 400; i++) {
			who.walkAnimation.setSpeed(much);
			who.walkAnimation.update(much, 0.4f, 1);
			double now = Math.cos(who.walkAnimation.position() * 0.6662);
			if (left ? now > 0.93 : now < -0.93) {
				break;
			}
		}
	}

	private void minoshroom(String name) {
		BlockPos home = new BlockPos(243, -22, -474);
		arrive(home);
		open(home, 20, 2, 21);
		fill(new BlockPos(228, -23, -467), new BlockPos(258, -18, -452), Blocks.AIR.defaultBlockState(), state -> true);
		lights(home, 15, 1, 5, 13);
		ready(new Vec3(243.5, -23, -470.5), 180, Gear.LEAF);
		spawn(TFEntities.MINOSHROOM.get(), new Vec3(243.5, -23, -479.5), home, boss -> boss.getAttribute(Attributes.ATTACK_KNOCKBACK).setBaseValue(1.6));
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(25);
		player.middle = new Vec3(243.5, 0, -474);
		Drone drone = new Drone(20, () -> near(Minoshroom.class));
		drone.least = 6.5;
		drone.gives = 0.6;
		drone.pitch = 40;
		film(name, seconds(9), player, Minoshroom.class, drone, t -> {});
	}

	private void naga(String name) {
		BlockPos home = new BlockPos(-248, 6, 8);
		arrive(home);
		fill(home.offset(-26, -4, -26), home.offset(26, -2, 26), Blocks.GRASS_BLOCK.defaultBlockState(), state -> state.is(Blocks.WATER));
		lights(home, 26, 1, 5, 15);
		ready(new Vec3(-247.5, 4, 14.5), 180, Gear.IRON);
		spawn(TFEntities.NAGA.get(), new Vec3(-247.5, 4, -6.5), home, boss -> {});
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(8);
		player.middle = new Vec3(-247.5, 0, 8.5);
		player.near = 2.2;
		Drone drone = new Drone(14, () -> near(Naga.class));
		drone.least = 8;
		drone.most = 19;
		drone.gives = 0.7;
		film(name, seconds(14), player, Naga.class, drone, t -> {});
	}

	private void lich(String name) {
		BlockPos home = new BlockPos(7, 91, 235);
		arrive(home);
		open(home, 13, 4, 40);
		fill(home.offset(-6, 3, -6), home.offset(6, 9, 6), Blocks.AIR.defaultBlockState(), state -> true); // the chandelier hangs in front of everything
		lights(home, 12, 3, 6, 11);
		ready(new Vec3(7.5, 90, 243.5), 180, Gear.IRON);
		spawn(TFEntities.LICH.get(), new Vec3(7.5, 91, 228.5), home, boss -> {});
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(9);
		player.middle = new Vec3(7.5, 0, 235.5);
		Drone drone = new Drone(-22, () -> near(Lich.class));
		drone.least = 6.5;
		drone.gives = 0.7;
		drone.most = 11;
		film(name, seconds(9), player, Lich.class, drone, t -> {
			Minecraft game = Minecraft.getInstance();
			game.level.getEntitiesOfClass(LichBolt.class, game.player.getBoundingBox().inflate(3.4), bolt -> bolt.getOwner() != game.player).stream().findFirst().ifPresent(bolt -> { // back to where it came from
				game.gameMode.attack(game.player, bolt);
				game.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, game.player.getMainHandItem().getAttackAnimation(), false);
			});
		});
	}

	private void knights(String name) {
		BlockPos home = new BlockPos(-484, -15, 321);
		arrive(home);
		open(home, 13, 4, 14);
		lights(home, 9, 2, 6, 12);
		ready(new Vec3(-483.5, -16, 324.5), 180, Gear.DIAMOND);
		for (int i = 0; i < 6; i++) {
			int number = i;
			double a = i * Math.PI / 3;
			spawn(TFEntities.KNIGHT_PHANTOM.get(), new Vec3(-483.5 + 5 * Math.sin(a), -15, 321.5 + 5 * Math.cos(a)), home, boss -> boss.setNumber(number));
		}
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(11);
		player.middle = new Vec3(-483.5, 0, 321.5);
		Drone drone = new Drone(26, () -> near(KnightPhantom.class));
		drone.least = 9.5;
		drone.pitch = 52;
		drone.gives = 0.5;
		drone.weight = 0.25;
		double[] turns = {0};
		film(name, seconds(10), player, KnightPhantom.class, drone, t -> {
			if (t > turns[0]) { // one after the other
				turns[0] = t + 1.1;
				player.foe = near(KnightPhantom.class);
			}
		});
	}

	private void yeti(String name) {
		BlockPos home = new BlockPos(264, 3, 264);
		arrive(home);
		open(home, 22, 8, 26);
		lights(home, 20, 5, 6, 12);
		ready(new Vec3(264.5, 1, 270.5), 180, Gear.KNIGHT);
		spawn(TFEntities.ALPHA_YETI.get(), new Vec3(264.5, 1, 256.5), home, boss -> {});
		Player player = new Player(13);
		player.middle = new Vec3(264.5, 0, 264.5);
		player.near = 2.0;
		Drone drone = new Drone(-20, () -> near(AlphaYeti.class));
		drone.least = 7.5;
		drone.gives = 0.7;
		film(name, seconds(10), player, AlphaYeti.class, drone, t -> {});
	}

	private void queen(String name) {
		BlockPos home = new BlockPos(575, 144, 256);
		arrive(home);
		open(home, 12, 1, 24);
		lights(home, 6, 1, 3, 15);
		lights(home, 6, 5, 3, 15);
		fill(home.offset(-3, -4, -3), home.offset(3, 4, 3), Blocks.AIR.defaultBlockState(), state -> state.getBlock() instanceof net.minecraft.world.level.block.BaseEntityBlock); // her spawner
		ready(new Vec3(575.5, 142, 261.5), 180, Gear.YETI);
		spawn(TFEntities.SNOW_QUEEN.get(), new Vec3(575.5, 143, 251.5), home, boss -> boss.setCurrentPhase(SnowQueen.Phase.BEAM));
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(15);
		player.middle = new Vec3(575.5, 0, 256.5);
		player.shield = true;
		Drone drone = new Drone(24, () -> near(SnowQueen.class));
		drone.least = 7.5;
		drone.gives = 0.6;
		drone.most = 13;
		film(name, seconds(9), player, SnowQueen.class, drone, t -> {});
	}

	private void ghast(String name) {
		BlockPos home = new BlockPos(-720, 216, 272);
		arrive(home);
		lights(home.offset(-25, 0, 0), 12, 6, 6, 15);
		// a flat roof: he would fall through the first hole, and be hidden behind the battlements
		fill(home.offset(-9, -4, -12), home.offset(24, -4, 12), twilightforest.init.TFBlocks.TOWERWOOD.get().defaultBlockState(), state -> !state.isSolidRender());
		fill(home.offset(-9, -3, -12), home.offset(24, 9, 12), Blocks.AIR.defaultBlockState(), state -> !state.isAir());
		lights(home, 12, 2, 5, 12);
		stage.say("gamerule mob_griefing false");
		ready(new Vec3(-713.5, 213, 268.5), 90, Gear.KNIGHT);
		spawn(TFEntities.UR_GHAST.get(), new Vec3(-744.5, 218, 272.5), home, boss -> {});
		Player player = new Player(17);
		player.roams = true;
		player.bats = twilightforest.entity.projectile.UrGhastFireball.class;
		player.middle = new Vec3(-711, 0, 272);
		Drone drone = new Drone(-7, () -> near(UrGhast.class));
		drone.least = 9;
		drone.weight = 0.3;
		drone.gives = 0.5;
		drone.most = 30;
		drone.pitch = 24;
		drone.lens = 60;
		drone.up = 2;
		film(name, seconds(8), player, UrGhast.class, drone, t -> {
			stage.server(me -> { // or one does not see him any more
				me.clearFire();
				for (BlockPos p : BlockPos.betweenClosed(me.blockPosition().offset(-6, -3, -6), me.blockPosition().offset(6, 4, 6))) {
					if (me.level().getBlockState(p).is(Blocks.FIRE)) {
						me.level().setBlock(p, Blocks.AIR.defaultBlockState(), 2);
					}
				}
				return null;
			});
			each(UrGhast.class, boss -> { // it does not stay as far away as it would like to
				int tick = (int) Math.round(t * 20);
				boss.setCharging(true);
				if (tick % 11 == 4 && boss.getTarget() != null) {
					new twilightforest.entity.ai.goal.UrGhastAttackGoal(boss).spitFireball();
				}
				Vec3 him = Vec3.atLowerCornerOf(home).add(-23, -3, 0);
				Vec3 way = him.add(2 * Math.sin(t * 1.3), 1.5 * Math.sin(t * 1.7), 4 * Math.sin(t)).subtract(boss.position()).scale(0.12);
				boss.setDeltaMovement(way.length() > 0.7 ? way.scale(0.7 / way.length()) : way);
			});
		});
		stage.say("gamerule mob_griefing true");
	}

	/** Lets a head of the hydra begin to breathe fire; the mod keeps the names of what a head does to itself. */
	private static void burn(Hydra hydra, int head) {
		try {
			Class<?> state = Class.forName("twilightforest.entity.boss.HydraHeadContainer$State");
			Object flame = java.util.Arrays.stream(state.getEnumConstants()).filter(e -> e.toString().equals("FLAME_BEGINNING")).findFirst().orElseThrow();
			var next = hydra.hc[head].getClass().getDeclaredMethod("setNextState", state);
			next.setAccessible(true);
			next.invoke(hydra.hc[head], flame);
			var end = hydra.hc[head].getClass().getDeclaredMethod("endCurrentAction");
			end.setAccessible(true);
			end.invoke(hydra.hc[head]);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private void hydra(String name) {
		BlockPos home = new BlockPos(497, 3, -463);
		arrive(home);
		open(home, 30, 7, 34);
		lights(home, 28, 4, 4, 15);
		ready(new Vec3(507.5, 1, -447.5), 150, Gear.FIERY);
		spawn(TFEntities.HYDRA.get(), new Vec3(497.5, 1, -465.5), home, boss -> {});
		stage.say("effect give @s minecraft:night_vision infinite 0 true");
		Player player = new Player(19);
		player.middle = new Vec3(503, 0, -446);
		player.roams = true;
		Drone drone = new Drone(20, () -> near(Hydra.class));
		drone.least = 9;
		drone.gives = 0.62;
		drone.most = 32;
		drone.pitch = 36;
		drone.weight = 0.38;
		boolean[] angry = {false};
		film(name, seconds(9), player, Hydra.class, drone, t -> {
			if (t > 0.6 && !angry[0]) { // all three heads at once
				angry[0] = true;
				each(Hydra.class, boss -> {
					for (int i = 0; i < 3; i++) {
						burn(boss, i);
					}
				});
			}
		});
	}

	/** look:x_y_z_high : the place from above, without what is higher than that. */
	private void look(String where) {
		int[] n = java.util.Arrays.stream(where.split("_")).mapToInt(Integer::parseInt).toArray();
		go(new Vec3(n[0] + 0.5, n[1] + 1, n[2] + 0.5));
		open(new BlockPos(n[0], n[1], n[2]), 22, n[3], 40);
		land();
		Film film = new Film(stage, "look");
		Vec3 at = new Vec3(n[0] + 0.5, n[1], n[2] + 0.5);
		film.still(where, Eye.look(at.add(0, 34, 16), at, 0, 80), 0);
		film.end();
	}

	/** The ground plan around a place: walls, air, and the first letter of everything else. */
	private void map(String where) {
		int[] n = java.util.Arrays.stream(where.split("_")).mapToInt(Integer::parseInt).toArray();
		BlockPos at = new BlockPos(n[0], n[1], n[2]);
		go(Vec3.atCenterOf(at));
		land();
		stage.server(player -> {
			for (int z = -60; z <= 60; z++) {
				StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "[fight] map %5d ", at.getZ() + z));
				for (int x = -60; x <= 60; x++) {
					var state = player.level().getBlockState(at.offset(x, 0, z));
					String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
					row.append(state.isAir() ? '.' : name.contains("mazestone") ? '#' : name.contains("deepslate") || name.contains("stone") && state.isSolidRender() ? '%' : name.charAt(0));
				}
				System.out.println(row);
			}
			return null;
		});
	}

	/** How high and how wide it is there. */
	private void probe(String where) {
		int[] n = java.util.Arrays.stream(where.split("_")).mapToInt(Integer::parseInt).toArray();
		BlockPos at = new BlockPos(n[0], n[1], n[2]);
		go(Vec3.atCenterOf(at));
		stage.server(player -> {
			var level = player.level();
			StringBuilder text = new StringBuilder("[fight] probe " + where + "\n");
			for (int[] off : new int[][] {{0, 0}, {5, 0}, {-5, 0}, {0, 5}, {0, -5}, {9, 9}, {-9, -9}}) {
				text.append("[fight]   column ").append(off[0]).append(' ').append(off[1]).append(": ");
				String last = "";
				for (int y = -8; y < 32; y++) {
					var state = level.getBlockState(at.offset(off[0], y, off[1]));
					String name = state.isAir() ? "-" : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
					if (!name.equals(last)) {
						text.append(y).append('=').append(name).append(' ');
						last = name;
					}
				}
				text.append('\n');
			}
			for (int y : new int[] {0, 2}) {
				text.append("[fight]   free at ").append(y).append(": ");
				for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) {
					int far = 1;
					while (far < 60 && !level.getBlockState(at.offset(way.getStepX() * far, y, way.getStepZ() * far)).isSolidRender()) {
						far++;
					}
					text.append(way).append(' ').append(far).append("  ");
				}
				text.append('\n');
			}
			System.out.print(text);
			return null;
		});
	}

	/** Takes away what is above: high blocks over the ground and up from there. */
	void open(BlockPos at, int wide, int from, int to) {
		stage.server(player -> {
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-wide, from, -wide), at.offset(wide, to, wide))) {
				if (!player.level().getBlockState(pos).isAir()) {
					player.level().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
				}
			}
			return null;
		});
	}

	void go(Vec3 at) {
		stage.say("gamemode spectator");
		stage.say("gamerule spawn_mobs false");
		stage.say("gamerule advance_time false");
		stage.say("gamerule advance_weather false");
		stage.say("gamerule twilightforest:twilightforest_enforced_progression false");
		stage.say(String.format(java.util.Locale.ROOT, "execute in twilightforest:twilight_forest run tp @s %.2f %.2f %.2f", at.x, at.y, at.z));
		land();
	}

	/** Until the land round the player is there. */
	void land() {
		int still = 0;
		for (int i = 0; i < 600 && still < 12; i++) {
			stage.tick();
			Stage.nap(10);
			still = i > 25 && stage.game(() -> Minecraft.getInstance().levelRenderer.hasRenderedAllSections() && Minecraft.getInstance().gui.screen() == null) ? still + 1 : 0;
		}
	}
}
