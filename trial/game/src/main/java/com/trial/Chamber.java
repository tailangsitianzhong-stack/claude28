package com.trial;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Digs straight down, falls into the hall of a trial chamber, walks a few steps, and a spawner wakes up. */
final class Chamber {
	/** The block that he stands on at first, and how many there are before the ceiling is through. */
	private static final BlockPos TOP = new BlockPos(-1049, -5, 140);
	private static final int DEEP = 4;
	private static final BlockPos END = new BlockPos(-1049, -18, 140);
	private static final BlockPos SPAWNER = new BlockPos(-1057, -18, 140);
	/** Everybody who comes out of it: who, where, and how he stands. */
	private record Guest(EntityType<? extends Mob> who, double x, double y, double z, boolean small) {
	}

	private static final List<Guest> GUESTS = List.of(
			new Guest(EntityTypes.BREEZE, -1060.2, -16.2, 141.1, false),
			new Guest(EntityTypes.HUSK, -1058.2, -18, 138.5, false),
			new Guest(EntityTypes.STRAY, -1058.6, -18, 142.5, false),
			new Guest(EntityTypes.BOGGED, -1060.0, -18, 139.6, false),
			new Guest(EntityTypes.SPIDER, -1056.0, -18, 142.2, false),
			new Guest(EntityTypes.ZOMBIE, -1056.5, -17, 140.5, true));

	private final Stage stage;
	private final Takes takes;
	private final Ears ears = new Ears();
	private Film film;
	private Hand hand;
	private double wantsYaw = 90, wantsPitch = 80;
	/** Trembles more when he is afraid. */
	private double fear = 0.35;
	private boolean digs;
	private double fell = Double.NaN, hit = Double.NaN;

	Chamber(Stage stage, Takes takes) {
		this.stage = stage;
		this.takes = takes;
	}

	private void build() {
		stage.server(player -> {
			ServerLevel level = player.level();
			BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
			for (BlockPos pos : BlockPos.betweenClosed(TOP.offset(-3, -DEEP + 2, -3), TOP.offset(3, 5, 3))) {
				if (!level.getBlockState(pos).is(Blocks.DEEPSLATE)) {
					level.setBlock(pos, rock, 2 | 16);
				}
			}
			for (int y = 1; y <= 4; y++) {
				level.setBlock(TOP.above(y), Blocks.AIR.defaultBlockState(), 2);
			}
			for (int y : new int[] {1, 2, 3, 4}) {
				level.setBlock(TOP.above(y), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 2);
			}
			// the way to the spawner is free
			for (BlockPos pos : BlockPos.betweenClosed(-1062, -18, 137, -1047, -14, 143)) {
				if (!pos.equals(SPAWNER) && !level.getBlockState(pos).isAir()) {
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
			}
			for (BlockPos pos : List.of(END.offset(-2, 5, 0), END.offset(-7, 5, -2), END.offset(-7, 5, 2), END.offset(-13, 4, 0))) {
				level.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, Trial.number("TRIAL_LIGHT", 11)), 2);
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
		String[] bar = {"netherite_pickaxe[enchantments={efficiency:5,unbreaking:3},damage=212]", "diamond_sword[damage=61]", "torch 37", "cooked_beef 14", "water_bucket", "cobbled_deepslate 64", "raw_iron 23", "crafting_table 2", "ladder 11"};
		for (int i = 0; i < bar.length; i++) {
			stage.say("item replace entity @s hotbar." + i + " with minecraft:" + bar[i]);
		}
		stage.say("gamerule minecraft:spawn_mobs false");
		stage.say("gamerule minecraft:show_advancement_messages false");
		stage.say("advancement grant @s everything");
		stage.say("recipe give @s *");
		stage.say("xp set @s 0 points");
		stage.say("xp set @s 24 levels");
		stage.say("xp set @s 31 points");
		stage.say("kill @e[type=!player,distance=..90]");
	}

	void run() {
		stage.say("gamemode creative");
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 90 80", TOP.getX() + 0.5, TOP.getY() + 1.0, TOP.getZ() + 0.5));
		stage.say("time set noon");
		stage.say("weather clear");
		takes.land();
		build();
		dress();
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %.2f %.2f 90 80", TOP.getX() + 0.5, TOP.getY() + 1.0, TOP.getZ() + 0.5));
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
			game.options.fov().set(Trial.number("TRIAL_FOV", 84));
			game.getWindow().setGuiScale(Trial.number("TRIAL_GUI", 2));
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
		hand = new Hand(5, 90, 80);
		film = new Film(stage, "trial");
		film.mouse = this::mouse;
		film.roll(Trial.number("TRIAL_SECONDS", 5), this::play);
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
			look(90 + 5 * Math.sin(t * 3), 84);
			fear = 0.5;
			digs = me.getY() > TOP.getY() - DEEP + 1.4;
			boolean open = game.level.getBlockState(TOP.below(DEEP - 1)).isAir();
			if (open) {
				fell = t;
				film.per = 6;
				film.note("falls");
			}
		} else if (Double.isNaN(hit)) {
			double since = t - fell;
			fear = 1.1;
			look(90, since < 0.35 ? 80 : since < 0.95 ? 30 : 48);
			if (me.onGround() && me.getY() < END.getY() + 1) {
				hit = t;
				film.per = 3;
				film.note("lands");
			}
		} else {
			double since = t - hit;
			fear = 0.45;
			look(since < 0.5 ? 94 : 90, since < 0.12 ? 44 : 4);
			on = since > 0.22 && since < 1.0;
			if (once(since, WAKES, 1)) {
				film.note("wakes");
				later(player -> {
					ServerLevel level = player.level();
					level.setBlock(SPAWNER, level.getBlockState(SPAWNER).setValue(TrialSpawnerBlock.STATE, TrialSpawnerState.ACTIVE), 2);
					level.levelEvent(3013, SPAWNER, 1);
				});
			} else if (once(since, WAKES + 0.30, 2)) {
				film.note("mobs");
				later(this::guests);
			}
			if (since > WAKES + 0.5) {
				look(90, 5);
				fear = 1.4;
			}
		}
		if (digs) {
			dig(game, me);
		} else {
			game.gameMode.stopDestroyBlock();
		}
		keys.keyUp.setDown(on);
	}

	/** When the spawner sees him, in seconds after the fall. */
	private static final double WAKES = 0.64;

	private void guests(ServerPlayer player) {
		ServerLevel level = player.level();
		for (Guest guest : GUESTS) {
			Mob mob = guest.who.create(level, EntitySpawnReason.TRIAL_SPAWNER);
			float yaw = (float) Math.toDegrees(Math.atan2(-(player.getX() - guest.x), player.getZ() - guest.z));
			mob.snapTo(guest.x, guest.y, guest.z, yaw, 0);
			mob.setYBodyRot(yaw);
			mob.setYHeadRot(yaw);
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.TRIAL_SPAWNER, null);
			if (mob instanceof Zombie zombie) {
				zombie.setBaby(guest.small);
			}
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				if (slot != EquipmentSlot.MAINHAND) {
					mob.setItemSlot(slot, ItemStack.EMPTY);
				}
			}
			mob.setNoAi(true);
			level.addFreshEntity(mob);
			level.levelEvent(3012, mob.blockPosition(), 0);
		}
	}

	private int stepped;

	private boolean once(double since, double at, int step) {
		if (since >= at && stepped < step) {
			stepped = step;
			return true;
		}
		return false;
	}

	private void later(java.util.function.Consumer<ServerPlayer> what) {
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
