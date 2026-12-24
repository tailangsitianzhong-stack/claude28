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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Where traps are put, and how a miner companion points them out. */
public final class DungeonTraps {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int NOTICE_RANGE = 9;
	private static final double MINER_RANGE = 14.0;

	/** Traps each player has already been told about. */
	private static final Map<UUID, Set<BlockPos>> NOTICED = new HashMap<>();

	private enum Kind { SPIKES, DARTS, FLAMES, GEYSERS, CURRENT, BOLTS, ARCS, WAVES, LEECHES }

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
		if (room.parent() > 0 && room.type() != Type.COURSE && layout.rooms.get(room.parent()).type() != Type.COURSE) { // never in the very first corridor, nor beside a chasm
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
		if (theme == DungeonTheme.OCEAN) { // water instead of fire
			return roll < 2 ? Kind.SPIKES : roll < 4 ? Kind.DARTS : roll < 8 ? Kind.CURRENT : Kind.GEYSERS;
		}
		if (theme == DungeonTheme.STORM) {
			return roll < 2 ? Kind.SPIKES : roll < 3 ? Kind.DARTS : roll < 7 ? Kind.BOLTS : Kind.ARCS;
		}
		if (theme == DungeonTheme.BLOOD) {
			return roll < 1 ? Kind.SPIKES : roll < 2 ? Kind.DARTS : roll < 6 ? Kind.WAVES : Kind.LEECHES;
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
		Kind kind = kind();
		if (kind == Kind.CURRENT && rows.size() < 3) {
			kind = Kind.GEYSERS;
		}
		switch (kind) {
			case CURRENT -> { // back to where one came from, and onto spikes
				spikesAcross(rows.get(0), side);
				for (BlockPos row : rows.subList(1, rows.size())) {
					for (int w = -1; w <= 1; w++) {
						current(row.relative(side, w), d.getOpposite());
					}
				}
			}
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
			case BOLTS, WAVES -> {
				for (int i = 0; i < rows.size() && i < 6; i++) {
					for (int w = -1; w <= 1; w++) {
						floor(rows.get(i).relative(side, w), kind == Kind.BOLTS ? ModBlocks.BOLT_PLATE : ModBlocks.BLOOD_SPIKES);
					}
				}
			}
			case LEECHES -> { // in the wall, where one has to stop to break it
				BlockPos row = rows.get(random.nextInt(rows.size()));
				level.setBlock(row.relative(side, random.nextBoolean() ? 2 : -2).above(2), trap(ModBlocks.LEECH_CRYSTAL), FLAGS);
			}
			case ARCS -> {
				for (int i = 0; i < rows.size() && i < 5; i += 2) {
					coil(rows.get(i).above().relative(side, 2), side.getOpposite());
					coil(rows.get(i).above().relative(side, -2), side);
				}
			}
			case FLAMES, GEYSERS -> {
				for (int i = 0; i < rows.size() && i < 5; i += 2) {
					for (int w = -1; w <= 1; w++) {
						floor(rows.get(i).relative(side, w), kind == Kind.FLAMES ? ModBlocks.FLAME_VENT : ModBlocks.GEYSER_VENT);
					}
				}
			}
		}
	}

	/** A few traps on the battlefield, for both sides to step into. */
	private void arena(Room room, BlockPos origin) {
		if (random.nextInt(100) >= (theme == DungeonTheme.OCEAN || theme == DungeonTheme.STORM || theme == DungeonTheme.BLOOD ? 60 : 40)) {
			return;
		}
		Kind kind = kind();
		if (kind == Kind.CURRENT && stream(room, origin)) {
			return;
		}
		if (kind == Kind.ARCS && arcs(room, origin)) {
			return;
		}
		if (kind == Kind.LEECHES && leeches(room, origin)) {
			return;
		}
		if (kind == Kind.BOLTS || kind == Kind.ARCS || kind == Kind.WAVES || kind == Kind.LEECHES) {
			field(room, origin, kind == Kind.BOLTS || kind == Kind.ARCS ? ModBlocks.BOLT_PLATE : ModBlocks.BLOOD_SPIKES);
			return;
		}
		Block trap = kind == Kind.FLAMES ? ModBlocks.FLAME_VENT : kind == Kind.GEYSERS ? ModBlocks.GEYSER_VENT : ModBlocks.SPIKE_TRAP;
		int wanted = 4 + random.nextInt(4);
		for (int tries = 0; wanted > 0 && tries < 60; tries++) {
			int x = random.nextInt(room.hx() * 2 - 1) - room.hx() + 1;
			int z = random.nextInt(room.hz() * 2 - 1) - room.hz() + 1;
			// Not where people come in.
			if (isArena(room, x, z) && floor(origin.offset(room.floor()).offset(x, -1, z), trap)) {
				wanted--;
			}
		}
	}

	/** One or two crystals that drain life, standing free in the room. False if there is no room for any. */
	private boolean leeches(Room room, BlockPos origin) {
		BlockPos centre = origin.offset(room.floor());
		int wanted = 1 + random.nextInt(2);
		int placed = 0;
		for (int tries = 0; tries < 80 && placed < wanted; tries++) {
			BlockPos pos = centre.offset(random.nextInt(room.hx() * 2 + 1) - room.hx(), 0, random.nextInt(room.hz() * 2 + 1) - room.hz());
			if (post(room, centre, pos)) {
				level.setBlock(pos, trap(ModBlocks.LEECH_CRYSTAL), FLAGS);
				placed++;
			}
		}
		return placed > 0;
	}

	/** Two patches of the floor on which lightning falls, or where crystal rises. */
	private void field(Room room, BlockPos origin, Block trap) {
		BlockPos centre = origin.offset(room.floor()).below();
		for (int patch = 0; patch < 2; patch++) {
			int cx = random.nextInt(room.hx() * 2 - 1) - room.hx() + 1;
			int cz = random.nextInt(room.hz() * 2 - 1) - room.hz() + 1;
			for (int x = cx - 2; x <= cx + 2; x++) {
				for (int z = cz - 2; z <= cz + 2; z++) {
					if (isArena(room, x, z)) {
						floor(centre.offset(x, 0, z), trap);
					}
				}
			}
		}
	}

	/** Up to two pairs of masts with a current between them. False if there is no room for any. */
	private boolean arcs(Room room, BlockPos origin) {
		BlockPos centre = origin.offset(room.floor());
		int pairs = 0;
		for (int tries = 0; tries < 200 && pairs < 2; tries++) {
			Direction to = Direction.from2DDataValue(random.nextInt(4));
			int length = 5 + random.nextInt(4);
			BlockPos start = centre.offset(random.nextInt(room.hx() * 2 + 1) - room.hx(), 0, random.nextInt(room.hz() * 2 + 1) - room.hz());
			BlockPos end = start.relative(to, length);
			boolean free = post(room, centre, start) && post(room, centre, end);
			for (int i = 1; i < length && free; i++) {
				free = isPlain(start.relative(to, i).below());
			}
			if (free) {
				mast(start, to);
				mast(end, to.getOpposite());
				pairs++;
			}
		}
		return pairs > 0;
	}

	/** Whether a mast can stand there without being in anybody's way. */
	private boolean post(Room room, BlockPos centre, BlockPos pos) {
		int x = pos.getX() - centre.getX();
		int z = pos.getZ() - centre.getZ();
		if (Math.abs(x) <= 1 || Math.abs(z) <= 1) {
			return false;
		}
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!room.contains(x + dx, z + dz) || !isPlain(pos.offset(dx, -1, dz))) {
					return false;
				}
			}
		}
		return true;
	}

	private void mast(BlockPos pos, Direction facing) {
		coil(pos, facing);
		level.setBlock(pos.above(), theme.crystal.get().defaultBlockState(), FLAGS);
		level.setBlock(pos.above(2), Blocks.WAXED_LIGHTNING_ROD.defaultBlockState(), FLAGS);
	}

	private static boolean isArena(Room room, int x, int z) {
		return room.contains(x, z) && Math.abs(x) + Math.abs(z) > 1 && Math.max(room.hx() - Math.abs(x), room.hz() - Math.abs(z)) > 2;
	}

	/** A current three blocks wide, with spikes where it ends. False if there is no room for one. */
	private boolean stream(Room room, BlockPos origin) {
		BlockPos centre = origin.offset(room.floor()).below();
		for (int tries = 0; tries < 60; tries++) {
			Direction to = Direction.from2DDataValue(random.nextInt(4));
			Direction side = to.getClockWise();
			int length = 4 + random.nextInt(2);
			BlockPos start = centre.offset(random.nextInt(room.hx() * 2 + 1) - room.hx(), 0, random.nextInt(room.hz() * 2 + 1) - room.hz());
			boolean free = true;
			for (int i = 0; i <= length && free; i++) {
				for (int w = -1; w <= 1 && free; w++) {
					BlockPos pos = start.relative(to, i).relative(side, w);
					free = isArena(room, pos.getX() - centre.getX(), pos.getZ() - centre.getZ()) && isPlain(pos);
				}
			}
			if (free) {
				for (int i = 0; i < length; i++) {
					for (int w = -1; w <= 1; w++) {
						current(start.relative(to, i).relative(side, w), to);
					}
				}
				spikesAcross(start.relative(to, length), side);
				return true;
			}
		}
		return false;
	}

	private void spikesAcross(BlockPos middle, Direction side) {
		for (int w = -1; w <= 1; w++) {
			floor(middle.relative(side, w), ModBlocks.SPIKE_TRAP);
		}
	}

	/** The last steps to the chest. */
	private void treasure(Room room, BlockPos origin) {
		if (random.nextInt(100) >= 65) {
			return;
		}
		Direction in = room.fromParent();
		BlockPos front = origin.offset(room.floor()).below().relative(in, room.reach(in) - 2);
		Kind kind = kind();
		if (kind == Kind.CURRENT) { // away from the chest
			for (int row = 0; row < 2; row++) {
				for (int w = -1; w <= 1; w++) {
					current(front.relative(in, -row).relative(in.getClockWise(), w), in.getOpposite());
				}
			}
			spikesAcross(front.relative(in, -2), in.getClockWise());
			return;
		}
		Block trap = kind == Kind.FLAMES ? ModBlocks.FLAME_VENT : kind == Kind.GEYSERS ? ModBlocks.GEYSER_VENT : kind == Kind.BOLTS || kind == Kind.ARCS ? ModBlocks.BOLT_PLATE
				: kind == Kind.WAVES || kind == Kind.LEECHES ? ModBlocks.BLOOD_SPIKES : ModBlocks.SPIKE_TRAP;
		List<Integer> places = new ArrayList<>(List.of(-1, 0, 1));
		Collections.shuffle(places, random);
		for (int row = 0; row < 2; row++) {
			for (int w : row == 0 ? List.of(-1, 0, 1) : places.subList(0, 2)) {
				floor(front.relative(in, -row).relative(in.getClockWise(), w), trap);
			}
		}
	}

	private BlockState trap(Block block) {
		return block.defaultBlockState().setValue(DungeonTrapBlock.THEME, theme.ordinal());
	}

	/** Replaces a plain floor block with nothing standing on it. */
	private boolean floor(BlockPos pos, Block block) {
		return isPlain(pos) && level.setBlock(pos, trap(block), FLAGS);
	}

	private void current(BlockPos pos, Direction to) {
		if (isPlain(pos)) {
			level.setBlock(pos, trap(ModBlocks.CURRENT_VENT).setValue(DungeonTrapBlock.Current.FACING, to), FLAGS);
		}
	}

	private boolean isPlain(BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isSolidRender() && !(state.getBlock() instanceof DungeonTrapBlock) && level.getBlockState(pos.above()).isAir();
	}

	private void coil(BlockPos pos, Direction facing) {
		level.setBlock(pos, trap(ModBlocks.ARC_COIL).setValue(DungeonTrapBlock.Coil.FACING, facing), FLAGS);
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
				boolean dart = state.is(ModBlocks.DART_TRAP) || state.is(ModBlocks.ARC_COIL); // they look sideways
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
