package com.oilfilm;

import com.babyoil.BabyOil;
import com.babyoil.OilGolem;
import java.util.Locale;
import java.util.Random;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * He comes running. The boss breaks out of the floor in front of him; he runs past the place where he builds an iron golem, points at the boss with two
 * punches, and when he looks round again the golem is four blocks of iron and a pumpkin.
 * He has nothing but a mouse and keys; he clicks when what he wants is under the cross.
 */
final class BacksOut {
	private static final int X = 649, Y = 64, Z = 811;
	/** The middle of the four blocks. Its arms go along z: so the golem, which always looks south at first, looks at the boss. */
	private static final BlockPos FOOT = new BlockPos(X + 3, Y, Z + 1), BODY = FOOT.above(), HEAD = BODY.above();
	private static final Vec3 BOSS = new Vec3(X - 0.5, Y, Z + 13);

	private static final Vec3 START = new Vec3(X - 0.6, Y, Z - 5.8);
	private static final float AHEAD = -3;
	/** When it comes. */
	private static final double RISES = 0.25;

	/** Something to click on, with what in his hand. */
	private record Step(int slot, BlockPos on, Direction side, Vec3 look, boolean jumps) {
	}

	private static final Step[] STEPS = {
		new Step(1, FOOT.below(), Direction.UP, new Vec3(X + 3.4, Y, Z + 1.5), false),
		new Step(1, FOOT, Direction.UP, new Vec3(X + 3.35, Y + 1, Z + 1.5), false),
		new Step(1, BODY, Direction.NORTH, new Vec3(X + 3.35, Y + 1.5, Z + 1), false),
		new Step(1, BODY, Direction.SOUTH, new Vec3(X + 3.35, Y + 1.5, Z + 2), true),
		new Step(2, BODY, Direction.UP, new Vec3(X + 3.5, Y + 2, Z + 1.5), true)
	};

	private final Stage stage;
	private final Ears ears = new Ears();
	private Film film;
	private final Random random = new Random(Main.number("FILM_HAND", 3));
	private Hand hand;
	private Vec3 aim = Vec3.ZERO;
	/** What he does now, and since when. */
	private Part part = Part.RUNS;
	private double since;
	private int step, punches;
	private double next, rose = 99;
	/** Which way he holds his keys: -1, 0 or 1 to the front and to the right; and for how many ticks more at least. */
	private int front, right, held;
	private IronGolem golem;
	private OilGolem boss;

	private enum Part {
		RUNS, STARTLED, BUILDS, SEES, POINTS, TURNS, STARES
	}

	BacksOut(Stage stage) {
		this.stage = stage;
	}

	void run() {
		for (String rule : new String[] {"spawn_mobs", "advance_time", "advance_weather", "show_advancement_messages"}) {
			stage.say("gamerule minecraft:" + rule + " false");
		}
		stage.say("weather clear");
		stage.say("time set " + Main.word("FILM_TIME", "3000"));
		stage.say("gamemode creative");
		stage.say(String.format(Locale.ROOT, "tp @s %.2f %d %.2f %.1f 6", START.x, Y, START.z, AHEAD));
		stage.ticks(40);
		stage.server(player -> {
			ServerLevel level = player.level();
			for (BlockPos at : BlockPos.betweenClosed(X - 2, Y, Z - 2, X + 5, Y + 1, Z + 5)) { // one cannot build in high grass
				if (level.getBlockState(at).is(Blocks.SHORT_GRASS) || level.getBlockState(at).is(Blocks.TALL_GRASS)) {
					level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
			}
			level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(120)).stream().filter(m -> m.isBaby() || m.distanceTo(player) < 24).forEach(Entity::discard);
			return null;
		});
		stage.say("babyoil stage 3"); // everything else has happened already
		stage.say("babyoil turn @e[type=!player]");
		stage.say("babyoil speed 0");
		stage.say("weather clear");
		stage.say("gamemode survival");
		stage.say("clear @s");
		String[] carries = {"iron_sword[damage=61]", "iron_block 5", "carved_pumpkin 1", "iron_pickaxe[damage=143]", "stone_axe[damage=52]", "cobblestone 47", "torch 23", "bread 6", "water_bucket"};
		for (int i = 0; i < carries.length; i++) {
			stage.say("item replace entity @s hotbar." + i + " with " + carries[i]);
		}
		for (String wears : new String[] {"head with iron_helmet[damage=70]", "chest with iron_chestplate[damage=90]", "legs with iron_leggings[damage=80]", "feet with iron_boots[damage=60]"}) {
			stage.say("item replace entity @s armor." + wears);
		}
		stage.say("experience set @s 17 levels");
		stage.say("experience set @s 21 points");
		stage.server(player -> { // he has been out for a while
			player.setHealth(15);
			player.getFoodData().setFoodLevel(15);
			player.getFoodData().setSaturation(0);
			return null;
		});
		hand = new Hand(Main.number("FILM_HAND", 3), () -> new double[] {AHEAD, 6});
		film = new Film(stage, "backs_out");
		film.mouse = this::mouse;
		stage.game(() -> {
			mouse(0);
			he().getInventory().setSelectedSlot(0);
			Options options = Minecraft.getInstance().options;
			options.hideGui = false;
			options.setCameraType(CameraType.FIRST_PERSON);
			Eye.zoom = 68;
			Minecraft.getInstance().gui.getChat().clearMessages(true);
		});
		stage.ticks(60);
		Main.land(stage);
		stage.game(() -> Minecraft.getInstance().gui.getChat().clearMessages(true));
		while (part != Part.STARES || film.now() < since + 1.35) {
			film.roll(0.05, this::plays);
			if (film.now() > 12) {
				System.out.println("[film] FAILED in " + part + " " + step);
				break;
			}
		}
		film.end();
	}

	private static LocalPlayer he() {
		return Minecraft.getInstance().player;
	}

	private void mouse(double t) {
		LocalPlayer who = he();
		double[] to = hand.at(t);
		who.setYRot((float) to[0]);
		who.setXRot((float) to[1]);
		who.yRotO = who.getYRot();
		who.xRotO = who.getXRot();
		who.yHeadRot = who.yHeadRotO = who.getYRot();
	}

	/** Yaw and pitch to what he has his eye on. */
	private double[] way() {
		Vec3 from = he().getEyePosition();
		return new double[] {Math.toDegrees(Math.atan2(-(aim.x - from.x), aim.z - from.z)), -Math.toDegrees(Math.atan2(aim.y - from.y, Math.hypot(aim.x - from.x, aim.z - from.z)))};
	}

	private void looks(double t, int most, Vec3 at) {
		aim = at;
		hand.look(t, most, this::way);
	}

	private void now(Part what, double t) {
		part = what;
		since = t;
		film.note("part\t" + what);
	}

	/** Holds the keys that bring him there, and does not change them all the time. */
	private void goes(double x, double z, double near) {
		if (held-- > 0) {
			return;
		}
		double dx = x - he().getX(), dz = z - he().getZ();
		int f = 0, r = 0;
		if (Math.hypot(dx, dz) > near) {
			double rel = Math.toRadians(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - he().getYRot()));
			f = (int) Math.round(Math.cos(rel) * 1.2);
			r = (int) Math.round(Math.sin(rel) * 1.2);
		}
		if (f != front || r != right) {
			front = f;
			right = r;
			held = 2 + random.nextInt(3);
		}
	}

	private static void click(KeyMapping key) {
		KeyMapping.click(key.getKey());
	}

	private void plays(double t) {
		ears.hear(film::note);
		Options keys = Minecraft.getInstance().options;
		Minecraft.getInstance().getToastManager().clear();
		double lasted = t - since;
		boolean jump = false, sprint = false;
		if (rose == 99 && t >= RISES - 1e-6) {
			rose = t;
			stage.soon(player -> rises(player.level()));
		}
		switch (part) {
			case RUNS -> {
				if (t == 0) {
					hand.runs(0, 1);
				}
				front = 1;
				jump = sprint = true;
				if (t >= RISES + 0.25) { // so long it takes until he understands
					looks(t, 5, BOSS.add(0, 1.3, 0));
					now(Part.STARTLED, t);
				}
			}
			case STARTLED -> { // off the keys, for a moment
				front = lasted < 0.1 ? 1 : 0;
				aim = BOSS.add(0, 1.3 + lasted * 2, 0);
				if (lasted >= 0.4) {
					he().getInventory().setSelectedSlot(1);
					hand.stands(t, 0.6);
					stage.soon(player -> player.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.14)); // now he is in a hurry
					looks(t, 5, STEPS[0].look);
					now(Part.BUILDS, t);
				}
			}
			case BUILDS -> jump = builds(t);
			case SEES -> { // there it is
				goes(X - 0.6, Z + 2.6, 0.5);
				if (golem != null && lasted >= 0.5) {
					looks(t, 8, BOSS.add(0, 2.9, 0));
					now(Part.POINTS, t);
				}
			}
			case POINTS -> { // that one!
				goes(X - 2, Z + 1.7, 0.6);
				Entity seen = Minecraft.getInstance().level.getEntity(boss.getId());
				aim = seen.position().add(0, 2.9, 0);
				if (punches < 2 ? hand.arrived(t + 0.1) && t >= next : t >= next) {
					if (punches == 2) {
						looks(t, 8, Vec3.atCenterOf(BODY).add(-0.5, -0.1, 0));
						now(Part.TURNS, t);
						break;
					}
					punch();
					film.note("punch");
					next = t + (++punches == 2 ? 0.3 : 0.25);
					if (punches == 2) {
						stage.soon(player -> backsOut(player.level()));
					}
				}
			}
			case TURNS -> {
				goes(X - 2, Z + 1.7, 0.6);
				if (hand.arrived(t)) {
					now(Part.STARES, t);
					hand.stands(t, 1);
				}
			}
			case STARES -> { // he cannot believe it
				front = right = 0;
				if (lasted > 0.42 && lasted < 0.47) {
					looks(t, 7, Vec3.atCenterOf(HEAD).add(-0.5, -0.1, 0));
				}
				if (lasted > 0.55 && lasted < 0.72) {
					front = 1;
				}
			}
		}
		keys.keyUp.setDown(front > 0);
		keys.keyDown.setDown(front < 0);
		keys.keyLeft.setDown(right < 0);
		keys.keyRight.setDown(right > 0);
		keys.keySprint.setDown(sprint);
		keys.keyJump.setDown(jump);
		stage.soon(player -> lives(player.level()));
	}

	/** Somebody who waves his arm about does not wait until the game allows him the next blow. */
	private static void punch() {
		try {
			var miss = Minecraft.class.getDeclaredField("missTime");
			miss.setAccessible(true);
			miss.setInt(Minecraft.getInstance(), 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		click(Minecraft.getInstance().options.keyAttack);
	}

	private void rises(ServerLevel level) {
		boss = BabyOil.GOLEM.create(level, EntitySpawnReason.EVENT);
		boss.snapTo(BOSS.x, BOSS.y, BOSS.z, 180, 0);
		boss.setYHeadRot(180);
		boss.setYBodyRot(180);
		boss.setPersistenceRequired();
		boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
		try { // it stands there and looks at him: nothing that it throws shall hit the golem or him
			var rest = OilGolem.class.getDeclaredField("rest");
			rest.setAccessible(true);
			rest.setInt(boss, 400);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		level.addFreshEntity(boss);
	}

	/** He does not stop for it. True when he jumps: only from up there he sees where the head goes. */
	private boolean builds(double t) {
		Step now = STEPS[step];
		if (t >= next - 0.06) { // not before the last one is out of his hand
			he().getInventory().setSelectedSlot(now.slot);
		}
		goes(X + 0.1, step < 2 ? Z - 0.4 : step == 2 ? Z + 0.1 : Z + 2.9, 0.3);
		if (t >= next && he().pick(4.5, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(now.on) && hit.getDirection() == now.side) {
			click(Minecraft.getInstance().options.keyUse);
			film.note("block");
			next = t + 0.1 + 0.05 * random.nextInt(2);
			if (++step == STEPS.length) {
				looks(t, 6, Vec3.atBottomCenterOf(FOOT).add(0, 2, 0));
				now(Part.SEES, t);
				stage.soon(player -> player.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1));
				return false;
			}
			looks(t, 4, STEPS[step].look);
		} else if (hand.arrived(t - 0.1) && (step != 3 || he().getZ() > Z + 2.3) && (!now.jumps || step == 3 || he().getEyeY() > Y + 2.5)) { // missed it: once more
			looks(t, 3, now.look);
		}
		return now.jumps && he().getZ() > Z + 1 && he().onGround();
	}

	/** What the golem has in mind: it looks at him. */
	private void lives(ServerLevel level) {
		if (golem == null) {
			for (IronGolem one : level.getEntitiesOfClass(IronGolem.class, new net.minecraft.world.phys.AABB(FOOT).inflate(1.5))) {
				one.goalSelector.removeAllGoals(g -> true);
				one.targetSelector.removeAllGoals(g -> true);
				golem = one;
			}
		} else if (golem.isAlive()) {
			golem.getLookControl().setLookAt(level.players().getFirst(), 30, 30);
		}
	}

	/** It is what it was before. One hears it. */
	private void backsOut(ServerLevel level) {
		if (golem != null) {
			golem.discard();
		}
		level.setBlock(HEAD, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
		for (BlockPos at : new BlockPos[] {FOOT, BODY, BODY.north(), BODY.south()}) {
			level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
		}
		level.playSound(null, BODY, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 0.8f);
	}
}
