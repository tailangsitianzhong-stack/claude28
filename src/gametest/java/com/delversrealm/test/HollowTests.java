package com.delversrealm.test;

import com.delversrealm.dungeon.Hollow;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.VoidGiant;
import com.delversrealm.enemy.VoidPart;
import com.delversrealm.enemy.VoidTitan;
import com.delversrealm.enemy.VoidTrack;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;

/** The place under the throne: built piece by piece, closed on all sides, and gone again without a trace. */
public class HollowTests {
	/** The dark around the last fight has no gap that anybody fits through, and goes without a trace. */
	@GameTest(maxTicks = 100)
	public void dark(GameTestHelper ctx) {
		ServerLevel level = ctx.getLevel();
		Hollow hollow = new Hollow(level, new BlockPos(-650_000, 0, 0));
		hollow.wall(true);
		var open = new java.util.ArrayDeque<BlockPos>();
		var seen = new java.util.HashSet<BlockPos>();
		open.add(hollow.at(0, 1, 0));
		seen.add(open.peek());
		while (!open.isEmpty()) {
			BlockPos pos = open.poll();
			double away = Math.hypot(pos.getX() - hollow.at(0, 0, 0).getX(), pos.getZ() - hollow.at(0, 0, 0).getZ());
			ctx.assertTrue(away < Hollow.NARROW + 0.5, "a gap in the dark near " + pos.subtract(hollow.at(0, 0, 0)));
			for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos next = pos.relative(side);
				if (!seen.contains(next) && level.getBlockState(next).isAir()) {
					seen.add(next);
					open.add(next);
				}
			}
		}
		ctx.assertTrue(seen.size() > 1200, "room to fight in: " + seen.size());
		for (Vec3 cannon : hollow.cannons()) {
			ctx.assertTrue(level.getBlockState(BlockPos.containing(cannon)).isAir(), "it does not stand in a cannon");
		}
		hollow.wall(false);
		for (BlockPos pos : BlockPos.betweenClosed(hollow.at(-24, 0, -24), hollow.at(24, 26, 24))) {
			ctx.assertTrue(level.getBlockState(pos).isAir(), "left behind at " + pos.subtract(hollow.at(0, 0, 0)));
		}
		Vec3 far = hollow.within(hollow.point(30.0, 5.0, -40.0), 17.0);
		ctx.assertTrue(Math.abs(far.distanceTo(hollow.point(0.0, 0.0, 0.0)) - 17.0) < 0.01, "back inside: " + far);
		ctx.succeed();
	}

	@GameTest(maxTicks = 400)
	public void builtAndTakenDown(GameTestHelper ctx) {
		ServerLevel level = ctx.getLevel();
		Hollow hollow = new Hollow(level, new BlockPos(-600_000, 0, 0));
		for (int i = 0; hollow.clear(i); i++) { } // what an earlier run has left
		Hollow.Work work = hollow.new Work();
		long all = 0;
		long worst = 0;
		int steps = 0;
		for (boolean done = false; !done; steps++) {
			long start = System.nanoTime();
			done = work.step();
			long took = System.nanoTime() - start;
			if (steps > 0) {
				worst = Math.max(worst, took);
			} else {
				System.out.println("[hollow] the first step: " + took / 1_000_000 + " ms");
			}
			all += took;
		}
		System.out.println("[hollow] " + steps + " steps, " + all / 1_000_000 + " ms, the longest " + worst / 1_000_000 + " ms");
		ctx.assertTrue(steps <= 40, "done within two seconds, before the gate has opened: " + steps);
		// from its middle one gets to the chamber and nowhere else
		var open = new java.util.ArrayDeque<BlockPos>();
		var seen = new java.util.HashSet<BlockPos>();
		open.add(hollow.at(0, 3, 0));
		seen.add(open.peek());
		boolean chamber = false;
		var bounds = hollow.bounds();
		while (!open.isEmpty()) {
			BlockPos pos = open.poll();
			chamber |= pos.equals(hollow.at(0, Hollow.CHAMBER + 2, 0));
			ctx.assertTrue(bounds.contains(pos.getCenter()), "a hole in its wall near " + pos.subtract(hollow.at(0, 0, 0)));
			for (var side : net.minecraft.core.Direction.values()) {
				BlockPos next = pos.relative(side);
				if (!seen.contains(next) && level.getBlockState(next).getCollisionShape(level, next).isEmpty()) {
					seen.add(next);
					open.add(next);
				}
			}
		}
		ctx.assertTrue(chamber, "the pit leads down to the cavern");
		for (int x = -Hollow.SIDE; x <= Hollow.SIDE; x++) {
			for (int z = Hollow.BACK; z <= Hollow.FRONT; z++) {
				boolean pit = Hollow.inPit(x, z);
				ctx.assertTrue(level.getBlockState(hollow.at(x, Hollow.CHAMBER - 1, z)).isAir() == pit, "floor or pit at " + x + " " + z);
			}
		}
		rocks(ctx, level, hollow);
		giant(ctx, level, hollow);
		titan(ctx, level, hollow);
		melts(ctx, level, hollow);
		ctx.succeed();
	}

	private static int blocks(ServerLevel level, Hollow hollow) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(hollow.at(-Hollow.SIDE + 2, Hollow.CHAMBER, Hollow.BACK + 2), hollow.at(Hollow.SIDE - 2, Hollow.CHAMBER + 5, Hollow.PIT - 1))) {
			n += level.getBlockState(pos).isAir() ? 0 : 1;
		}
		return n;
	}

	/** They lie where they have come down, never too many of them, and leave nothing. */
	private static void rocks(GameTestHelper ctx, ServerLevel level, Hollow hollow) {
		for (int i = 0; i < 8; i++) {
			hollow.rock(hollow.onFloor(hollow.point(-15.0 + 5.0 * i, Hollow.CHAMBER, -30.0 + 6.0 * i)));
		}
		ctx.assertTrue(hollow.rocks() == 5, "five at most: " + hollow.rocks());
		int all = blocks(level, hollow);
		ctx.assertTrue(all > 5 * 20, "there they are: " + all);
		hollow.crush(hollow.point(0.0, Hollow.CHAMBER, 0.0), 100.0);
		ctx.assertTrue(hollow.rocks() == 0 && blocks(level, hollow) == 0, "nothing is left: " + blocks(level, hollow));
	}

	/** What reaches him where, and that he does not fall up there. */
	private static void giant(GameTestHelper ctx, ServerLevel level, Hollow hollow) {
		VoidGiant giant = VoidGiant.wake(level, hollow, 1.0);
		float all = giant.getMaxHealth();
		VoidPart face = giant.parts().stream().filter(p -> p.which() == VoidPart.Which.FACE).findFirst().orElseThrow();
		VoidPart hand = giant.parts().stream().filter(p -> p.which() == VoidPart.Which.RIGHT).findFirst().orElseThrow();
		var blow = level.damageSources().generic();
		ctx.assertTrue(!face.hurtServer(level, blow, 20.0f) && giant.getHealth() == all, "not while he climbs up");
		giant.startAction(DungeonMonster.Action.PIT_CLAP, 56, 30);
		ctx.assertTrue(!giant.hurtServer(level, blow, 20.0f), "only where he can be hit");
		face.hurtServer(level, blow, 20.0f);
		float shell = all - giant.getHealth();
		giant.invulnerableTime = 0;
		giant.startAction(DungeonMonster.Action.PIT_DOWN_RIGHT, 100, 0);
		float before = giant.getHealth();
		hand.hurtServer(level, blow, 20.0f);
		float open = before - giant.getHealth();
		ctx.assertTrue(shell > 0.0f && open > shell * 1.8f, "his shell: " + shell + " of " + open);
		giant.setHealth(all * 0.5f);
		ctx.assertTrue(giant.isAngry() && !giant.isSpent(), "angry");
		giant.setHealth(1.0f);
		ctx.assertTrue(giant.isSpent() && giant.isAlive() && Math.abs(giant.getHealth() - all / 3.0f) < 1.0f, "a third is left: " + giant.getHealth());
		giant.invulnerableTime = 0;
		ctx.assertTrue(!hand.hurtServer(level, blow, 500.0f) && giant.isAlive(), "nothing more reaches him");
		giant.discard();
		giant.parts().forEach(Entity::discard);
		// at the moment of the blow the hand is where he hits
		for (String side : new String[] {"right", "left"}) {
			var palm = VoidTrack.at("pit_slam_" + side, side + "_palm", VoidGiant.SLAMS);
			ctx.assertTrue(palm.y < 3.0 && palm.z < -20.0 && palm.z > -25.0, "the hand on the floor: " + palm);
		}
	}

	/** On his feet: his shell is whole until he kneels, and half of him is left for what comes then. */
	private static void titan(GameTestHelper ctx, ServerLevel level, Hollow hollow) {
		VoidTitan titan = VoidTitan.wake(level, hollow, 1.0);
		float all = titan.getMaxHealth();
		VoidPart hand = titan.parts().stream().filter(p -> p.which() == VoidPart.Which.LEFT).findFirst().orElseThrow();
		var blow = level.damageSources().generic();
		titan.startAction(DungeonMonster.Action.QUAKE, 88, 46);
		ctx.assertTrue(!hand.hurtServer(level, blow, 50.0f) && titan.getHealth() == all && !hand.canBeSeenAsEnemy(), "his shell is whole");
		var middle = titan.position().add(0.0, 18.0, 0.0);
		ctx.assertTrue(titan.shot(level, middle.add(0.0, 0.0, -8.0), middle.add(0.0, 0.0, 2.0), null) && titan.getHealth() == all, "it stops a shell as well");
		ctx.assertTrue(!titan.shot(level, middle.add(20.0, 0.0, -8.0), middle.add(20.0, 0.0, 8.0), null), "one that misses flies on");
		titan.startAction(DungeonMonster.Action.KNEEL_IDLE, 200, 0);
		ctx.assertTrue(hand.hurtServer(level, blow, 50.0f) && titan.getHealth() < all - 30.0f, "on his knees he can be hurt: " + titan.getHealth());
		titan.setHealth(1.0f);
		ctx.assertTrue(titan.isSpent() && Math.abs(titan.getHealth() - all / 2.0f) < 1.0f, "half is left: " + titan.getHealth());
		titan.discard();
		titan.parts().forEach(Entity::discard);
		// the cannons stand on the ground and see every eye
		for (var at : hollow.cannons()) {
			ctx.assertTrue(level.getBlockState(BlockPos.containing(at)).isAir() && !level.getBlockState(BlockPos.containing(at).below()).isAir(), "a place for a cannon");
			for (int eye = 1; eye <= VoidTitan.EYES; eye++) {
				var to = titan.position().add(VoidTrack.at("tired", "eye_" + eye, 0.0f));
				var hit = level.clip(new ClipContext(at.add(0.0, 2.6, 0.0), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, titan));
				ctx.assertTrue(hit.getType() == HitResult.Type.MISS, "nothing between a cannon and eye " + eye);
			}
		}
	}

	/** The ground of the cavern is gone where the light was, but not under the cannons and his feet, and later it is as it was. */
	private static void melts(GameTestHelper ctx, ServerLevel level, Hollow hollow) {
		Map<BlockPos, BlockState> was = new HashMap<>();
		for (int x = -44; x <= 44; x++) {
			for (int z = -44; z <= 44; z++) {
				for (int y = -3; y < 0; y++) {
					was.put(hollow.at(x, y, z), level.getBlockState(hollow.at(x, y, z)));
				}
			}
		}
		hollow.melt(hollow.point(0.0, 0.0, 14.0), hollow.point(0.0, 0.0, -30.0), 5.0, -200);
		hollow.melt(hollow.point(24.0, 0.0, 6.0), hollow.point(34.0, 0.0, -8.0), 5.0, -200);
		ctx.assertTrue(!hollow.hasGround(0, 0) && !hollow.hasGround(4, -10) && hollow.hasGround(8, 0), "a trench");
		ctx.assertTrue(level.getBlockState(hollow.at(0, -3, 0)).isAir(), "all the way through");
		for (var at : hollow.cannons()) {
			ctx.assertTrue(!level.getBlockState(BlockPos.containing(at).below()).isAir(), "a cannon keeps its ground");
		}
		ctx.assertTrue(hollow.hasGround(0, Hollow.TITAN) && hollow.hasGround(0, Hollow.TITAN - 7), "and so does he");
		var foot = hollow.footing(hollow.point(0.0, -9.0, -10.0));
		ctx.assertTrue(foot.subtract(hollow.point(0.0, 0.0, -10.0)).horizontalDistance() < 10.0 && !level.getBlockState(BlockPos.containing(foot).below()).isAir(), "ground nearby: " + foot);
		// no light falls nearer than his feet or beyond the wall, wherever he aims
		for (int degrees = -78; degrees <= 78; degrees += 6) {
			for (double far = 2.0; far < 70.0; far += 4.0) {
				var way = VoidTitan.way(new Vec3(Math.sin(Math.toRadians(degrees)) * far, 0.0, -Math.cos(Math.toRadians(degrees)) * far));
				double end = way.to().add(0.0, 0.0, Hollow.TITAN).horizontalDistance();
				ctx.assertTrue(way.from().horizontalDistance() > 8.9 && end < Hollow.RADIUS && way.to().subtract(way.from()).horizontalDistance() > 10.0, "a way at " + degrees + " " + far + ": " + way);
			}
		}
		hollow.heal();
		ctx.assertTrue(hollow.holes() == 0, "all is over: " + hollow.holes());
		was.forEach((pos, state) -> ctx.assertTrue(level.getBlockState(pos) == state, "as it was at " + pos + ": " + state + " " + level.getBlockState(pos)));
	}
}
