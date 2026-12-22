package com.delversrealm.companion;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import com.delversrealm.dungeon.Dungeons;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In {@link CompanionMode#MINE}: find the nearest exposed ore that the held tool can harvest, walk to it,
 * mine it at a speed based on the tool, and deliver the drops to the owner.
 */
public class CompanionMineGoal extends Goal {
	public static final int SEARCH_HEIGHT = 4;
	private static final double REACH_SQ = 3.2 * 3.2;
	private static final int MAX_STUCK_TICKS = 100;
	private static final double MAX_OWNER_DISTANCE_SQ = 24 * 24;

	/** Ores currently claimed by some companion, so two companions do not mine the same block. */
	private static final Set<BlockPos> CLAIMED = ConcurrentHashMap.newKeySet();

	private final CompanionEntity companion;
	/** Positions recently found unreachable, with the game time they may be retried. */
	private final Map<BlockPos, Long> ignoredUntil = new HashMap<>();

	private BlockPos target;
	private float progress;
	private int stuckTicks;
	private int searchCooldown;

	public CompanionMineGoal(CompanionEntity companion) {
		this.companion = companion;
		this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		if (companion.getMode() != CompanionMode.MINE || companion.isOrderedToSit() || companion.getTarget() != null) {
			return false;
		}
		if (companion.getMainHandItem().isEmpty() || !ownerNearby() || companion.level().dimension() == Dungeons.DUNGEON) {
			return false;
		}
		if (--searchCooldown > 0) {
			return false;
		}
		searchCooldown = 20;
		target = findOre();
		return target != null;
	}

	@Override
	public boolean canContinueToUse() {
		return target != null
				&& companion.getMode() == CompanionMode.MINE
				&& companion.getTarget() == null
				&& !companion.getMainHandItem().isEmpty()
				&& ownerNearby()
				&& stuckTicks <= MAX_STUCK_TICKS
				&& isMineable(companion.level().getBlockState(target));
	}

	@Override
	public void start() {
		CLAIMED.add(target);
		progress = 0;
		stuckTicks = 0;
		moveToTarget();
	}

	@Override
	public void stop() {
		if (target != null) {
			CLAIMED.remove(target);
			companion.level().destroyBlockProgress(companion.getId(), target, -1);
			if (stuckTicks > MAX_STUCK_TICKS) {
				ignoredUntil.put(target, companion.level().getGameTime() + 600);
			}
		}
		target = null;
		progress = 0;
		companion.getNavigation().stop();
	}

	/** Frees the claimed ore; called when the companion leaves the world. */
	public void release() {
		if (target != null) {
			CLAIMED.remove(target);
			target = null;
		}
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		if (target == null || !(companion.level() instanceof ServerLevel level)) {
			return;
		}
		companion.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);

		if (companion.distanceToSqr(target.getCenter()) > REACH_SQ) {
			stuckTicks++;
			if (companion.getNavigation().isDone()) {
				moveToTarget();
			}
			return;
		}
		companion.getNavigation().stop();

		BlockState state = level.getBlockState(target);
		ItemStack tool = companion.getMainHandItem();
		float hardness = state.getDestroySpeed(level, target);
		float jobSpeed = companion.getJob().miningSpeed(companion.getCompanionLevel());
		progress += (hardness <= 0 ? 1.0f : tool.getDestroySpeed(state) / hardness / 30.0f) * jobSpeed;
		if (companion.tickCount % 5 == 0) {
			companion.swing(InteractionHand.MAIN_HAND);
		}
		if (progress >= 1.0f) {
			breakTarget(level, state, tool);
		} else {
			level.destroyBlockProgress(companion.getId(), target, (int) (progress * 10.0f) - 1);
		}
	}

	private void breakTarget(ServerLevel level, BlockState state, ItemStack tool) {
		BlockPos pos = target;
		BlockEntity blockEntity = level.getBlockEntity(pos);
		var drops = Block.getDrops(state, level, pos, blockEntity, companion, tool);
		level.destroyBlockProgress(companion.getId(), pos, -1);
		level.destroyBlock(pos, false, companion);
		state.spawnAfterBreak(level, pos, tool, true); // experience orbs
		for (ItemStack drop : drops) {
			companion.deliver(level, drop);
		}
		if (companion.getRandom().nextFloat() >= companion.getJob().durabilitySave) {
			tool.hurtAndBreak(1, companion, EquipmentSlot.MAINHAND);
		}
		companion.gainXp(1);
		CLAIMED.remove(pos);
		target = null; // the goal ends; canUse searches for the next ore
		searchCooldown = 0;
	}

	private void moveToTarget() {
		companion.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
	}

	private boolean ownerNearby() {
		return companion.getOwner() != null && companion.getOwner().distanceToSqr(companion) <= MAX_OWNER_DISTANCE_SQ;
	}

	private boolean isMineable(BlockState state) {
		return state.is(ConventionalBlockTags.ORES) && companion.getMainHandItem().isCorrectToolForDrops(state);
	}

	private BlockPos findOre() {
		ServerLevel level = (ServerLevel) companion.level();
		long now = level.getGameTime();
		ignoredUntil.values().removeIf(t -> t <= now);
		BlockPos origin = companion.blockPosition();
		int radius = companion.getJob().mineRadius;
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -SEARCH_HEIGHT, -radius),
				origin.offset(radius, SEARCH_HEIGHT, radius))) {
			if (!level.isLoaded(pos) || CLAIMED.contains(pos) || ignoredUntil.containsKey(pos)) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (!isMineable(state) || !isExposed(level, pos)) {
				continue;
			}
			double d = pos.distSqr(origin);
			if (d < bestDist) {
				bestDist = d;
				best = pos.immutable();
			}
		}
		return best;
	}

	private static boolean isExposed(ServerLevel level, BlockPos pos) {
		for (Direction dir : Direction.values()) {
			if (level.getBlockState(pos.relative(dir)).isAir()) {
				return true;
			}
		}
		return false;
	}
}
