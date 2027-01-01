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
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The boss comes out of the floor. He builds an iron golem as fast as he can, gives it two punches so that it goes and fights, looks at the boss, and when
 * he looks round again the golem is four blocks of iron and a pumpkin.
 * He has nothing but a mouse and keys; he clicks when what he wants is under the cross.
 */
final class BacksOut {
	private static final int X = 649, Y = 64, Z = 811;
	/** The middle of the four blocks. Its arms go along z: so the golem, which always looks south at first, looks at the boss. */
	private static final BlockPos FOOT = new BlockPos(X + 3, Y, Z + 1), BODY = FOOT.above(), HEAD = BODY.above();
	private static final Vec3 BOSS = new Vec3(X - 0.5, Y, Z + 13.5);

	/** Something to click on, with what in his hand, and from where. */
	private record Step(int slot, BlockPos on, Direction side, Vec3 look, double z, boolean jumps) {
	}

	private static final Step[] STEPS = {
		new Step(0, FOOT.below(), Direction.UP, new Vec3(X + 3.4, Y, Z + 1.5), Z - 0.5, false),
		new Step(0, FOOT, Direction.UP, new Vec3(X + 3.35, Y + 1, Z + 1.5), Z - 0.5, false),
		new Step(0, BODY, Direction.NORTH, new Vec3(X + 3.35, Y + 1.5, Z + 1), Z - 0.5, false),
		new Step(0, BODY, Direction.SOUTH, new Vec3(X + 3.35, Y + 1.5, Z + 2), Z + 2.7, false),
		new Step(1, BODY, Direction.UP, new Vec3(X + 3.5, Y + 2, Z + 1.5), Z + 2.7, true)
	};

	private final Stage stage;
	private final Ears ears = new Ears();
	private Film film;
	private Human me;
	private int step, punches;
	private double next, made = 99, punched = 99, away = 99, back = 99;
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
		stage.say(String.format(Locale.ROOT, "tp @s %d %d %.1f 0 -4", X, Y, Z - 0.5));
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
			boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2);
			try { // it only walks: nothing that it throws shall hit the golem or him
				var rest = OilGolem.class.getDeclaredField("rest");
				rest.setAccessible(true);
				rest.setInt(boss, 400);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			player.level().addFreshEntity(boss);
		});
		while (film.now() < Math.min(14, back + 2.2)) {
			film.roll(0.05, this::plays);
		}
		System.out.printf(Locale.ROOT, "[film] made %.2f punched %.2f away %.2f back %.2f%n", made, punched, away, back);
		film.end();
	}

	private static LocalPlayer he() {
		return Minecraft.getInstance().player;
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

	private void sees(Vec3 what) {
		sees(he().getEyePosition(), what);
	}

	private void sees(Vec3 from, Vec3 what) {
		me.look(Math.toDegrees(Math.atan2(-(what.x - from.x), what.z - from.z)), -Math.toDegrees(Math.atan2(what.y - from.y, Math.hypot(what.x - from.x, what.z - from.z))));
	}

	private void walks(double x, double z) {
		if (Math.hypot(he().getX() - x, he().getZ() - z) > 0.35 && me.left() == 0) {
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
		if (t < 0.95) { // what is that?
			sees(BOSS.add(0, 0.9 + 1.5 * t, 0));
		} else if (step < STEPS.length) {
			jump = builds(t);
		} else if (made == 99) {
			if (golem != null) {
				made = t;
				next = t + 0.42;
			}
		} else if (punches < 2) {
			sees(Vec3.atBottomCenterOf(FOOT).add(-0.5, 1.75, 0));
			walks(X + 0.8, Z + 2.2);
			if (t >= next && Minecraft.getInstance().hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof IronGolem) {
				click(keys.keyAttack);
				film.note("punch");
				next = t + 0.5;
				if (++punches == 2) {
					punched = t;
				}
			}
		} else if (t < punched + 0.45) {
			sees(Vec3.atBottomCenterOf(FOOT).add(-0.5, 1.9, 0));
		} else if (back == 99) {
			Entity seen = Minecraft.getInstance().level.getEntity(boss.getId());
			sees(seen.position().add(0.7, 2.9, 0));
			walks(X - 1.8, Z + 1.7); // better not too near
			if (away == 99 && Math.abs(Mth.wrapDegrees(he().getYRot() + 90)) > 55) {
				away = t;
			}
			if (away != 99 && t >= away + 0.85) {
				stage.soon(player -> backsOut(player.level()));
				film.note("backs out");
				back = t + 0.3;
			}
		} else if (t >= back) {
			sees(Vec3.atCenterOf(BODY).add(-0.5, 0.05, 0));
		}
		LocalPlayer who = he();
		me.keys(who.getX(), who.getZ(), who.getYRot(), Math.hypot(who.getX() - who.xo, who.getZ() - who.zo));
		keys.keyUp.setDown(me.forward);
		keys.keyLeft.setDown(me.strafe < 0);
		keys.keyRight.setDown(me.strafe > 0);
		keys.keyJump.setDown(jump);
		stage.soon(player -> lives(player.level()));
	}

	/** True when he has to jump to see where it goes. */
	private boolean builds(double t) {
		Step now = STEPS[step];
		he().getInventory().setSelectedSlot(now.slot);
		me.closely = true;
		Vec3 eye = he().getEyePosition();
		sees(now.jumps ? new Vec3(eye.x, Y + 2.8, eye.z) : eye, now.look); // he looks already where it will be when he is up there
		if (now.side == Direction.SOUTH && eye.z < Z + 2.1) { // on his way round he keeps his eyes on it
			sees(new Vec3(X + 3, Y + 1.3, Z + 1.5));
		}
		walks(X + 0.2, now.z);
		boolean high = !now.jumps || eye.y > Y + 2.45 && he().getDeltaMovement().y > -0.1;
		if (t >= next && high && Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(now.on) && hit.getDirection() == now.side) {
			click(Minecraft.getInstance().options.keyUse);
			next = t + 0.1;
			if (++step < STEPS.length && STEPS[step].slot != now.slot) {
				next += 0.05;
			}
		}
		return now.jumps && t >= next - 0.15 && he().onGround();
	}

	/** What the golem has in mind: it looks at him, and after the punches at the one it ought to fight. */
	private void lives(ServerLevel level) {
		if (golem == null) {
			for (IronGolem one : level.getEntitiesOfClass(IronGolem.class, new net.minecraft.world.phys.AABB(FOOT).inflate(1.5))) {
				one.goalSelector.removeAllGoals(g -> true);
				one.targetSelector.removeAllGoals(g -> true);
				golem = one;
			}
		} else if (golem.isAlive()) {
			if (punched == 99) {
				golem.getLookControl().setLookAt(level.players().getFirst(), 30, 30);
			} else if (boss != null) {
				golem.getLookControl().setLookAt(boss.getX(), boss.getY() + 4, boss.getZ(), 9, 20);
			}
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
