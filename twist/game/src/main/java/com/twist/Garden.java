package com.twist;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Steve cooks at a fire in a pale garden, and a creaking stands behind him: it cannot move, because somebody looks at it. */
final class Garden {
	/** On the ground; everything lies to the west of the camera. */
	private static final double GROUND = 112;
	private static final Vec3 CAMERA = new Vec3(-3301.9, 113.52, 324.0);
	private static final BlockPos FIRE = new BlockPos(-3306, 112, 324);
	private static final BlockPos LOG = new BlockPos(-3309, 112, 323);
	private static final Vec3 SEAT = new Vec3(-3308.4, 112.52, 323.45);
	private static final BlockPos POST = new BlockPos(-3302, 112, 324);
	/** To the fire, and as far as his face is turned away from the camera. */
	private static final float COOKS = -52;

	private final Stage stage;
	private final Takes takes;
	private final Ears ears = new Ears();
	private final Map<String, Integer> guests = new HashMap<>();
	private Film film;
	private Hand hand;
	private double wantsYaw, wantsPitch;
	private float body = Float.NaN;

	Garden(Stage stage, Takes takes) {
		this.stage = stage;
		this.takes = takes;
	}

	void run(String name) {
		build(name);
		film = new Film(stage, name);
		film.mouse = this::mouse;
		switch (name) {
			case "story" -> story();
			case "eyes" -> eyes();
			case "sets" -> sets();
			case "leaves" -> leaves();
			case "side" -> sits(9, t -> Eye.look(new Vec3(-3308.7 + 0.35 * t, 112.95, 327.6 - 0.5 * t), new Vec3(-3308.75, 113.75, 323.4), 2 - 4 * t, 60));
			case "low" -> sits(9, t -> Eye.look(new Vec3(-3306.7 - 0.2 * t, 112.35 + 0.1 * t, 325.1 - 0.15 * t), new Vec3(-3309.1, 114.05, 323.4), -4 + 5 * t, 64));
			case "behind" -> sits(9, t -> Eye.look(new Vec3(-3313.3 + 0.5 * t, 115.1, 325.3 - 0.1 * t), new Vec3(-3305.5, 113.2, 323.5), 0, 64));
			case "walks" -> walks();
			case "you" -> you();
			case "ends" -> ends();
			case "poses" -> poses();
			default -> throw new IllegalArgumentException(name);
		}
		stage.game(this::rests);
		film.end();
		stage.say("ride @s dismount");
		stage.game(() -> {
			Skins.look = Float.NaN;
			body = Float.NaN;
		});
	}

	// ---- the place

	private void build(String name) {
		stage.say("ride @s dismount");
		stage.say("gamemode creative");
		stage.server(player -> { // without the little clouds of the dead
			player.level().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, player.getBoundingBox().inflate(160), e -> e != player).forEach(net.minecraft.world.entity.Entity::discard);
			return null;
		});
		guests.clear();
		stand(-3303, 324, 90);
		stage.say("time set " + Twist.word("TWIST_TIME", "midnight"));
		stage.say("weather clear");
		stage.say("gamerule minecraft:spawn_mobs false");
		stage.say("gamerule minecraft:advance_time false");
		stage.say("gamerule minecraft:show_advancement_messages false");
		stage.say("effect clear @s");
		stage.say("clear @s");
		stage.say("effect give @s fire_resistance infinite 0 true");
		takes.hud(false);
		boolean cooks = !List.of("walks", "sets").contains(name);
		boolean observed = List.of("sets", "leaves", "behind").contains(name);
		stage.server(player -> {
			ServerLevel level = player.level();
			// a clearing, and a free way down the avenue
			for (BlockPos pos : BlockPos.betweenClosed(-3324, 112, 321, -3300, 116, 326)) {
				BlockState state = level.getBlockState(pos);
				boolean near = pos.getX() > -3311;
				if (!state.isAir() && (near || Math.abs(pos.getZ() - 323.5) < 2)) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
			}
			for (BlockPos pos : BlockPos.betweenClosed(-3324, 111, 321, -3300, 111, 326)) {
				if (!level.getBlockState(pos).is(Blocks.PALE_MOSS_BLOCK)) {
					level.setBlock(pos, Blocks.PALE_MOSS_BLOCK.defaultBlockState(), 2 | 16);
				}
			}
			int bright = Twist.number("TWIST_LIGHT", 10);
			for (int[] at : new int[][] {{-3305, 116, 322, 0}, {-3310, 114, 323, 3}, {-3314, 115, 323, 1}, {-3318, 115, 323, 1}, {-3302, 114, 325, 3}}) {
				level.setBlock(new BlockPos(at[0], at[1], at[2]), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, bright + at[3]), 2);
			}
			if (cooks) {
				level.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState(), 3);
				level.setBlock(LOG, Blocks.PALE_OAK_SLAB.defaultBlockState(), 3);
			}
			if (observed) {
				level.setBlock(POST, Blocks.PALE_OAK_FENCE.defaultBlockState(), 2);
				level.setBlock(POST.above(), Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, Direction.WEST), 2);
			}
			return null;
		});
		stage.say("item replace entity @s hotbar.0 with minecraft:beef 8");
		stage.say("item replace entity @s hotbar.1 with minecraft:cooked_beef 5");
		stage.say("gamemode survival");
		stage.server(player -> {
			player.setHealth(20);
			player.getFoodData().setFoodLevel(14);
			return null;
		});
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			game.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			game.getWindow().setGuiScale(2);
			game.options.particles().set(ParticleStatus.MINIMAL); // the leaves that fall before the camera
			game.player.getInventory().setSelectedSlot(8);
			Eye.now = new Eye(CAMERA, 90, 0, 0, 60);
		});
		takes.land();
		stage.server(player -> { // the game does not tell the client about light that comes this way
			for (int x = -3; x <= 3; x++) {
				for (int z = -3; z <= 3; z++) {
					var chunk = new net.minecraft.world.level.ChunkPos((-3306 >> 4) + x, (324 >> 4) + z);
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundLightUpdatePacket(chunk, player.level().getLightEngine(), null, null));
				}
			}
			return null;
		});
		takes.land();
	}

	private void stand(double x, double z, double yaw) {
		stage.say(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.1f 0", x, GROUND, z, yaw));
		hand = new Hand(7, yaw, 0);
		look(yaw, 0);
		body = Float.NaN;
	}

	/** Puts a creaking there, facing him, or moves the one that has this name. */
	private void creaking(ServerPlayer player, String name, double x, double z, double yaw, Still how) {
		ServerLevel level = player.level();
		Creaking tree;
		if (guests.containsKey(name)) {
			tree = (Creaking) level.getEntity(guests.get(name));
			tree.teleportTo(x, GROUND, z);
		} else {
			tree = EntityTypes.CREAKING.create(level, EntitySpawnReason.COMMAND);
			tree.setNoAi(true);
			tree.snapTo(x, GROUND, z, (float) yaw, 0);
		}
		tree.setYRot((float) yaw);
		tree.setYBodyRot((float) yaw);
		tree.setYHeadRot((float) yaw);
		if (!guests.containsKey(name)) {
			level.addFreshEntity(tree);
			guests.put(name, tree.getId());
		}
		Still.stands(tree.getId(), how);
	}

	private void sound(ServerPlayer player, SoundEvent what, double x, double z, float loud, float high) {
		player.level().playSound(null, x, GROUND + 1.5, z, what, SoundSource.HOSTILE, loud, high);
	}

	private void sit(ServerPlayer player) {
		var seat = EntityTypes.ITEM_DISPLAY.create(player.level(), EntitySpawnReason.COMMAND);
		seat.snapTo(SEAT.x, SEAT.y + 0.02, SEAT.z, 0, 0);
		player.level().addFreshEntity(seat);
		player.startRiding(seat, true, true);
	}

	// ---- Steve

	private void look(double yaw, double pitch) {
		wantsYaw = yaw;
		wantsPitch = pitch;
	}

	/** Has turned there already. */
	private void face(double yaw, double pitch) {
		hand = new Hand(7, yaw, pitch);
		look(yaw, pitch);
	}

	private void mouse(double t) {
		LocalPlayer me = Minecraft.getInstance().player;
		double[] to = hand.at(t, wantsYaw, wantsPitch);
		me.setYRot((float) (to[0] + 0.5 * Math.sin(t * 2.1) + 0.3 * Math.sin(t * 5.3 + 1)));
		me.setXRot((float) (to[1] + 0.5 * Math.sin(t * 1.7 + 2)));
		me.yRotO = me.getYRot();
		me.xRotO = me.getXRot();
		me.yHeadRot = me.yHeadRotO = me.getYRot();
		if (!Float.isNaN(body)) {
			me.yBodyRot = me.yBodyRotO = body;
		}
	}

	private static void swing() {
		LocalPlayer me = Minecraft.getInstance().player;
		me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false);
	}

	private void rests() {
		Options keys = Minecraft.getInstance().options;
		for (KeyMapping key : List.of(keys.keyUp, keys.keyDown, keys.keyUse, keys.keyShift)) {
			key.setDown(false);
		}
	}

	private double stepped = -1;

	/** True in the one tick in which this moment comes. */
	private static boolean at(double t, double moment) {
		return t >= moment - 1e-6 && t < moment + 0.05 - 1e-6;
	}

	private static double ease(double t, double from, double lasts) {
		double p = Math.clamp((t - from) / lasts, 0, 1);
		return p * p * p * (10 - 15 * p + 6 * p * p);
	}

	private void soon(Consumer<ServerPlayer> what) {
		stage.soon(what);
	}

	/** Lets the game run while he does something in every tick. */
	private void roll(double seconds, DoubleConsumer plays) {
		film.roll(seconds, t -> {
			ears.hear(film::note);
			plays.accept(t);
		});
	}

	// ---- the story

	private static final Still WALKS = new Still(6.2, 0, 0, 0);
	private static final Still STRIDES = new Still(12.1, 0, 0, 4);
	/** Its arms are over him already. */
	private static final Still STRIKES = new Still(3, 0, 0, 24, 146, 4);
	private static final double FIRST = 3.45, SECOND = 5.35, GAZE = 10.6;

	private void story() {
		stand(-3302.82, 324.0, -90);
		stage.server(player -> {
			creaking(player, "it", -3317.8, 324.25, -90, WALKS);
			return null;
		});
		film.camera = (t, part) -> watches(t);
		stage.game(() -> Eye.now = watches(0));
		takes.land();
		for (int i = 0; i < 40; i++) { // all of it has to be there in the first picture
			stage.tick();
			Stage.nap(20);
		}
		hand = new Hand(7, -86, 4);
		roll(11.9, t -> {
			Minecraft game = Minecraft.getInstance();
			LocalPlayer me = game.player;
			Options keys = game.options;
			// he puts the camera straight
			for (double hit : new double[] {0.30, 0.75, 1.10}) {
				if (at(t, hit)) {
					swing();
					film.note("hit");
				}
			}
			if (t < 1.45) {
				look(-90 + (t > 0.5 && t < 0.95 ? -7 : t > 0.95 ? 3 : 4), t > 0.95 ? 1 : 4);
			} else if (t < 2.75) {
				look(99.5, 8);
			}
			keys.keyUp.setDown(t >= 1.62 && me.getX() > -3307.35 && t < 3);
			if (at(t, 2.75)) {
				soon(this::sit);
				film.note("sits");
			}
			if (t >= 2.75) {
				look(COOKS, 24);
				body = COOKS + 6;
				Skins.look = t < GAZE ? -1 : Skins.look;
			}
			if (at(t, 2.9)) {
				me.getInventory().setSelectedSlot(0);
			}
			// the first time that nobody looks
			comes(t, FIRST, -3313.0, 324.35, STRIDES, "first");
			comes(t, SECOND, -3309.65, 323.4, STRIKES, "second");
			for (double cook : new double[] {7.05, 7.75}) {
				if (at(t, cook)) {
					game.gameMode.useItemOn(me, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(FIRE), Direction.UP, FIRE, false));
					swing();
					film.note("cooks");
				}
			}
			if (at(t, 8.2)) {
				me.getInventory().setSelectedSlot(1);
			}
			keys.keyUse.setDown(t >= 8.4 && t < 10.0);
			if (at(t, GAZE)) {
				film.note("gaze");
			}
		});
	}

	/** While the camera looks aside. */
	private void comes(double t, double when, double x, double z, Still how, String name) {
		int side = when == FIRST ? 1 : -1;
		if (at(t, when - 0.15)) {
			film.note("twig");
			soon(player -> sound(player, SoundEvents.CREAKING_TWITCH, CAMERA.x - 3, CAMERA.z + side * 6, 1, 1.1f));
		} else if (at(t, when + 0.3)) {
			film.note(name);
			soon(player -> {
				creaking(player, "it", x, z, -90, how);
				sound(player, SoundEvents.CREAKING_UNFREEZE, x, 323.4, 1, 1);
			});
		}
		for (double step : new double[] {0.35, 0.5, 0.65, 0.8}) {
			if (at(t, when + step)) {
				soon(player -> sound(player, SoundEvents.CREAKING_STEP, x - 2 + 2 * step, 323.4, 1, 0.95f));
			}
		}
		if (at(t, when + 0.95)) {
			film.note("freeze");
			soon(player -> sound(player, SoundEvents.CREAKING_FREEZE, x, 323.4, 1.4f, 1));
		}
	}

	/** The camera on its post. */
	private Eye watches(double t) {
		if (t >= GAZE) {
			Skins.look = (float) (-1 + 2 * ease(t, GAZE, 0.22));
		}
		double roll = 11;
		double yaw = 94;
		double pitch = 5;
		// every blow of his moves it a little, and it trembles after that
		double[][] blows = {{0.36, -7, 86, -4}, {0.81, 3, 91.5, 2}, {1.16, 0, 90, 1.2}};
		for (double[] b : blows) {
			double p = t < b[0] ? 0 : 1 - Math.exp(-(t - b[0]) * 24) * Math.cos((t - b[0]) * 42);
			roll += (b[1] - roll) * p;
			yaw += (b[2] - yaw) * p;
			pitch += (b[3] - pitch) * p;
		}
		double aside = 88 * (ease(t, FIRST, 0.28) - ease(t, FIRST + 0.85, 0.24)) * -1 + 58 * (ease(t, SECOND, 0.24) - ease(t, SECOND + 0.75, 0.22));
		double near = ease(t, 6.7, 3.6);
		double lens = 58 - 8 * ease(t, 2.2, 1) - 20 * near;
		yaw += 4.5 * ease(t, 1.6, 1.2) + 0.3 * near;
		pitch += -1.2 * ease(t, 1.6, 1.2) - 4.4 * near;
		// it has seen something: at once very near to his face
		double close = 1 - Math.exp(-Math.max(0, t - 10.05) * 13);
		Vec3 way = Minecraft.getInstance().player.getEyePosition().add(0, 0.17, 0).subtract(CAMERA);
		yaw += (Math.toDegrees(Math.atan2(-way.x, way.z)) - yaw) * close;
		pitch += (-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())) - pitch) * close;
		lens += (15.5 - 1.5 * ease(t, GAZE, 1.2) - lens) * close;
		return new Eye(CAMERA, (float) (yaw + aside), (float) pitch, (float) roll, (float) lens);
	}

	// ---- for the edit, slowly

	private void seated(Still how) {
		stage.server(player -> {
			sit(player);
			creaking(player, "it", -3309.65, 323.4, -90, how);
			return null;
		});
		face(COOKS, 24);
		body = COOKS + 6;
		stage.game(() -> {
			Skins.look = -1;
			Minecraft.getInstance().player.getInventory().setSelectedSlot(0);
		});
		stage.ticks(12);
	}

	/** t is counted in seconds of the picture, not of the game. */
	private interface Path {
		Eye at(double t);
	}

	private void sits(int per, Path path) {
		seated(STRIKES);
		film.per = per;
		film.camera = (t, part) -> path.at(t * per / 3);
		roll(1.5 * 3 / per, t -> {
			if (at(t, 0.05)) {
				swing();
			}
		});
	}

	/** Only his eyes. */
	private void eyes() {
		seated(STRIKES);
		face(COOKS, 6);
		stage.ticks(10);
		film.per = 9;
		film.camera = (t, part) -> {
			double s = t * 3;
			Skins.look = (float) (-1 + 2 * ease(s, 0.12, 0.16));
			Vec3 face = Minecraft.getInstance().player.getEyePosition(part);
			return Eye.look(CAMERA, face.add(0, -0.02, 0.05), 0, 6.6 - 0.9 * s);
		};
		roll(0.5, t -> {});
	}

	/** How he put the camera there. */
	private void sets() {
		stand(-3302.95, 324.5, -90);
		face(-90, 6);
		stage.game(() -> body = -90);
		stage.ticks(10);
		film.per = 9;
		film.camera = (t, part) -> Eye.look(new Vec3(-3303.9 + 0.5 * t * 3, 113.0, 326.6 - 0.3 * t * 3), new Vec3(-3302.35, 113.4, 324.5), 3 - 5 * t, 50);
		roll(0.6, t -> {
			if (at(t, 0)) {
				swing();
			}
		});
	}

	/** He goes away from it, and it looks after him. */
	private void leaves() {
		stand(-3303.4, 323.9, 94);
		stage.server(player -> {
			creaking(player, "it", -3317.8, 324.25, -90, WALKS);
			return null;
		});
		look(94, 4);
		stage.ticks(6);
		film.per = 9;
		film.camera = (t, part) -> Eye.look(new Vec3(-3298.9 - 0.35 * t * 3, 114.15, 323.75), new Vec3(-3306, 113.25, 323.75), 0, 60);
		roll(0.9, t -> Minecraft.getInstance().options.keyUp.setDown(true));
	}

	/** Through the wood, and none of them can do anything. */
	private void walks() {
		stand(-3312.5, 323.7, -90);
		stage.server(player -> {
			creaking(player, "a", -3314.3, 325.0, -80, STRIKES);
			creaking(player, "b", -3314.7, 322.4, -98, new Still(6.2, 0, 0, 8));
			creaking(player, "c", -3318.6, 324.4, -88, new Still(15, 0, 0, 20, 120, 8));
			creaking(player, "d", -3321.0, 322.9, -92, WALKS);
			return null;
		});
		look(-90, 2);
		stage.ticks(4);
		film.per = 9;
		film.camera = (t, part) -> {
			Vec3 him = Minecraft.getInstance().player.getPosition(part);
			return Eye.look(new Vec3(him.x + 2.7 - 0.2 * t * 3, 112.95, 323.7 + 0.25 - 0.3 * t), new Vec3(him.x, 113.45, 323.7), 2.5 - 3 * t, 66);
		};
		roll(1.2, t -> {
			Skins.look = Float.NaN;
			Minecraft.getInstance().options.keyUp.setDown(true);
		});
	}

	/** The last one: only his eyes turn to you. */
	private void you() {
		seated(STRIKES);
		face(-66, 4);
		body = -62;
		stage.ticks(10);
		film.per = 9;
		film.camera = (t, part) -> {
			double s = t * 3;
			Skins.look = (float) (-1 + 2 * ease(s, 0.45, 0.2));
			Vec3 face = Minecraft.getInstance().player.getEyePosition(part);
			return Eye.look(face.add(2.3 - 0.2 * s, -0.1, 0.14), face.add(0, 0.2, 0), 0, 38);
		};
		roll(0.8, t -> {});
	}

	/** All the ways in which it could stand, and what there is to see beside the camera. */
	private void poses() {
		seated(STRIKES);
		int id = guests.get("it");
		int k = 0;
		Eye eye = Eye.look(CAMERA, new Vec3(-3309, 113.9, 323.7), 0, 40);
		for (int i = 0; i < 16; i++) {
			Still.stands(id, new Still(0, 0.01 + i, 0, 10));
			film.still("blow" + String.format("%02d", i), eye, 0);
		}
		for (int i = 0; i < 12; i++) {
			Still.stands(id, new Still(1 + i * 2, 0, 0, 20));
			film.still("walk" + String.format("%02d", i), eye, 0);
		}
		for (int yaw : new int[] {-90, -75, -60, -45, -30, 30, 45, 60, 75, 90}) {
			film.still("view" + k++, new Eye(CAMERA, 94 + yaw, 3, 0, 58), 0);
		}
	}

	/** You blinked. */
	private void ends() {
		stand(-3307, 326, 90);
		stage.say("effect give @s invisibility 60 0 true");
		stage.server(player -> {
			creaking(player, "it", CAMERA.x - 1.02, 324.05, -90, null);
			return null;
		});
		stage.ticks(20);
		int id = guests.get("it");
		film.camera = (t, part) -> {
			Still.stands(id, new Still(2, 0, (float) (9 * Math.sin(t * 47)), (float) (5 + 5 * Math.sin(t * 61)), 152, 0));
			double p = 0.03 * Math.exp(-t * 3);
			double near = 0.42 * (1 - Math.exp(-t * 11));
			return new Eye(new Vec3(CAMERA.x + 0.45 - near, 114.3, CAMERA.z + 0.33).add(0, p * Math.sin(t * 90), p * Math.cos(t * 113)), 90, 1, (float) (6 * Math.sin(t * 40) * Math.exp(-t * 3)), 62);
		};
		roll(0.7, t -> {
			if (at(t, 0)) {
				film.note("strikes");
				soon(player -> sound(player, SoundEvents.CREAKING_ATTACK, CAMERA.x - 1, 324, 1.5f, 1));
			}
		});
	}
}
