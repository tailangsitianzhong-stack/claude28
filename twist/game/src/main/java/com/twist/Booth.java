package com.twist;

import com.twist.mixin.MouseMixin;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A machine that dresses whoever steps on its plate. A lever behind it changes what it gives: diamonds, or a pumpkin that never comes off.
 *
 * <p>Places are told as seen from before the machine: x to the right, z towards us, who is dressed stands at 0, 0; turned into the world by {@link #at}.
 */
final class Booth extends Scene {
	private static final int X = -524, Y = 64, Z = -206;
	/** The friend's tree, and where he looks out from behind it. */
	private static final double TREE_X = 4, TREE_Z = -3, PEEP_X = 3.35, PEEP_Z = -4.15;
	/** So he stands on the plate and before the dispensers. */
	private static final double IN = 0.42;
	private static final UUID DOLL = UUID.fromString("00000000-0000-4000-8000-0000000f0075");
	private static final List<String> FRIENDS = List.of("b_peeps", "b_tries", "b_blind", "b_stumbles", "b_stuck", "b_head");
	private static final String PUMPKIN = "carved_pumpkin[enchantments={\"minecraft:binding_curse\":1}]";

	private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
	/** Which part of the way he walks. */
	private int leg;
	private boolean done;

	Booth(Stage stage, Takes takes) {
		super(stage, takes);
	}

	void run(String name) {
		boolean friend = FRIENDS.contains(name);
		UUID me = stage.game(() -> Minecraft.getInstance().player.getUUID());
		Skins.friend = friend ? me : DOLL;
		build(friend && !name.equals("b_peeps") || List.of("b_leaves", "b_you", "b_ours", "b_test").contains(name));
		film = new Film(stage, name);
		film.mouse = this::mouse;
		done = false;
		switch (name) {
			case "b_dress" -> dress((t, part) -> wide(t));
			case "b_near" -> dress((t, part) -> near(t));
			case "b_peeps" -> peeps();
			case "b_tries" -> tries(true);
			case "b_blind" -> tries(false);
			case "b_stumbles" -> stumbles();
			case "b_stuck" -> stuck();
			case "b_knows" -> knows();
			case "b_lever" -> lever();
			case "b_leaves" -> leaves();
			case "b_head" -> head();
			case "b_you" -> you();
			case "b_looks" -> looks();
			case "b_ours" -> ours();
			case "b_test" -> test();
			default -> throw new IllegalArgumentException(name);
		}
		stage.game(Scene::rests);
		film.end();
		stage.game(() -> {
			Skins.look = Float.NaN;
			body = Float.NaN;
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

	/** Zero looks at us. */
	private static double turn(double yaw) {
		return yaw - 90;
	}

	private static double toX(Vec3 at) {
		return Z + 0.5 - at.z;
	}

	private static double toZ(Vec3 at) {
		return at.x - X - 0.5;
	}

	private static Eye eye(double x, double y, double z, double toX, double toY, double toZ, double roll, double lens) {
		return Eye.look(at(x, y, z), at(toX, toY, toZ), roll, lens);
	}

	private void put(int x, int y, int z, BlockState state) {
		plan.put(block(x, y, z), state.rotate(Rotation.COUNTERCLOCKWISE_90));
	}

	private void wall(int... at) {
		for (int i = 0; i < at.length; i += 3) {
			put(at[i], at[i + 1], at[i + 2], Blocks.POLISHED_DEEPSLATE.defaultBlockState());
		}
	}

	private void dust(int... at) {
		for (int i = 0; i < at.length; i += 3) {
			put(at[i], at[i + 1], at[i + 2], Blocks.REDSTONE_WIRE.defaultBlockState());
		}
	}

	/** Hands on what comes from behind it to the side that flows names. */
	private void repeater(int x, int y, int z, Direction flows, int delay) {
		put(x, y, z, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, flows.getOpposite()).setValue(RepeaterBlock.DELAY, delay));
	}

	private void dispenser(int x, int y, int z, Direction to) {
		put(x, y, z, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, to));
	}

	/** Glows as long as the block behind it is without power, and never makes the block before it hand the power on. */
	private void torch(int x, int y, int z, Direction to) {
		put(x, y, z, Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, to));
	}

	private void machine(boolean thrown) {
		plan.clear();
		// what one sees: a booth with a dispenser for each piece, and one overhead
		dispenser(-1, 0, 0, Direction.EAST);
		dispenser(-1, 1, 0, Direction.EAST);
		dispenser(1, 0, 0, Direction.WEST);
		dispenser(1, 1, 0, Direction.WEST);
		dispenser(0, 2, 0, Direction.DOWN);
		wall(-1, 2, 0, 1, 2, 0, 0, 1, -1);
		// under the floor from the plate to the back; the plate stands one step before the dispensers, or it would set them off itself
		put(0, 0, 1, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
		for (int z = 1; z >= -4; z--) {
			wall(0, -3, z);
			dust(0, -2, z);
			if (z < 0) {
				wall(0, 0, z);
			}
		}
		put(0, -1, -4, Blocks.AIR.defaultBlockState());
		wall(0, -2, -5);
		dust(0, -1, -5);
		dust(0, 0, -6);
		// the lever holds one of two repeaters: diamonds to the left, the pumpkin to the right
		repeater(-1, 0, -6, Direction.WEST, 1);
		repeater(1, 0, -6, Direction.EAST, 1);
		repeater(-1, 0, -7, Direction.SOUTH, 1);
		repeater(1, 0, -7, Direction.SOUTH, 1);
		put(0, 0, -8, Blocks.AIR.defaultBlockState());
		wall(0, -2, -8, 1, -1, -8);
		dust(0, -1, -8);
		put(1, 0, -8, Blocks.REDSTONE_TORCH.defaultBlockState());
		// a dispenser hands power on to the one above it: so those below are set off by torches, and those above, later, by repeaters
		// boots
		dust(-2, 0, -6, -3, 0, -6, -3, 0, -5);
		wall(-3, 0, -4, -3, 1, -5);
		torch(-3, 0, -3, Direction.SOUTH);
		repeater(-3, 0, -2, Direction.SOUTH, 1);
		dust(-3, 0, -1);
		wall(-3, 0, 0);
		torch(-2, 0, 0, Direction.EAST);
		// breastplate
		wall(-2, 0, -5, -2, 0, -4, -1, 0, -4, -1, 0, -3, -1, 0, -2, -1, 0, -1);
		dust(-2, 1, -5, -2, 1, -4, -1, 1, -4, -1, 1, -3);
		repeater(-1, 1, -2, Direction.SOUTH, 4);
		repeater(-1, 1, -1, Direction.SOUTH, 4);
		// helmet
		repeater(0, 1, -4, Direction.EAST, 4);
		wall(1, 0, -4, 1, 0, -3, 1, 0, -2, 1, 0, -1);
		dust(1, 1, -4, 1, 1, -3);
		repeater(1, 1, -2, Direction.SOUTH, 4);
		repeater(1, 1, -1, Direction.SOUTH, 4);
		// trousers
		dust(2, 0, -3);
		wall(3, 0, -3);
		torch(3, 0, -2, Direction.SOUTH);
		dust(3, 0, -1);
		wall(3, 0, 0);
		torch(2, 0, 0, Direction.WEST);
		// the pumpkin
		dust(2, 0, -6, 2, 1, -5, 1, 2, -5);
		wall(2, 0, -5, 1, 1, -5, 0, 2, -5, 1, 2, -4, 0, 1, -3, 0, 2, -2);
		torch(0, 2, -4, Direction.SOUTH);
		repeater(0, 2, -3, Direction.SOUTH, 4);
		torch(0, 2, -1, Direction.SOUTH);
		// the lever and its two lamps
		wall(-5, 0, -2, -4, 0, -2, -6, 0, -2, -5, 1, -2, -5, 0, -3, -4, 0, -3, -5, 1, -4, -5, 0, -5, -5, 2, -2, -5, 0, -4);
		put(-5, 1, -1, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.SOUTH).setValue(LeverBlock.POWERED, thrown));
		// the lamps are not beside the block that carries the lever, or it would light both
		wall(-6, 1, -2, -4, 1, -2, -6, 0, -3, -6, 0, -4);
		put(-6, 2, -2, Blocks.REDSTONE_LAMP.defaultBlockState());
		put(-4, 2, -2, Blocks.REDSTONE_LAMP.defaultBlockState());
		dust(-6, 1, -4, -6, 1, -3);
		repeater(-5, 1, -3, Direction.NORTH, 1);
		torch(-4, 1, -4, Direction.EAST);
		repeater(-4, 1, -3, Direction.SOUTH, 1);
		dust(-5, 1, -5);
		for (int z = -6; z >= -8; z--) {
			dust(-5, 0, z);
		}
		for (int x = -4; x < 0; x++) {
			dust(x, 0, -8);
		}
	}

	private void build(boolean thrown) {
		stage.say("gamemode creative");
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %d", X + 2, Y, Z));
		stage.say("time set " + Twist.word("TWIST_TIME", "5200"));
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
			game.options.particles().set(ParticleStatus.MINIMAL);
			game.player.getInventory().setSelectedSlot(8);
			Eye.now = wide(0);
		});
		takes.land();
		machine(thrown);
		stage.server(player -> {
			ServerLevel level = player.level();
			level.getEntitiesOfClass(Entity.class, player.getBoundingBox().inflate(160), e -> e != player).forEach(Entity::discard);
			int quiet = 2 | 16;
			for (int x = -11; x <= 9; x++) {
				for (int z = -9; z <= 10; z++) {
					for (int y = 9; y >= 0; y--) {
						level.setBlock(block(x, y, z), Blocks.AIR.defaultBlockState(), quiet);
					}
					level.setBlock(block(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), quiet);
					level.setBlock(block(x, -2, z), Blocks.DIRT.defaultBlockState(), quiet);
				}
			}
			BlockState trunk = level.getBlockState(new BlockPos(-536, 66, -209));
			for (int y = 0; y < 5; y++) {
				level.setBlock(block((int) TREE_X, y, (int) TREE_Z), trunk.isAir() ? Blocks.DARK_OAK_LOG.defaultBlockState() : trunk, quiet);
			}
			for (int[] f : new int[][] {{-3, 3}, {-7, -5}, {5, 2}, {6, -6}, {-2, -9}, {7, -1}, {-8, 1}, {3, 5}}) {
				level.setBlock(block(f[0], 0, f[1]), (f[0] % 2 == 0 ? Blocks.OXEYE_DAISY : Blocks.SHORT_GRASS).defaultBlockState(), quiet);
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
		stage.ticks(40); // until it has settled
		stage.server(player -> { // what was in the old machine
			player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(60)).forEach(Entity::discard);
			return null;
		});
		stage.say("clear @s");
		fill(-1, 0, 0, "diamond_boots");
		fill(1, 0, 0, "diamond_leggings");
		fill(-1, 1, 0, "diamond_chestplate");
		fill(1, 1, 0, "diamond_helmet");
		fill(0, 2, 0, PUMPKIN);
		frame(-4, "diamond_helmet");
		frame(-6, "carved_pumpkin");
		stage.say("gamemode survival");
		stage.ticks(30);
		stage.server(player -> {
			player.setHealth(20);
			player.getFoodData().setFoodLevel(20);
			return null;
		});
		takes.land();
	}

	private void fill(int x, int y, int z, String what) {
		BlockPos pos = block(x, y, z);
		stage.say("item replace block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " container.0 with minecraft:" + what);
	}

	private void frame(int x, String what) {
		Vec3 in = at(x, 1, -1);
		stage.say(String.format(Locale.ROOT, "summon minecraft:glow_item_frame %.1f %.1f %.1f {Facing:5b,Fixed:1b,Item:{id:\"minecraft:%s\",count:1}}", in.x, in.y + 0.5, in.z, what));
	}

	// ---- who is there

	private void stand(double x, double z, double yaw) {
		Vec3 to = at(x, 0, z);
		stage.say(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.1f 0", to.x, to.y, to.z, turn(yaw)));
		body = Float.NaN;
		stage.ticks(4);
		face(turn(yaw), 0);
		stage.game(() -> {
			LocalPlayer me = Minecraft.getInstance().player;
			mouse(0);
			me.yBodyRot = me.yBodyRotO = me.getYRot();
		});
	}

	private void wears(String... pieces) {
		for (String piece : pieces) {
			String[] w = piece.split("=", 2);
			stage.say("item replace entity @s armor." + w[0] + " with minecraft:" + w[1]);
		}
	}

	private void diamonds() {
		wears("head=diamond_helmet", "chest=diamond_chestplate", "legs=diamond_leggings", "feet=diamond_boots");
	}

	/** The other one stands there. */
	private void doll(double x, double z, double yaw, boolean pumpkin) {
		Vec3 to = at(x, 0, z);
		stage.say(String.format(Locale.ROOT, "summon minecraft:mannequin %.3f %.3f %.3f {UUID:[I;0,16384,-2147483648,983157],hide_description:1b,NoGravity:1b,Rotation:[%.1ff,0f]%s}", to.x, to.y, to.z, turn(yaw),
				pumpkin ? ",equipment:{head:{id:\"minecraft:carved_pumpkin\",count:1}}" : ""));
	}

	private void moves(double x, double z, double yaw, double pitch) {
		soon(player -> {
			Entity doll = player.level().getEntity(DOLL);
			if (doll == null) {
				return;
			}
			Vec3 to = at(x, 0, z);
			doll.snapTo(to.x, to.y, to.z, (float) turn(yaw), (float) pitch);
			doll.setYHeadRot((float) turn(yaw));
			doll.setYBodyRot((float) turn(yaw * 0.7));
		});
	}

	/** Walks there and looks where he goes; true when he has come. */
	private boolean goes(double x, double z, double near) {
		LocalPlayer me = Minecraft.getInstance().player;
		double dx = x - toX(me.position());
		double dz = z - toZ(me.position());
		boolean there = Math.hypot(dx, dz) < near;
		if (!there) {
			look(turn(Math.toDegrees(Math.atan2(-dx, dz))), 8);
		}
		Minecraft.getInstance().options.keyUp.setDown(!there);
		return there;
	}

	/** One place after the other. */
	private boolean walks(double[]... way) {
		while (leg < way.length && goes(way[leg][0], way[leg][1], leg == way.length - 1 ? 0.22 : 0.5)) {
			leg++;
		}
		return leg >= way.length;
	}

	private void settles(Film.Camera camera) {
		film.camera = camera;
		leg = 0;
		stage.game(() -> Eye.now = camera == null ? null : camera.at(0, 0));
		takes.land();
	}

	private static boolean capped() {
		return !Minecraft.getInstance().player.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
	}

	// ---- the story

	private static double sway(double t, double much) {
		return much * (Math.sin(t * 1.9) + 0.5 * Math.sin(t * 4.3 + 1));
	}

	/** When he steps on the plate, and when he goes. */
	private static final double STEPS = 0.65, GOES = 3.05;

	/** Before the machine; when he goes it looks after him, and there is a lever. */
	private static Eye wide(double t) {
		double after = ease(t, GOES + 0.05, 0.9);
		return eye(1.2 + sway(t, 0.02), 1.5, 5.4, 0.95 - 4.0 * after + sway(t + 5, 0.03), 1.25 + sway(t + 9, 0.02), -1, sway(t, 0.3), 62);
	}

	/** One piece after the other, from below to above. */
	private static Eye near(double t) {
		double s = t - STEPS;
		double up = 0.25 + 0.5 * ease(s, 0.65, 0.25) + 0.45 * ease(s, 0.93, 0.2) + 0.5 * ease(s, 1.2, 0.3);
		return eye(0.75 - 0.3 * ease(s, 0.2, 1.3), 0.35 + 0.75 * up, 3.1, 0, up, 0.4, sway(t, 0.5), 38);
	}

	private void dress(Film.Camera camera) {
		doll(4.5, PEEP_Z, 40, false);
		stand(-1.3, 3.1, 200);
		settles(camera);
		roll(4.8, t -> {
			if (t < GOES) {
				if (walks(new double[] {-0.1, 1.9}, new double[] {0, IN})) {
					look(turn(t < 1.5 ? -6 : t < GOES - 0.6 ? 4 : 8), t < 1.4 ? 10 : t < GOES - 0.6 ? 2 : 34);
				}
			} else {
				if (at(t, GOES)) {
					leg = 0;
				}
				walks(new double[] {-0.3, 1.9}, new double[] {-4.2, 3.4}, new double[] {-9, 4});
			}
			double out = ease(t, 0.7, 0.35) - ease(t, GOES + 0.1, 0.25) + ease(t, GOES + 0.9, 0.3);
			moves(4.5 + (PEEP_X - 4.5) * out, PEEP_Z, 40, 4);
		});
	}

	/** He has seen it all. */
	private void peeps() {
		stand(4.35, PEEP_Z, 38);
		settles((t, part) -> eye(2.55 - 0.12 * t, 1.45, -2.1, 3.63, 1.42, -4.2, sway(t, 0.8), 35 - 2 * t));
		stage.game(() -> Minecraft.getInstance().options.keyShift.setDown(true));
		stage.ticks(8);
		roll(1.6, t -> {
			Options keys = Minecraft.getInstance().options;
			keys.keyShift.setDown(true);
			keys.keyRight.setDown(t > 0.1 && t < 0.75);
			look(turn(t < 0.9 ? 40 : t < 1.2 ? 31 : 41), t < 0.9 ? 3 : 7);
		});
	}

	private static Eye again(double t) {
		return eye(0.9 + sway(t, 0.02), 1.5, 5.3, 0.4 + sway(t + 5, 0.03), 1.2 + sway(t + 9, 0.02), -1, sway(t, 0.3), 56);
	}

	/** He wants that too. */
	private void tries(boolean seen) {
		stand(3.95, -1.9, 0);
		settles(seen ? (t, part) -> again(t) : null);
		if (!seen) {
			own();
		}
		double[] on = {99, 0};
		roll(seen ? 4.6 : 6.4, t -> {
			Options keys = Minecraft.getInstance().options;
			if (on[0] > 90) {
				keys.keySprint.setDown(leg < 2);
				if (leg == 2 && t < on[1] + 0.55) { // nobody there?
					look(turn(t < on[1] + 0.25 ? 95 : -80), 4);
					keys.keyUp.setDown(false);
				} else if (walks(new double[] {3.8, 0.9}, new double[] {0.35, 2.4}, new double[] {0, IN})) {
					on[0] = t;
					film.note("stands");
				} else if (leg < 2) {
					on[1] = t;
				}
				return;
			}
			double s = t - on[0];
			if (s < 0.95) {
				look(turn(4), 0);
			} else if (!seen) { // the picture is what he sees
				look(turn(s < 1.25 ? -28 : s < 1.6 ? 34 : s < 2.1 ? -8 : s < 2.5 ? -60 : 10), s < 1.6 ? -6 : s < 2.0 ? 14 : 3);
				keys.keyUp.setDown(s > 1.55 && s < 2.9);
				keys.keyJump.setDown(s > 1.95 && s < 2.15);
			} else {
				look(turn(s < 1.2 ? -32 : s < 1.5 ? 36 : -20), s < 1.5 ? -10 : 12);
			}
			if (capped() && !done) {
				done = true;
				film.note("capped");
			}
		});
	}

	/** Through his own eyes. */
	private void own() {
		stage.game(() -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
		takes.hud(true);
		stage.ticks(5);
	}

	/** He cannot see much. */
	private void stumbles() {
		wears("head=" + PUMPKIN);
		stand(0, 0.7, 0);
		double[] seen = {0, 0.7, 0};
		settles((t, part) -> {
			Vec3 him = Minecraft.getInstance().player.getPosition(part);
			double follows = 1 - Math.exp((seen[2] - t) * 5);
			seen[2] = t;
			seen[0] += (toX(him) - seen[0]) * follows;
			seen[1] += (toZ(him) - seen[1]) * follows;
			return eye(1.0 + 0.5 * seen[0] + sway(t, 0.02), 1.35, seen[1] + 4.2, seen[0] + sway(t + 5, 0.04), 1.2, seen[1], sway(t, 0.8), 50);
		});
		roll(2.8, t -> {
			double[][] way = {{0, 35, 5}, {0.35, 80, -12}, {0.75, -20, 15}, {1.1, -100, 5}, {1.55, -40, -20}, {1.85, 60, 10}, {2.2, 110, 0}, {2.5, 20, 0}};
			for (double[] w : way) {
				if (t >= w[0]) {
					look(turn(w[1]), w[2]);
				}
			}
			Options keys = Minecraft.getInstance().options;
			keys.keyUp.setDown(t % 0.75 < 0.5);
			if (at(t, 0.5) || at(t, 0.85) || at(t, 1.25) || at(t, 1.6) || at(t, 1.95) || at(t, 2.3)) {
				swing();
			}
		});
	}

	/** Where the mouse is in his inventory: when, and how far from its corner. */
	private static final double[][] MOUSE = {{0, 110, 90}, {0.45, 16, 16}, {0.75, 16, 16}, {0.95, 40, 42}, {1.1, 17, 14}, {1.3, 17, 14}, {1.42, 60, 64}, {1.56, 15, 17}, {1.72, 48, 6}, {1.86, 16, 15}, {9, 16, 15}};

	/** It does not come off. */
	private void stuck() {
		wears("head=" + PUMPKIN);
		stand(0.6, 2.4, 20);
		settles(null);
		own();
		film.mouse = t -> {
			mouse(t);
			points(t);
		};
		stage.game(() -> Minecraft.getInstance().gui.setScreen(new InventoryScreen(Minecraft.getInstance().player)));
		stage.ticks(3);
		roll(2.4, t -> {
			if (at(t, 0.6) || at(t, 1.2) || at(t, 1.6) || at(t, 1.9)) {
				film.note("click");
			}
		});
		stage.game(() -> Minecraft.getInstance().gui.setScreen(null));
	}

	private void points(double t) {
		var game = Minecraft.getInstance();
		var window = game.getWindow();
		int k = 0;
		while (MOUSE[k + 1][0] < t) {
			k++;
		}
		double p = ease(t, MOUSE[k][0], MOUSE[k + 1][0] - MOUSE[k][0]);
		double x = (window.getGuiScaledWidth() - 176) / 2.0 + MOUSE[k][1] + (MOUSE[k + 1][1] - MOUSE[k][1]) * p;
		double y = (window.getGuiScaledHeight() - 166) / 2.0 + MOUSE[k][2] + (MOUSE[k + 1][2] - MOUSE[k][2]) * p;
		((MouseMixin) game.mouseHandler).twist$x(x * window.getScreenWidth() / window.getGuiScaledWidth());
		((MouseMixin) game.mouseHandler).twist$y(y * window.getScreenHeight() / window.getGuiScaledHeight());
		film.note(String.format(Locale.ROOT, "mouse\t%.4f\t%.4f", x / window.getGuiScaledWidth(), y / window.getGuiScaledHeight()));
	}

	// ---- for the edit; t is counted in seconds of the picture, not of the game

	private void slowly(int per, double seconds, Film.Camera camera, DoubleConsumer plays) {
		film.per = per;
		film.camera = (t, part) -> camera.at(t * per / 3, part);
		roll(seconds * 3 / per, t -> plays.accept(t * per / 3));
	}

	/** Who looks at him? */
	private void knows() {
		diamonds();
		stand(0, IN, -6);
		stage.game(() -> Skins.look = -1);
		settles((t, part) -> eye(0.3, 1.62, 2.4, 0.04, 1.63, 0.6, 0, 27));
		slowly(9, 1.5, (t, part) -> {
			Skins.look = (float) (-1 + 2 * ease(t, 0.2, 0.16));
			return eye(0.3, 1.62, 2.4, 0.04, 1.63, 0.6, 0, 27 - 2 * t);
		}, t -> {});
	}

	private void lever() {
		diamonds();
		stand(-4.7, -0.2, 160);
		settles((t, part) -> eye(-6.5, 1.8, 1.6, -5.1, 1.75, -1, 0, 74));
		look(turn(160), 6);
		stage.ticks(8);
		slowly(6, 1.8, (t, part) -> eye(-6.5 + 0.1 * t, 1.8, 1.6 - 0.12 * t, -5.1, 1.75, -1, 0, 74 - 2 * t), t -> {
			if (t >= 0.5 && !done) {
				done = true;
				Minecraft game = Minecraft.getInstance();
				BlockPos pos = block(-5, 1, -1);
				game.gameMode.useItemOn(game.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.EAST, pos, false));
				swing();
				film.note("throws");
			}
		});
	}

	private void leaves() {
		diamonds();
		doll(0.95, 0.9, 0, true);
		stand(-0.1, 2.0, 0);
		settles((t, part) -> eye(0.35, 0.9, 5.0, 0.2, 1.3, 1, 0, 56));
		slowly(6, 2.4, (t, part) -> {
			double z = toZ(Minecraft.getInstance().player.getPosition(part));
			return eye(0.35, 0.9, z + 3.0, 0.2, 1.3, z - 1, 0, 56);
		}, t -> {
			Minecraft.getInstance().options.keyUp.setDown(true);
			look(turn(2), 3);
			moves(0.95 + 0.1 * Math.sin(t * 5), 0.9, 40 * Math.sin(t * 3.1), 10 * Math.sin(t * 4.3));
		});
	}

	/** The moment in which he gets it. */
	private void head() {
		stand(0, IN, 0);
		film.camera = null;
		stage.game(() -> Eye.now = eye(0.45, 1.5, 2.9, 0.02, 1.72, 0, 0, 38));
		slowly(6, 2.4, (t, part) -> eye(0.45, 1.5, 2.9 - 0.1 * t, 0.02, 1.72, 0, 0, 38), t -> {
			if (capped() && !done) {
				done = true;
				film.note("capped");
			}
		});
	}

	/** And last he looks at you. */
	private void ours() { // the last thing we see, when it has fallen on our own head
		diamonds();
		doll(0.62, 0.9, 0, true);
		stand(0, 3.6, 0);
		stage.game(() -> Skins.look = 0);
		settles((t, part) -> eye(0.02, 1.52, 5.95, 0, 1.36, 3.6, 0, 33));
		slowly(9, 1.4, (t, part) -> eye(0.02, 1.52, 5.95 - 0.12 * t, 0, 1.36, 3.6, 0, 33), t -> moves(0.62 + 0.1 * Math.sin(t * 1.7), 0.9, 70 * Math.sin(t * 2.1), 12 * Math.sin(t * 3)));
	}

	private void you() {
		diamonds();
		doll(0.4, 0.9, 0, true);
		stand(-0.35, 3.6, -14);
		stage.game(() -> Skins.look = -1);
		settles((t, part) -> eye(0.15, 1.66, 6.2, -0.08, 1.6, 3.6, 0, 43));
		slowly(9, 2.4, (t, part) -> {
			Skins.look = (float) (-1 + 2 * ease(t, 0.75, 0.2));
			return eye(0.15, 1.66, 6.2 - 0.15 * t, -0.08 - 0.03 * t, 1.61, 3.6, 0, 43);
		}, t -> moves(0.4 + 0.12 * Math.sin(t * 1.7), 0.9, 70 * Math.sin(t * 2.1), 12 * Math.sin(t * 3)));
	}

	/** What the wires for the pumpkin do when somebody steps on the plate. */
	private void test() {
		stand(0, 2.2, 180);
		for (int k = 0; k < 16; k++) {
			if (k == 2) {
				stand(0, IN, 0);
			}
			stage.server(player -> {
				StringBuilder line = new StringBuilder("[twist] ");
				for (int[] p : new int[][] {{-5, 1, -1}, {-5, 1, -3}, {-5, 1, -5}, {-1, 0, -8}, {-1, 0, -7}, {-1, 0, -6}, {1, 0, -8}, {1, 0, -7}, {0, 0, 1}, {0, -2, 1}, {0, 0, -6}, {1, 0, -6}, {2, 0, -6}, {2, 1, -5}, {1, 2, -5}, {0, 2, -4}, {0, 2, -3}, {0, 2, -1}, {0, 2, 0}}) {
					String s = player.level().getBlockState(block(p[0], p[1], p[2])).toString();
					line.append(p[0]).append(',').append(p[1]).append(',').append(p[2]).append(' ').append(s.replaceAll(".*block.minecraft.", "").replaceAll(".*minecraft:", "").replaceAll("(north|south|east|west|facing|face|delay)=[a-z0-9]*,?", "")).append("; ");
				}
				System.out.println(line);
				return null;
			});
			stage.ticks(2);
		}
	}

	/** The machine from all sides. */
	private void looks() {
		doll(PEEP_X, PEEP_Z, 40, false);
		stand(0, 1.5, 0);
		Eye[] all = {wide(0), wide(5), eye(-3.4, 1.9, 1.2, -5, 1.6, -1.5, 0, 55), eye(0, 9, -10, 0, 0, -3, 0, 60), eye(-8, 6, -6, 0, 0, -4, 0, 60), eye(8, 6, -6, 0, 0, -4, 0, 60), eye(2.55, 1.5, -2.0, 3.55, 1.5, -4.2, 0, 37)};
		for (int i = 0; i < all.length; i++) {
			film.still("look" + i, all[i], 0);
		}
	}
}
