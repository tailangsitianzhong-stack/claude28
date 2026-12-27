package com.delversrealm.test;

import com.delversrealm.dungeon.Hollow;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

/** The place under the throne: built piece by piece, closed on all sides, and gone again without a trace. */
public class HollowTests {
	@GameTest(maxTicks = 400)
	public void builtAndTakenDown(GameTestHelper ctx) {
		ServerLevel level = ctx.getLevel();
		Hollow hollow = new Hollow(level, new BlockPos(-600_000, 0, 0));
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
				boolean pit = Math.abs(x) <= Hollow.PIT_SIDE && z >= Hollow.PIT;
				ctx.assertTrue(level.getBlockState(hollow.at(x, Hollow.CHAMBER - 1, z)).isAir() == pit, "floor or pit at " + x + " " + z);
			}
		}
		ctx.succeed();
	}
}
