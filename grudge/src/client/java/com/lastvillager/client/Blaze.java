package com.lastvillager.client;

import com.lastvillager.Terrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A house on fire: it goes from where it was laid to all of the house. As long as that, hardly anything of the house is gone. */
final class Blaze {
	private record Step(double when, BlockPos pos, BlockState to) {}

	private final List<Step> steps = new ArrayList<>();
	private final boolean blast;
	private final int[] box;
	private int next;

	/** From the west, the bottom and the north to the east, the top and the south; the fire begins there and then, and is everywhere at the end. A blast tears a hole. */
	Blaze(double begins, double ends, Vec3 at, boolean blast, int... box) {
		this.blast = blast;
		this.box = box;
		Random random = new Random(box[0] * 31L + box[2]);
		double far = 1;
		for (BlockPos pos : Terrain.later().keySet()) {
			if (in(pos)) {
				far = Math.max(far, pos.getCenter().distanceTo(at));
			}
		}
		for (Map.Entry<BlockPos, BlockState> change : Terrain.later().entrySet()) {
			BlockPos pos = change.getKey();
			if (!in(pos) || change.getValue().is(Blocks.FIRE)) {
				continue;
			}
			double away = pos.getCenter().distanceTo(at);
			if (blast && away < 2.4 + random.nextDouble()) {
				steps.add(new Step(begins + 0.05 * random.nextDouble(), pos, Blocks.AIR.defaultBlockState()));
			} else if (random.nextInt(100) < 7) { // the first ones that give in
				steps.add(new Step(begins + (ends - begins) * (0.5 + 0.5 * away / far) + 1 + 5 * random.nextDouble(), pos, change.getValue()));
			}
		}
		for (BlockPos pos : BlockPos.betweenClosed(box[0], box[1], box[2], box[3], box[4], box[5])) {
			if (!Terrain.state(pos.getX(), pos.getY(), pos.getZ()).isAir() || random.nextInt(100) > 17) {
				continue;
			}
			for (Direction side : Direction.values()) {
				BlockPos on = pos.relative(side);
				BlockState state = Terrain.state(on.getX(), on.getY(), on.getZ());
				if (state != null && state.ignitedByLava() && !state.canBeReplaced()) {
					double part = blast ? 0.2 + random.nextDouble() * 0.8 : 0.85 * pos.getCenter().distanceTo(at) / far;
					steps.add(new Step(begins + (ends - begins) * part, pos.immutable(), null));
					break;
				}
			}
		}
		steps.sort(Comparator.comparingDouble(Step::when));
	}

	private boolean in(BlockPos pos) {
		return pos.getX() >= box[0] && pos.getY() >= box[1] && pos.getZ() >= box[2] && pos.getX() <= box[3] && pos.getY() <= box[4] && pos.getZ() <= box[5];
	}

	/** Everything that has happened until then. */
	void until(float t) {
		int some = 0;
		for (; next < steps.size() && steps.get(next).when <= t; next++) {
			Step step = steps.get(next);
			if (step.to == null) {
				Changes.fire(step.pos);
			} else {
				Changes.set(step.pos, step.to, t > 0 && !step.to.is(Blocks.FIRE) && (blast || some++ < 2));
			}
		}
	}
}
