package com.dig;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Finds diamonds, digs straight down, and falls into the ancient city, before the feet of the warden. */
final class Fall {
	/** The ore that he stands on; there is nothing below it. */
	private static final BlockPos ORE = new BlockPos(-1861, -25, 1232);
	/** Where he ends: 22 blocks deeper, which leaves him half a heart. */
	private static final BlockPos END = new BlockPos(-1861, -46, 1232);
	private static final BlockPos SHRIEKER = new BlockPos(-1857, -46, 1231);
	private static final BlockPos SENSOR = new BlockPos(-1858, -46, 1233);
	private static final Vec3 WARDEN = new Vec3(-1864.0, -46, 1232.5);

	/** When he begins to climb out, in seconds after the fall. */
	private static final double COMES = 1.45;

	private final Stage stage;
	private final Takes takes;
	private final Ears ears = new Ears();
	private Film film;
	private Hand hand;
	private double wantsYaw = -90, wantsPitch = 6;
	/** Trembles more when he is afraid. */
	private double fear = 0.35;
	private boolean digs;
	private double fell = Double.NaN, hit = Double.NaN;
	private double walks = Double.NaN;

	Fall(Stage stage, Takes takes) {
		this.stage = stage;
		this.takes = takes;
	}

	private void build() {
		stage.server(player -> {
			ServerLevel level = player.level();
			BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
			BlockState air = Blocks.AIR.defaultBlockState();
			BlockState ore = Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
			for (BlockPos pos : BlockPos.betweenClosed(ORE.offset(-16, 0, -4), ORE.offset(3, 6, 4))) {
				boolean edge = pos.getY() == ORE.getY() && (Math.abs(pos.getZ() - ORE.getZ()) > 1 + Math.floorMod(pos.getX() * 7, 3) % 2 || pos.getX() > ORE.getX() + 1);
				if (!edge && !level.getBlockState(pos).is(Blocks.DEEPSLATE)) {
					level.setBlock(pos, rock, 2 | 16);
				}
			}
			for (int x = -14; x < 0; x++) {
				level.setBlock(ORE.offset(x, 1, 0), air, 2);
				level.setBlock(ORE.offset(x, 2, 0), air, 2);
			}
			level.setBlock(ORE, ore, 2);
			level.setBlock(ORE.offset(1, 1, 0), ore, 2);
			level.setBlock(ORE.offset(0, 1, -1), ore, 2);
			level.setBlock(ORE.offset(-3, 2, 0), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.SOUTH), 2);
			level.setBlock(ORE.offset(-9, 2, 0), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.NORTH), 2);
			// the bridge before the gate, without its arches
			for (BlockPos pos : BlockPos.betweenClosed(END.offset(-6, 0, -1), END.offset(7, 3, 1))) {
				level.setBlock(pos, air, 2 | 16);
			}
			for (BlockPos pos : BlockPos.betweenClosed(END.offset(-7, 0, -2), END.offset(-1, 5, 2))) {
				level.setBlock(pos, air, 2 | 16);
			}
			for (BlockPos pos : BlockPos.betweenClosed(END.offset(-7, -1, -1), END.offset(7, -1, 1))) {
				int what = Math.floorMod(pos.getX() * 31 + pos.getZ() * 17, 7);
				boolean near = pos.distToCenterSqr(WARDEN) < 7 || pos.distManhattan(SHRIEKER) < 3 || pos.distManhattan(SENSOR) < 3;
				level.setBlock(pos, (near ? Blocks.SCULK : what < 3 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES).defaultBlockState(), 2 | 16);
				if (level.getBlockState(pos.below()).isAir()) {
					level.setBlock(pos.below(), rock, 2 | 16);
				}
			}
			// they hear him when the film wants it
			level.setBlock(SHRIEKER, Blocks.SCULK_SHRIEKER.defaultBlockState().setValue(SculkShriekerBlock.SHRIEKING, true), 2);
			level.setBlock(SENSOR, Blocks.SCULK_SENSOR.defaultBlockState().setValue(SculkSensorBlock.PHASE, SculkSensorPhase.COOLDOWN), 2);
			// the torches of his tunnel are a little stronger than they are; below there is only what the city has: candles and the blue fire
			for (BlockPos pos : List.of(ORE.offset(-2, 1, 0), ORE.offset(-2, 2, 0), ORE.offset(-4, 2, 0))) {
				level.setBlock(pos, Blocks.LIGHT.defaultBlockState(), 2);
			}
			int faint = Dig.number("DIG_FAINT", 5); // so that a telephone shows the way before him at all
			if (faint > 0) {
				for (BlockPos pos : List.of(END.offset(1, 3, 0), END.offset(5, 3, 0))) {
					level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, faint), 2);
				}
			}
			return null;
		});
	}

	/** The game does not tell the client about light that comes this way. */
	private void lighten() {
		stage.server(player -> {
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					var chunk = new net.minecraft.world.level.ChunkPos((END.getX() >> 4) + x, (END.getZ() >> 4) + z);
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundLightUpdatePacket(chunk, player.level().getLightEngine(), null, null));
				}
			}
			return null;
		});
	}

	private void dress() {
		stage.say("effect clear @s");
		stage.say("clear @s");
		String[] bar = {"diamond_pickaxe[enchantments={efficiency:3,unbreaking:3},damage=412]", "iron_sword[damage=61]", "torch 37", "cooked_beef 14", "water_bucket", "cobbled_deepslate 64", "raw_iron 23", "crafting_table 2", "ladder 11"};
		for (int i = 0; i < bar.length; i++) {
			stage.say("item replace entity @s hotbar." + i + " with minecraft:" + bar[i]);
		}
		String[] slots = {"head", "chest", "legs", "feet"};
		String[] worn = {"iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots"};
		for (int i = 0; i < 4; i++) {
			stage.say("item replace entity @s armor." + slots[i] + " with minecraft:" + worn[i] + "[damage=40]");
		}
		stage.say("gamerule minecraft:spawn_mobs false");
		stage.say("gamerule minecraft:spawn_wardens false");
		stage.say("gamerule minecraft:show_advancement_messages false");
		stage.say("advancement grant @s everything");
		stage.say("recipe give @s *");
		stage.say("xp set @s 0 points");
		stage.say("xp set @s 24 levels");
		stage.say("xp set @s 31 points");
		stage.say("kill @e[type=!player,distance=..140]");
	}

	void run() {
		stage.say("gamemode creative");
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f -90 6", ORE.getX() - 1.75, ORE.getY() + 1.0, ORE.getZ() + 0.46));
		stage.say("time set midnight");
		stage.say("weather clear");
		takes.land();
		build();
		dress();
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f -90 6", ORE.getX() - 1.75, ORE.getY() + 1.0, ORE.getZ() + 0.46));
		stage.say("gamemode survival");
		stage.server(player -> {
			player.setHealth(20);
			player.getFoodData().setFoodLevel(17);
			player.getFoodData().setSaturation(0);
			player.resetFallDistance();
			return null;
		});
		stage.game(() -> {
			Minecraft game = Minecraft.getInstance();
			game.options.setCameraType(CameraType.FIRST_PERSON);
			game.options.fov().set(Dig.number("DIG_FOV", 84));
			game.getWindow().setGuiScale(Dig.number("DIG_GUI", 2));
			game.player.getInventory().setSelectedSlot(0);
			if (game.gui.hud.isHidden()) {
				game.gui.hud.toggle();
			}
			Eye.now = null;
		});
		takes.land();
		for (int i = 0; i < 160; i++) { // until the names and the notes are gone
			stage.tick();
			Stage.nap(20);
			if (i == 20) {
				lighten();
			}
		}
		stage.game(() -> {
			Minecraft.getInstance().gui.toastManager().clear();
			Minecraft.getInstance().gui.hud.getChat().clearMessages(true);
		});
		stage.ticks(4);
		hand = new Hand(5, -90, 6);
		film = new Film(stage, "dig");
		film.mouse = this::mouse;
		film.roll(Dig.number("DIG_SECONDS", 12), this::play);
		stage.game(this::rests);
		film.end();
	}

	private void mouse(double t) {
		double wide = fear * (0.7 * Math.sin(t * 5.1) + 0.5 * Math.sin(t * 8.7 + 1) + 0.3 * Math.sin(t * 14.3 + 2));
		double high = fear * (0.6 * Math.sin(t * 4.3 + 3) + 0.5 * Math.sin(t * 9.9 + 5) + 0.3 * Math.sin(t * 15.1));
		double[] to = hand.at(t, wantsYaw, wantsPitch);
		LocalPlayer me = Minecraft.getInstance().player;
		me.setYRot((float) (to[0] + wide));
		me.setXRot((float) Math.clamp(to[1] + high, -89, 89));
	}

	private void look(double yaw, double pitch) {
		wantsYaw = yaw;
		wantsPitch = pitch;
	}

	private void play(double t) {
		Minecraft game = Minecraft.getInstance();
		LocalPlayer me = game.player;
		Options keys = game.options;
		ears.hear(film::note);
		boolean on = false;
		digs = false;
		if (Double.isNaN(fell)) {
			BlockPos high = ORE.above(2);
			BlockPos low = ORE.above(1);
			if (!game.level.getBlockState(high).isAir()) {
				look(-90, 8);
				digs = true;
			} else if (!game.level.getBlockState(low).isAir()) {
				look(-91, 36);
				digs = true;
			} else if (Double.isNaN(walks)) {
				walks = t;
				film.note("diamonds");
			} else if (t < walks + 0.42) {
				look(-88, 47); // there they are
			} else {
				double off = ORE.getX() + 0.5 - me.getX();
				on = off > 0.12;
				look(-90, off > 0.75 ? 62 : 87);
				digs = off < 0.3 && me.getXRot() > 80;
			}
			if (me.fallDistance > 0.1 || me.getY() < ORE.getY() + 0.9) {
				fell = t;
				film.per = 6;
				film.note("falls");
			}
		} else if (Double.isNaN(hit)) {
			double since = t - fell;
			fear = 1.1;
			look(since < 0.7 ? -90 : -86, since < 0.2 ? 80 : since < 0.95 ? 22 : 58);
			if (me.onGround()) {
				hit = t;
				film.per = 3;
				film.note("lands");
				me.tickCount = 800 - 39; // the darkness comes and goes every four seconds: blackest as the warden begins to climb out, and again as he roars
			}
		} else {
			after(t - hit, me);
		}
		if (digs) {
			dig(game, me);
		} else {
			game.gameMode.stopDestroyBlock();
		}
		keys.keyUp.setDown(on);
	}

	private int stepped;

	private boolean once(double since, double at, int step) {
		if (since >= at && stepped < step) {
			stepped = step;
			return true;
		}
		return false;
	}

	/** What the city does, and where he looks. */
	private void after(double since, LocalPlayer me) {
		fear = since < 1 ? 0.5 : 1.0;
		look(-90, since < 0.3 ? 40 : -9);
		if (since > 1.0) {
			look(-76, 24); // the shrieker
		}
		Warden warden = Minecraft.getInstance().level.getEntitiesOfClass(Warden.class, me.getBoundingBox().inflate(30)).stream().findFirst().orElse(null);
		if (warden != null) {
			warden.emergeAnimationState.fastForward(2, 1);
			warden.setYRot(-90); // he faces him all the time
			warden.yRotO = warden.yBodyRot = warden.yBodyRotO = warden.yHeadRot = warden.yHeadRotO = -90;
		}
		if (since > 1.7) {
			look(-90, 6); // something is behind him
			fear = 1.5;
		}
		if (since > 2.75) {
			look(-52, 9); // he does not dare to
		}
		if (since > 3.75) {
			look(35, 4);
		}
		if (since > 3.95 && warden != null) {
			fear = 1.0;
			Vec3 way = warden.position().add(0, 1.9, 0).subtract(me.getEyePosition());
			look(Math.toDegrees(Math.atan2(-way.x, way.z)), -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		}
		if (once(since, 0.75, 1)) {
			later(player -> {
				BlockState state = player.level().getBlockState(SENSOR);
				((SculkSensorBlock) state.getBlock()).activate(player, player.level(), SENSOR, state, 15, 1);
			});
		} else if (once(since, 0.95, 2)) {
			film.note("shriek");
			later(player -> {
				ServerLevel level = player.level();
				level.setBlock(SHRIEKER, level.getBlockState(SHRIEKER).setValue(SculkShriekerBlock.SHRIEKING, true), 2);
				level.scheduleTick(SHRIEKER, Blocks.SCULK_SHRIEKER, 90);
				level.levelEvent(3007, SHRIEKER, 0);
				player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 260, 0, false, false));
			});
		} else if (once(since, COMES, 3)) {
			film.note("warden");
			later(player -> {
				Warden comes = EntityTypes.WARDEN.create(player.level(), EntitySpawnReason.TRIGGERED);
				comes.snapTo(WARDEN.x, WARDEN.y, WARDEN.z, -90, 0);
				comes.setYBodyRot(-90);
				comes.setYHeadRot(-90);
				comes.finalizeSpawn(player.level(), player.level().getCurrentDifficultyAt(comes.blockPosition()), EntitySpawnReason.TRIGGERED, null);
				player.level().addFreshEntity(comes);
			});
		} else if (once(since, COMES + 2.95, 4)) {
			film.note("roar");
			later(player -> player.level().getEntitiesOfClass(Warden.class, player.getBoundingBox().inflate(30)).forEach(w -> {
				w.setNoAi(true);
				w.setPose(Pose.ROARING);
			}));
		} else if (once(since, COMES + 2.95 + 1.05, 5)) {
			later(player -> player.level().playSound(null, WARDEN.x, WARDEN.y + 2, WARDEN.z, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3, 1));
		}
	}

	private void later(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> what) {
		stage.soon(what);
	}

	private static void dig(Minecraft game, LocalPlayer me) {
		if (me.pick(me.blockInteractionRange(), 1, false) instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
			if (game.gameMode.continueDestroyBlock(block.getBlockPos(), block.getDirection())) {
				me.swing(InteractionHand.MAIN_HAND, me.getMainHandItem().getAttackAnimation(), false);
			}
		}
	}

	private void rests() {
		Options keys = Minecraft.getInstance().options;
		for (KeyMapping key : List.of(keys.keyUp, keys.keyDown)) {
			key.setDown(false);
		}
	}
}
