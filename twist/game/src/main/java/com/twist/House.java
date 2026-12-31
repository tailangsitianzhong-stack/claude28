package com.twist;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Steve's house, all through the eyes of his friend: by day he looks in at the window and sees how a machine dresses Steve; by night he comes back.
 *
 * <p>Places are told as seen from before the house: x to the right, z towards us; turned into the world by {@link #at}. The plate is at {@link #PX}, {@link #PZ}.
 */
final class House extends Scene {
	private static final int X = -524, Y = 64, Z = -206;
	private static final int PX = 1, PZ = -4;
	private static final UUID DOLL = UUID.fromString("00000000-0000-4000-8000-0000000f0075");
	private static final String PUMPKIN = "carved_pumpkin[enchantments={\"minecraft:binding_curse\":1}]";
	private static final double WIDE = 70;

	private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
	/** He whose eyes we have, and Steve. */
	private Human me, he;
	private double heX, heZ, heGoesX, heGoesZ;
	private boolean heIs;
	private double before = -1;

	House(Stage stage, Takes takes) {
		super(stage, takes);
	}

	void run(String name) {
		Skins.friend = stage.game(() -> Minecraft.getInstance().player.getUUID());
		boolean night = name.equals("h_robs") || name.equals("h_night");
		build(night);
		film = new Film(stage, name);
		switch (name) {
			case "h_sees" -> sees();
			case "h_robs" -> robs();
			case "h_day", "h_night" -> looks(night);
			default -> throw new IllegalArgumentException(name);
		}
		stage.game(Scene::rests);
		film.end();
		stage.game(() -> {
			Skins.look = Float.NaN;
			Eye.zoom = Double.NaN;
			Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		takes.hud(false);
	}

	// ---- the place

	private static BlockPos block(int x, int y, int z) {
		return new BlockPos(X + z, Y + y, Z - x);
	}

	private static Vec3 at(double x, double y, double z) {
		return new Vec3(X + 0.5 + z, Y + y, Z + 0.5 - x);
	}

	private static double[] way(double x, double z) {
		Vec3 p = at(x, 0, z);
		return new double[] {p.x, p.z};
	}

	private static double turn(double yaw) {
		return yaw - 90;
	}

	private void put(int x, int y, int z, BlockState state) {
		plan.put(block(x, y, z), state.rotate(Rotation.COUNTERCLOCKWISE_90));
	}

	private void put(int x, int y, int z, Block what) {
		put(x, y, z, what.defaultBlockState());
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block what) {
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					put(x, y, z, what);
				}
			}
		}
	}

	private static BlockState stairs(Block what, Direction up) {
		return what.defaultBlockState().setValue(StairBlock.FACING, up);
	}

	private void dust(int... at) {
		for (int i = 0; i < at.length; i += 3) {
			put(at[i], at[i + 1], at[i + 2], Blocks.REDSTONE_WIRE);
		}
	}

	private void dispenser(int x, int y, int z, Direction to) {
		put(x, y, z, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, to));
	}

	private void plan() {
		plan.clear();
		// ground, floors and walls
		fill(-5, -1, -9, 4, -1, 1, Blocks.OAK_PLANKS);
		fill(-4, -1, -4, 3, -1, 0, Blocks.SPRUCE_PLANKS);
		fill(-5, 0, -9, 4, 0, 1, Blocks.COBBLESTONE);
		fill(-5, 1, -9, 4, 6, 1, Blocks.OAK_PLANKS);
		fill(-4, 0, -4, 3, 2, 0, Blocks.AIR);
		fill(-4, 4, -8, 3, 6, 0, Blocks.AIR);
		fill(-4, 0, -5, 3, 0, -5, Blocks.OAK_PLANKS); // inside it is wood down to the floor
		for (int y = 0; y <= 6; y++) {
			for (int[] c : new int[][] {{-5, 1}, {4, 1}, {-5, -9}, {4, -9}}) {
				put(c[0], y, c[1], Blocks.SPRUCE_LOG);
			}
		}
		for (int x = -4; x <= 3; x++) {
			put(x, 3, 1, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
		}
		// roof, its gable towards us
		for (int i = 0; i <= 5; i++) {
			for (int z = -10; z <= 2; z++) {
				put(-6 + i, 6 + i, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST));
				put(5 - i, 6 + i, z, stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST));
			}
			if (i > 0) {
				for (int x = -6 + i + 1; x <= 5 - i - 1; x++) {
					put(x, 6 + i, 1, Blocks.OAK_PLANKS);
					put(x, 6 + i, -9, Blocks.OAK_PLANKS);
				}
			}
		}
		put(-1, 8, 1, Blocks.GLASS_PANE);
		put(0, 8, 1, Blocks.GLASS_PANE);
		// windows and door
		fill(0, 0, 1, 2, 2, 1, Blocks.GLASS_PANE);
		for (int y = 1; y <= 2; y++) {
			put(-1, y + 3, 1, Blocks.GLASS_PANE);
			put(0, y + 3, 1, Blocks.GLASS_PANE);
		}
		BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
		put(-2, 0, 1, door);
		put(-2, 1, 1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		// up to bed
		for (int i = 0; i < 4; i++) {
			for (int x = -4; x <= -3; x++) {
				if (i > 0) {
					fill(x, 0, -3 + i, x, i - 1, -3 + i, Blocks.OAK_PLANKS);
				}
				put(x, i, -3 + i, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
				if (i < 3) {
					put(x, 3, -3 + i, Blocks.AIR);
				}
			}
			put(-2, 4, -3 + i, i < 3 ? Blocks.SPRUCE_FENCE : Blocks.AIR);
		}
		BlockState bed = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
		put(-1, 4, 0, bed.setValue(BedBlock.PART, BedPart.FOOT));
		put(0, 4, 0, bed.setValue(BedBlock.PART, BedPart.HEAD));
		put(1, 4, 0, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
		put(1, 5, 0, Blocks.LANTERN);
		put(-1, 6, -2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		put(0, 6, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		fill(-4, 7, -3, 3, 7, 0, Blocks.OAK_PLANKS);
		fill(-1, 4, -3, 3, 6, -3, Blocks.BIRCH_PLANKS); // so that one sees who lies before it
		fill(3, 4, -2, 3, 5, -1, Blocks.BOOKSHELF);
		// what stands below
		put(3, 0, 0, Blocks.CRAFTING_TABLE);
		put(3, 0, -1, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.WEST));
		put(3, 0, -2, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST));
		put(3, 1, 0, Blocks.POTTED_DANDELION);
		put(-4, 0, -4, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
		put(-4, 1, -4, Blocks.LANTERN);
		put(3, 0, -4, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
		put(3, 1, -4, Blocks.LANTERN);
		fill(-2, 0, -5, -2, 1, -5, Blocks.BOOKSHELF);
		fill(3, 0, -5, 3, 1, -5, Blocks.BOOKSHELF);
		// the machine: dispensers left, right, behind and above whoever stands on the plate
		put(PX, 0, PZ, Blocks.BIRCH_PRESSURE_PLATE);
		dispenser(PX - 1, 0, PZ, Direction.EAST);
		dispenser(PX + 1, 0, PZ, Direction.WEST);
		dispenser(PX, 1, PZ - 1, Direction.SOUTH);
		dispenser(PX, 2, PZ, Direction.DOWN);
		// the plate sets off the two beside it by itself; its power goes down through the floor and up behind the wall to the others
		fill(PX - 1, 0, -8, 3, 2, -6, Blocks.AIR);
		fill(PX - 1, -2, -8, 4, -2, -5, Blocks.STONE);
		dust(PX, -1, -5, PX, -1, -6, PX + 1, -1, -6, 3, 0, -6, 3, 1, -7, 2, 1, -7, 1, 1, -7, 1, 1, -6, 1, 2, -5);
		fill(1, 0, -7, 3, 0, -7, Blocks.STONE);
		put(1, 0, -6, Blocks.STONE);
		// before the house
		for (int z = 2; z <= 14; z++) {
			put(-2 + (z > 6 ? 1 : 0) + (z > 10 ? 1 : 0), -1, z, Blocks.GRAVEL);
			if (z > 3) {
				put(-1 + (z > 6 ? 1 : 0) + (z > 10 ? 1 : 0), -1, z, Blocks.GRAVEL);
			}
		}
		for (int[] f : new int[][] {{-4, 2}, {-5, 3}, {3, 2}, {4, 3}, {5, 5}, {-6, 6}, {4, 8}, {-4, 9}, {6, 10}, {3, 12}}) {
			put(f[0], 0, f[1], f[0] % 2 == 0 ? Blocks.OXEYE_DAISY : Blocks.POPPY);
		}
		for (int[] f : new int[][] {{-7, 4}, {5, 7}, {2, 10}, {-5, 11}, {7, 3}, {-8, 8}, {-3, 6}, {8, 12}}) {
			put(f[0], 0, f[1], Blocks.SHORT_GRASS);
		}
	}

	private void build(boolean night) {
		stage.say("gamemode creative");
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X + 9, Y, Z));
		stage.say("time set " + (night ? "15000" : "5200"));
		stage.say("weather clear");
		for (String rule : List.of("spawn_mobs", "advance_time", "show_advancement_messages", "advance_weather", "block_drops", "entity_drops")) {
			stage.say("gamerule minecraft:" + rule + " false");
		}
		stage.say("effect clear @s");
		stage.say("clear @s");
		takes.hud(false);
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			game.getWindow().setGuiScale(Twist.number("TWIST_GUI", 6));
			game.options.gamma().set(1.0);
			game.options.particles().set(ParticleStatus.MINIMAL);
			game.player.getInventory().setSelectedSlot(8);
			Eye.now = Eye.look(at(0, 2, 12), at(0, 3, 0), 0, 70);
		});
		takes.land();
		plan();
		stage.server(player -> {
			ServerLevel level = player.level();
			level.getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(160), e -> e != player).forEach(Entity::discard);
			int quiet = 2 | 16;
			for (int x = -13; x <= 13; x++) {
				for (int z = -13; z <= 16; z++) {
					for (int y = 16; y >= 0; y--) {
						level.setBlock(block(x, y, z), Blocks.AIR.defaultBlockState(), quiet);
					}
					level.setBlock(block(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), quiet);
					level.setBlock(block(x, -2, z), Blocks.DIRT.defaultBlockState(), quiet);
				}
			}
			// first what carries, then what lies on it; and then everything looks at its neighbours
			for (boolean solid : new boolean[] {true, false}) {
				plan.forEach((pos, state) -> {
					if (state.isSolidRender() == solid) {
						level.setBlock(pos, state, quiet);
					}
				});
			}
			for (int i = 0; i < 2; i++) {
				plan.keySet().forEach(pos -> level.setBlock(pos, Block.updateFromNeighbourShapes(level.getBlockState(pos), level, pos), 3));
				plan.keySet().forEach(pos -> level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock()));
			}
			return null;
		});
		stage.ticks(40);
		stage.server(player -> {
			player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(60)).forEach(Entity::discard);
			return null;
		});
		stage.say("clear @s");
		if (night) {
			holds(PX, 2, PZ, PUMPKIN);
		} else {
			holds(PX - 1, 0, PZ, "diamond_boots");
			holds(PX + 1, 0, PZ, "diamond_leggings");
			holds(PX, 1, PZ - 1, "diamond_chestplate");
			holds(PX, 2, PZ, "diamond_helmet");
		}
		stage.say("gamemode survival");
		stage.ticks(20);
		stage.server(player -> {
			player.setHealth(20);
			player.getFoodData().setFoodLevel(20);
			return null;
		});
		takes.land();
	}

	private void holds(int x, int y, int z, String what) {
		BlockPos pos = block(x, y, z);
		stage.say("item replace block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " container.0 with minecraft:" + what);
	}

	/** The house from all sides. */
	private void looks(boolean night) {
		double[][] from = night
				? new double[][] {{-1.2, 1.62, 8, -0.5, 4.6, 0, 70}, {-1.2, 1.62, 8, -0.5, 4.7, 0, 24}, {-2, 1.62, 0.4, 1, 1, -4, 70}, {1, 1.62, -4, -3, 2.4, -2.6, 70}, {-0.5, 1.62, -2, 1, 0.3, -4, 70}}
				: new double[][] {{0.3, 1.62, 9, 0, 3, 0, 70}, {1.35, 1.62, 2.75, 1, 1, -4, 70}, {1.35, 1.62, 2.75, 1, 1, -4, 38}, {-2, 1.62, 0.4, 1, 1, -4, 70}, {2.5, 1.62, -0.5, -3, 1.5, -2, 70}, {2, 6, -12.5, 2, 1, -6, 70}};
		if (night) {
			sleeps();
			stage.ticks(10);
		}
		int k = 0;
		for (double[] f : from) {
			if (night && k == 3) {
				appears();
				stage.ticks(5);
			}
			film.still("look" + k++, Eye.look(at(f[0], f[1], f[2]), at(f[3], f[4], f[5]), 0, f[6]), 0);
		}
	}

	// ---- who is there

	private static final double SX = -3, SZ = -2.75, SY = 1;

	private void doll(double x, double y, double z, double yaw, String more) {
		Vec3 to = at(x, y, z);
		stage.say(String.format(Locale.ROOT, "summon minecraft:mannequin %.3f %.3f %.3f {UUID:[I;0,16384,-2147483648,983157],hide_description:1b,NoGravity:1b,Rotation:[%.1ff,0f]%s}", to.x, to.y, to.z, turn(yaw), more));
	}

	private void sleeps() {
		BlockPos bed = block(0, 4, 0);
		doll(0, 4.6, 0, 0, String.format(Locale.ROOT, ",pose:\"sleeping\",sleeping_pos:[I;%d,%d,%d]", bed.getX(), bed.getY(), bed.getZ()));
	}

	/** While one looks the other way. */
	private static void appears(ServerLevel level) {
		Entity old = level.getEntity(DOLL);
		if (old == null) {
			return;
		}
		if (old instanceof net.minecraft.world.entity.LivingEntity him) {
			him.clearSleepingPos();
			him.setPose(net.minecraft.world.entity.Pose.STANDING);
		}
		Vec3 to = at(SX, SY, SZ);
		Vec3 way = at(PX, 0, PZ).subtract(to);
		float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
		old.snapTo(to.x, to.y, to.z, yaw, 6);
		old.setYHeadRot(yaw);
		old.setYBodyRot(yaw + 14);
	}

	private void appears() {
		stage.server(player -> {
			appears(player.level());
			return null;
		});
	}

	private static double yawTo(Vec3 from, Vec3 to) {
		return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
	}

	private static double pitchTo(Vec3 from, Vec3 to) {
		return -Math.toDegrees(Math.atan2(to.y - from.y, Math.hypot(to.x - from.x, to.z - from.z)));
	}

	private static Vec3 eyes() {
		return Minecraft.getInstance().player.getEyePosition();
	}

	private void sees(Vec3 what) {
		me.look(yawTo(eyes(), what), pitchTo(eyes(), what));
	}

	/** Stands there and looks at it, and we are behind his eyes. */
	private void stand(double x, double z, Vec3 sees, long seed) {
		Vec3 to = at(x, 0, z);
		Vec3 eye = to.add(0, 1.62, 0);
		double yaw = yawTo(eye, sees), pitch = pitchTo(eye, sees);
		stage.say(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.1f %.1f", to.x, to.y, to.z, yaw, pitch));
		stage.ticks(4);
		me = new Human(seed, yaw, pitch);
		film.mouse = this::hand;
		film.camera = null;
		stage.game(() -> {
			hand(0);
			Eye.now = null;
			Eye.zoom = WIDE;
			Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
		});
		takes.hud(true);
		stage.ticks(5);
		takes.land();
	}

	/** Seconds to how much he sees from top to bottom. */
	private DoubleUnaryOperator zoom = t -> WIDE;
	/** Instead of the mouse, for the end. */
	private java.util.function.DoubleFunction<double[]> aim;

	private void hand(double t) {
		LocalPlayer who = Minecraft.getInstance().player;
		Eye.zoom = zoom.applyAsDouble(t);
		double[] to = aim != null ? aim.apply(t) : me.at(t);
		who.setYRot((float) to[0]);
		who.setXRot((float) to[1]);
		who.yRotO = who.getYRot();
		who.xRotO = who.getXRot();
		who.yHeadRot = who.yHeadRotO = who.getYRot();
	}

	private void feet() {
		LocalPlayer who = Minecraft.getInstance().player;
		me.keys(who.getX(), who.getZ(), who.getYRot(), Math.hypot(who.getX() - who.xo, who.getZ() - who.zo));
		Options keys = Minecraft.getInstance().options;
		keys.keyUp.setDown(me.forward);
		keys.keyLeft.setDown(me.strafe < 0);
		keys.keyRight.setDown(me.strafe > 0);
	}

	/** Steve is played as well: the same mouse and keys, and he slides as the game lets one slide. */
	private void he(double t) {
		double[] looks = he.at(t);
		he.keys(heX, heZ, looks[0], Math.hypot(heGoesX, heGoesZ));
		double ahead = he.forward ? 1 : 0, aside = he.strafe;
		double l = Math.hypot(ahead, aside);
		if (l > 0) {
			double a = Math.toRadians(looks[0]);
			double push = 0.098 / Math.max(l, 1);
			heGoesX += (-Math.sin(a) * ahead - Math.cos(a) * aside) * push;
			heGoesZ += (Math.cos(a) * ahead - Math.sin(a) * aside) * push;
		}
		heX += heGoesX;
		heZ += heGoesZ;
		heGoesX *= 0.546;
		heGoesZ *= 0.546;
		double x = heX, z = heZ;
		soon(player -> {
			Entity doll = player.level().getEntity(DOLL);
			if (doll != null) {
				doll.snapTo(x, Y, z, (float) looks[0], (float) looks[1]);
				doll.setYHeadRot((float) looks[0]);
			}
		});
	}

	private void heSees(Vec3 what) {
		Vec3 eye = new Vec3(heX, Y + 1.62, heZ);
		he.look(yawTo(eye, what), pitchTo(eye, what));
	}

	// ---- the story

	/** By day, at the window. */
	private void sees() {
		doll(-1.7, 0, -0.9, 150, "");
		double[] from = way(-1.7, -0.9);
		heX = from[0];
		heZ = from[1];
		he = new Human(5, turn(150), 10);
		stand(0.2, 8.4, at(-0.4, 3.0, 1), 11);
		zoom = t -> WIDE - 28 * ease(t, 1.75, 0.35);
		me.go(way(0.2, 8.4), way(0.7, 5.5), way(1.05, 2.6));
		roll(5.6, t -> {
			if (t < 0.55) {
				sees(at(-0.2, 2.9, 1));
			} else if (t < 1.35) {
				sees(at(1.0, 1.5, 1));
			} else {
				me.closely = t > 1.7;
				sees(at(PX + 0.3, t < 3.1 ? 0.55 : 0.75, PZ));
			}
			feet();
			// Steve wants to go out
			if (at(t, 1.55)) {
				he.go(way(-1.7, -0.9), way(-0.2, -2.0), way(PX, PZ + 0.02));
			}
			if (t < 1.4) {
				heSees(at(-3.5, 0.4, -4));
			} else if (t < 2.15) {
				heSees(at(PX, 0.4, PZ));
			} else if (t < 3.45) {
				heSees(at(PX, 1.3, PZ - 1.6));
			} else if (t < 4.05) { // what he has on
				heSees(new Vec3(heX + 0.55, Y + 0.7, heZ - 0.15));
			} else if (t < 4.75) {
				heSees(at(2.4, 1.5, 0));
			} else {
				heSees(at(1.2, 1.6, 2.2));
			}
			he(t);
		});
	}

	/** Seconds since the pumpkin came. */
	private double capped = Double.NaN;
	private double[] left;

	/** By night. */
	private void robs() {
		sleeps();
		stand(-1.5, 7.9, at(-0.8, 3.6, 0), 23);
		BlockPos door = block(-2, 0, 1);
		zoom = t -> WIDE - 49 * (ease(t, 0.3, 0.3) - ease(t, 1.6, 0.28));
		boolean[] did = new boolean[4];
		capped = Double.NaN;
		double[] stands = {Double.NaN};
		stage.game(() -> Skins.look = -1);
		roll(11.6, t -> {
			LocalPlayer who = Minecraft.getInstance().player;
			double z = who.getX() - X - 0.5;
			me.closely = t > 0.4 && t < 1.7;
			if (t < 1.7) {
				sees(at(0.12, 4.9, 0.2));
			} else if (Double.isNaN(capped)) {
				if (!did[0]) {
					did[0] = true;
					me.go(way(-1.5, 7.9), way(-1.9, 4), way(-2, 1.4), way(-1.9, -0.4), way(-0.6, -2.3), way(0.35, -3.1));
				}
				if (z > 2.9) {
					sees(at(-2, 1.25, 1));
				} else if (z > 0.7) {
					sees(at(-1.4, 1.2, -4));
				} else if (z > -1.6) {
					sees(at(PX, 0.9, PZ));
				} else if (!did[2] || t < stands[0] + 0.25) {
					sees(at(PX, 0.1, PZ + 0.2)); // there is the plate
				} else {
					sees(at(PX, 1.45, PZ - 1.5));
				}
				if (z < 2.95 && !did[1]) {
					did[1] = true;
					Minecraft.getInstance().gameMode.useItemOn(who, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(door), Direction.EAST, door, false));
					swing();
					film.note("opens");
				}
				if (did[0] && me.left() <= 0.01 && !did[2]) {
					did[2] = true;
					stands[0] = t;
				}
				if (did[2] && !did[3] && t > stands[0] + 0.4) {
					did[3] = true;
					film.note("steps");
					me.go(way(0.35, -3.1), way(PX, PZ + 0.05));
				}
				if (!who.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
					capped = t;
					film.note("capped");
					soon(player -> appears(player.level()));
				}
			} else if (t > capped + 0.85) {
				double[] to = aimed(WIDE);
				if (t < capped + 1.6) {
					me.look(to[0], to[1]);
				} else if (aim == null) {
					left = me.at(t);
					double from = t;
					film.note("stares");
					zoom = s -> WIDE * Math.pow(17.5 / WIDE, ease(s, from, 2.6));
					aim = s -> {
						double[] now = aimed(zoom.applyAsDouble(s));
						double p = ease(s, from, 0.9);
						return new double[] {left[0] + (now[0] - left[0]) * p, left[1] + (now[1] - left[1]) * p};
					};
				}
				Skins.look = (float) (-1 + ease(t, capped + 4.3, 0.12));
			}
			feet();
		});
		aim = null;
		zoom = t -> WIDE;
	}

	/** Where he has to look so that Steve's face is in a hole of the pumpkin, or an eye in each. */
	private static double[] aimed(double lens) {
		double p = Math.clamp((WIDE - lens) / (WIDE - 17.5), 0, 1);
		double across = 0.70 - 0.20 * p * p, down = 0.31;
		double half = Math.tan(Math.toRadians(lens / 2));
		Vec3 face = at(SX, SY + 1.62, SZ);
		return new double[] {yawTo(eyes(), face) - Math.toDegrees(Math.atan((across - 0.5) * 2 * half * 9 / 16)), pitchTo(eyes(), face) + Math.toDegrees(Math.atan((0.5 - down) * 2 * half))};
	}
}
