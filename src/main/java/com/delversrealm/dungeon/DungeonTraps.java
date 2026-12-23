package com.delversrealm.dungeon;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Where traps are put, and how a miner companion points them out. */
public final class DungeonTraps {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int NOTICE_RANGE = 9;
	private static final double MINER_RANGE = 14.0;

	/** Traps each player has already been told about. */
	private static final Map<UUID, Set<BlockPos>> NOTICED = new HashMap<>();

	private enum Kind { SPIKES, DARTS, FLAMES }

	private final LevelAccessor level;
	private final DungeonTheme theme;
	private final Random random;

	private DungeonTraps(LevelAccessor level, DungeonLayout layout, Room room) {
		this.level = level;
		this.theme = layout.theme;
		// Separate from the builder's own random numbers, so traps never change the furniture.
		this.random = new Random(layout.seed * 1_000_003L + room.index() * 7919L);
		random.nextInt();
	}

	/** Adds traps to a finished room and the corridor leading to it. */
	static void place(LevelAccessor level, DungeonLayout layout, BlockPos origin, Room room) {
		DungeonTraps traps = new DungeonTraps(level, layout, room);
		if (room.parent() > 0) { // never in the very first corridor
			traps.corridor(layout.rooms.get(room.parent()), room, origin);
		}
		if (room.type() == Type.COMBAT && room.depth() >= 2) {
			traps.arena(room, origin);
		} else if (room.type() == Type.TREASURE) {
			traps.treasure(room, origin);
		}
	}

	private Kind kind() {
		int roll = random.nextInt(10);
		if (theme == DungeonTheme.OCEAN) { // no fire at the bottom of the sea
			return roll < 6 ? Kind.SPIKES : Kind.DARTS;
		}
		// The keep likes fire.
		return theme == DungeonTheme.EMBER ? (roll < 5 ? Kind.FLAMES : roll < 8 ? Kind.SPIKES : Kind.DARTS)
				: roll < 5 ? Kind.SPIKES : roll < 8 ? Kind.DARTS : Kind.FLAMES;
	}

	private void corridor(Room parent, Room room, BlockPos origin) {
		if (random.nextInt(100) >= 60) {
			return;
		}
		Direction d = room.fromParent();
		Direction side = d.getClockWise();
		int first = parent.reach(d) + 1;
		int last = DungeonLayout.CELL - room.reach(d) - 1;
		int down = parent.floor().getY() - room.floor().getY();
		// Level columns beyond the stairs, away from both doorways.
		List<BlockPos> rows = new ArrayList<>();
		for (int t = first + 2 + down; t <= last - 1; t++) {
			rows.add(origin.offset(parent.floor()).relative(d, t).below(down + 1));
		}
		if (rows.isEmpty()) {
			return;
		}
		switch (kind()) {
			case SPIKES -> {
				for (BlockPos row : rows.subList(0, Math.min(rows.size(), 1 + random.nextInt(3)))) {
					for (int w = -1; w <= 1; w++) {
						if (random.nextInt(4) > 0) {
							floor(row.relative(side, w), ModBlocks.SPIKE_TRAP);
						}
					}
				}
			}
			case DARTS -> {
				BlockPos row = rows.get(random.nextInt(rows.size()));
				for (int w = -1; w <= 1; w++) {
					floor(row.relative(side, w), ModBlocks.RUNE_PLATE);
				}
				wall(row.relative(side, 2).above(2), side.getOpposite());
				wall(row.relative(side, -2).above(2), side);
			}
			case FLAMES -> {
				for (int i = 0; i < rows.size() && i < 5; i += 2) {
					for (int w = -1; w <= 1; w++) {
						floor(rows.get(i).relative(side, w), ModBlocks.FLAME_VENT);
					}
				}
			}
		}
	}

	/** A few traps on the battlefield, for both sides to step into. */
	private void arena(Room room, BlockPos origin) {
		if (random.nextInt(100) >= 40) {
			return;
		}
		Block trap = kind() == Kind.FLAMES ? ModBlocks.FLAME_VENT : ModBlocks.SPIKE_TRAP;
		int wanted = 4 + random.nextInt(4);
		for (int tries = 0; wanted > 0 && tries < 60; tries++) {
			int x = random.nextInt(room.hx() * 2 - 1) - room.hx() + 1;
			int z = random.nextInt(room.hz() * 2 - 1) - room.hz() + 1;
			// Not where people come in.
			if (room.contains(x, z) && Math.abs(x) + Math.abs(z) > 1 && Math.max(room.hx() - Math.abs(x), room.hz() - Math.abs(z)) > 2
					&& floor(origin.offset(room.floor()).offset(x, -1, z), trap)) {
				wanted--;
			}
		}
	}

	/** The last steps to the chest. */
	private void treasure(Room room, BlockPos origin) {
		if (random.nextInt(100) >= 65) {
			return;
		}
		Direction in = room.fromParent();
		BlockPos front = origin.offset(room.floor()).below().relative(in, room.reach(in) - 2);
		boolean flames = kind() == Kind.FLAMES;
		List<Integer> places = new ArrayList<>(List.of(-1, 0, 1));
		Collections.shuffle(places, random);
		for (int row = 0; row < 2; row++) {
			for (int w : row == 0 ? List.of(-1, 0, 1) : places.subList(0, 2)) {
				floor(front.relative(in, -row).relative(in.getClockWise(), w), flames ? ModBlocks.FLAME_VENT : ModBlocks.SPIKE_TRAP);
			}
		}
	}

	private BlockState trap(Block block) {
		return block.defaultBlockState().setValue(DungeonTrapBlock.THEME, theme.ordinal());
	}

	/** Replaces a plain floor block with nothing standing on it. */
	private boolean floor(BlockPos pos, Block block) {
		if (!level.getBlockState(pos).isSolidRender() || level.getBlockState(pos).getBlock() instanceof DungeonTrapBlock || !level.getBlockState(pos.above()).isAir()) {
			return false;
		}
		return level.setBlock(pos, trap(block), FLAGS);
	}

	private void wall(BlockPos pos, Direction facing) {
		level.setBlock(pos, trap(ModBlocks.DART_TRAP).setValue(DungeonTrapBlock.Darts.FACING, facing), FLAGS);
	}

	// ---------------------------------------------------------------- noticing

	/** Once a second: a miner near its owner makes the traps around the owner glitter (for the owner only). */
	static void notice(ServerLevel level, ServerPlayer player) {
		boolean miner = !level.getEntitiesOfClass(CompanionEntity.class, player.getBoundingBox().inflate(MINER_RANGE),
				c -> c.isAlive() && c.getJob() == CompanionJob.MINER && c.isOwnedBy(player)).isEmpty();
		if (!miner) {
			return;
		}
		Set<BlockPos> known = NOTICED.computeIfAbsent(player.getUUID(), id -> new HashSet<>());
		boolean found = false;
		BlockPos at = player.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(at.offset(-NOTICE_RANGE, -4, -NOTICE_RANGE), at.offset(NOTICE_RANGE, 3, NOTICE_RANGE))) {
			BlockState state = level.getBlockState(pos);
			if (DungeonTrapBlock.isArmed(state)) {
				boolean dart = state.hasProperty(DungeonTrapBlock.Darts.FACING);
				double x = pos.getX() + 0.5 + (dart ? state.getValue(DungeonTrapBlock.Darts.FACING).getStepX() * 0.6 : 0.0);
				double z = pos.getZ() + 0.5 + (dart ? state.getValue(DungeonTrapBlock.Darts.FACING).getStepZ() * 0.6 : 0.0);
				level.sendParticles(player, ParticleTypes.WAX_ON, false, false, x, pos.getY() + (dart ? 0.5 : 1.15), z, 3, 0.25, 0.05, 0.25, 0.0);
				found |= known.add(pos.immutable());
			}
		}
		if (found) {
			player.sendSystemMessage(Component.translatable("dungeon.delversrealm.trap_noticed").withStyle(ChatFormatting.YELLOW), true);
		}
	}

	static void forget(UUID player) {
		NOTICED.remove(player);
	}
}
