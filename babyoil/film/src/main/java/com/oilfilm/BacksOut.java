package com.oilfilm;

import com.babyoil.BabyOil;
import com.babyoil.OilGolem;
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
 * The boss comes out of the floor. He builds an iron golem as fast as he can, punches twice towards the boss so that it knows whom to fight, and when he
 * looks round again the golem is four blocks of iron and a pumpkin.
 * He has nothing but a mouse and keys; he clicks when what he wants is under the cross.
 */
final class BacksOut {
	private static final int X = 649, Y = 64, Z = 811;
	/** The middle of the four blocks. Its arms go along z: so the golem, which always looks south at first, looks at the boss. */
	private static final BlockPos FOOT = new BlockPos(X + 3, Y, Z + 1), BODY = FOOT.above(), HEAD = BODY.above();
	private static final Vec3 BOSS = new Vec3(X - 0.5, Y, Z + 17.5);

	/** Something to click on, with what in his hand. */
	private record Step(int slot, BlockPos on, Direction side, Vec3 look, boolean jumps) {
	}

	private static final Step[] STEPS = {
		new Step(0, FOOT.below(), Direction.UP, new Vec3(X + 3.4, Y, Z + 1.5), false),
		new Step(0, FOOT, Direction.UP, new Vec3(X + 3.35, Y + 1, Z + 1.5), false),
		new Step(0, BODY, Direction.NORTH, new Vec3(X + 3.35, Y + 1.5, Z + 1), false),
		new Step(0, BODY, Direction.SOUTH, new Vec3(X + 3.35, Y + 1.5, Z + 2), true),
		new Step(1, BODY, Direction.UP, new Vec3(X + 3.5, Y + 2, Z + 1.5), true)
	};

	private final Stage stage;
	private final Ears ears = new Ears();
	private Film film;
	private Human me;
	private int step, punches;
	/** While he builds: where the mouse came from, and since when it goes to the next block. */
	private double fromYaw, fromPitch, since = -1;
	private double next, made = 99, punched = 99, back = 99;
	private IronGolem golem;
	private OilGolem boss;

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
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %.1f 0 -4", X, Y, Z + 0.1));
		stage.ticks(40);
		stage.server(player -> {
			ServerLevel level = player.level();
			for (BlockPos at : BlockPos.betweenClosed(X - 9, Y - 1, Z - 6, X + 14, Y + 3, Z + 24)) { // no grass before the eyes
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
		stage.say("item replace entity @s hotbar.0 with iron_block 4");
		stage.say("item replace entity @s hotbar.1 with carved_pumpkin 1");
		stage.say("attribute @s minecraft:movement_speed base set 0.2"); // he is in a hurry
		me = new Human(Main.number("FILM_HAND", 3), 0, -4);
		film = new Film(stage, "backs_out");
		film.mouse = this::hand;
		stage.game(() -> {
			hand(0);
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
		film.roll(0.05, this::plays);
		stage.soon(player -> {
			boss = BabyOil.GOLEM.create(player.level(), EntitySpawnReason.EVENT);
			boss.snapTo(BOSS.x, BOSS.y, BOSS.z, 180, 0);
			boss.setYHeadRot(180);
			boss.setYBodyRot(180);
			boss.setPersistenceRequired();
			boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.14);
			try { // it only walks: nothing that it throws shall hit the golem or him
				var rest = OilGolem.class.getDeclaredField("rest");
				rest.setAccessible(true);
				rest.setInt(boss, 400);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			player.level().addFreshEntity(boss);
		});
		while (film.now() < Math.min(14, back + 1.9)) {
			film.roll(0.05, this::plays);
		}
		System.out.printf(Locale.ROOT, "[film] made %.2f punched %.2f back %.2f%n", made, punched, back);
		film.end();
	}

	private static LocalPlayer he() {
		return Minecraft.getInstance().player;
	}

	private void hand(double t) {
		LocalPlayer who = he();
		double[] to = me.at(t);
		if (since >= 0 && step < STEPS.length) { // he has done this a thousand times: straight from one to the next
			double p = Math.clamp((t - since) / (step == 0 ? 0.2 : 0.12), 0, 1), part = p * p * (3 - 2 * p);
			double[] way = way(STEPS[step].look);
			to = new double[] {fromYaw + Mth.wrapDegrees(way[0] - fromYaw) * part, fromPitch + (way[1] - fromPitch) * part};
		}
		who.setYRot((float) to[0]);
		who.setXRot((float) to[1]);
		who.yRotO = who.getYRot();
		who.xRotO = who.getXRot();
		who.yHeadRot = who.yHeadRotO = who.getYRot();
	}

	private static double[] way(Vec3 what) {
		Vec3 from = he().getEyePosition();
		return new double[] {Math.toDegrees(Math.atan2(-(what.x - from.x), what.z - from.z)), -Math.toDegrees(Math.atan2(what.y - from.y, Math.hypot(what.x - from.x, what.z - from.z)))};
	}

	private void sees(Vec3 what) {
		double[] way = way(what);
		me.look(way[0], way[1]);
	}

	private void walks(double x, double z) {
		if (Math.hypot(he().getX() - x, he().getZ() - z) > 0.7 && me.left() == 0) {
			me.go(new double[] {he().getX(), he().getZ()}, new double[] {x, z});
		}
	}

	private static void click(KeyMapping key) {
		KeyMapping.click(key.getKey());
	}

	private void plays(double t) {
		ears.hear(film::note);
		Options keys = Minecraft.getInstance().options;
		Minecraft.getInstance().getToastManager().clear();
		boolean jump = false;
		if (t < 0.85) { // what is that?
			sees(BOSS.add(0, 0.9 + 1.5 * t, 0));
		} else if (step < STEPS.length) {
			jump = builds(t);
		} else if (golem == null || t < made + 0.65) { // there it is
			if (golem != null && made == 99) {
				made = t;
				stage.soon(player -> player.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.1));
			}
			sees(Vec3.atBottomCenterOf(FOOT).add(-0.5, 1.7, 0));
			walks(X - 1.5, Z + 2);
		} else if (back == 99) { // that one!
			Entity seen = Minecraft.getInstance().level.getEntity(boss.getId());
			sees(seen.position().add(0.4, 2.7, 0));
			walks(X - 2.2, Z + 1.8);
			Vec3 way = seen.position().subtract(he().position());
			double off = Math.abs(Mth.wrapDegrees(he().getYRot() - Math.toDegrees(Math.atan2(-way.x, way.z))));
			if (punches < 2 && off < 5 && t >= next) {
				click(keys.keyAttack);
				film.note("punch");
				next = t + 0.55; // who hits nothing has to wait for half a second
				if (++punches == 2) {
					punched = t;
				}
			}
			if (punches == 2 && t >= punched + 0.2) {
				stage.soon(player -> backsOut(player.level()));
				back = t + 0.25;
			}
		} else if (t >= back) {
			me.go(); // he stands still
			me.closely = true;
			sees(Vec3.atCenterOf(BODY).add(-0.5, 0.05, 0));
		}
		LocalPlayer who = he();
		me.keys(who.getX(), who.getZ(), who.getYRot(), Math.hypot(who.getX() - who.xo, who.getZ() - who.zo));
		keys.keyUp.setDown(me.forward);
		keys.keyLeft.setDown(me.strafe < 0);
		keys.keyRight.setDown(me.strafe > 0 || since >= 0 && step == 3 && who.getZ() < Z + 2.1); // round to the other side
		keys.keyJump.setDown(jump);
		stage.soon(player -> lives(player.level()));
	}

	/** True when he jumps: only from up there he sees where the head goes. */
	private boolean builds(double t) {
		if (since < 0) {
			from(t);
		}
		Step now = STEPS[step];
		he().getInventory().setSelectedSlot(now.slot);
		if (t >= next && he().pick(4.5, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(now.on) && hit.getDirection() == now.side) {
			click(Minecraft.getInstance().options.keyUse);
			next = t + 0.1;
			from(t);
			if (++step == STEPS.length) {
				me = new Human(Main.number("FILM_HAND", 3), he().getYRot(), he().getXRot());
			}
		}
		return now.jumps && he().getZ() > Z + 1 && he().onGround();
	}

	private void from(double t) {
		since = t;
		fromYaw = he().getYRot();
		fromPitch = he().getXRot();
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
