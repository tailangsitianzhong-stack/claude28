package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonData.Dungeon;
import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The chamber of the gaoler king as he breaks it: from outside he reaches through its walls. Behind a hole there is nothing
 * but the dark, and nobody gets out through it. When the fight is over the walls are whole again.
 */
public final class Breach {
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;
	private static final BlockState DARK = Blocks.BLACK_CONCRETE.defaultBlockState();
	/** Nobody walks through a hole, though one sees through it. */
	private static final BlockState SEALED = Blocks.BARRIER.defaultBlockState();
	/** The walls are straight for so many steps to either side of their middle. */
	public static final int STRAIGHT = 7;
	/** How far the dark goes back behind the wall. */
	private static final int DEEP = 3;

	/** A place where an eye can open: in which wall, how far to the side of its middle, and how high. */
	public record Spot(Direction side, int along, double up) {}

	private final ServerLevel level;
	private final Room room;
	private final BlockPos centre;
	private final Map<BlockPos, BlockState> before = new LinkedHashMap<>();
	private final Set<BlockPos> open = new HashSet<>();
	private final Set<BlockPos> cracked = new HashSet<>();

	Breach(ServerLevel level, Dungeon dungeon, Room room) {
		this.level = level;
		this.room = room;
		this.centre = dungeon.origin().offset(room.floor());
	}

	/** From the door to the wall across from it, through which he looks in. */
	public Direction forward() {
		return room.fromParent();
	}

	/** How far it is from the middle of the room to the face of that wall. */
	public double wall(Direction side) {
		return room.reach(side) + 0.5;
	}

	/** A point that many blocks from the middle of the room towards {@code side}, {@code along} to the right of it as one looks there, above the floor. */
	public Vec3 at(Direction side, double away, double along, double up) {
		Direction right = side.getClockWise();
		return Vec3.atBottomCenterOf(centre).add(side.getStepX() * away + right.getStepX() * along, up, side.getStepZ() * away + right.getStepZ() * along);
	}

	/** How far that point lies towards {@code side}, seen from the middle of the room. */
	public double towards(Vec3 at, Direction side) {
		Vec3 way = at.subtract(Vec3.atBottomCenterOf(centre));
		return way.x * side.getStepX() + way.z * side.getStepZ();
	}

	public AABB inside() {
		return room.inside(centre.subtract(room.floor()));
	}

	/** Where eyes can open: above the holes his hands make, and around the door. */
	public List<Spot> spots() {
		Direction left = forward().getCounterClockWise();
		Direction right = forward().getClockWise();
		Direction back = forward().getOpposite();
		return List.of(new Spot(left, -5, 7.5), new Spot(left, 0, 8.5), new Spot(left, 5, 7.5), new Spot(right, -5, 7.5), new Spot(right, 0, 8.5), new Spot(right, 5, 7.5),
				new Spot(back, -5, 6.0), new Spot(back, 0, 8.5), new Spot(back, 5, 6.0));
	}

	/** Breaks the wall between those places and heights; its edge is ragged. Whether there was still anything to break. */
	public boolean burst(Direction side, int from, int to, int top) {
		Direction right = side.getClockWise();
		RandomSource random = level.getRandom();
		BlockPos wall = centre.relative(side, room.reach(side) + 1);
		int left = Math.max(-STRAIGHT, from);
		int last = Math.min(STRAIGHT, to);
		int broke = 0;
		for (int w = left; w <= last; w++) {
			for (int y = 0; y <= top; y++) {
				BlockPos pos = wall.relative(right, w).above(y);
				boolean corner = (w == left || w == last) && y >= top - 1;
				boolean edge = w == left || w == last || y == top;
				if (corner || edge && random.nextInt(3) == 0 || open.contains(pos)) {
					continue;
				}
				broke++;
				BlockState was = level.getBlockState(pos);
				if (!was.isAir()) {
					level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.15);
				}
				open.add(pos);
				set(pos, SEALED);
				for (int deep = 1; deep < DEEP; deep++) {
					open.add(pos.relative(side, deep));
					set(pos.relative(side, deep), Blocks.AIR.defaultBlockState());
				}
			}
		}
		if (broke > 0) {
			smooth();
			for (BlockPos pos : List.copyOf(open)) { // the dark closes around all there is of it
				for (Direction d : Direction.values()) {
					BlockPos beside = pos.relative(d);
					if (!open.contains(beside) && beyond(beside)) {
						set(beside, DARK);
					}
				}
			}
			Vec3 middle = at(side, wall(side) - 0.5, (left + last) / 2.0, top / 2.0);
			level.sendParticles(ParticleTypes.EXPLOSION, middle.x, middle.y, middle.z, Math.min(6, broke / 5), 1.2, top / 4.0, 1.2, 0.0);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y, middle.z, Math.min(30, broke), 1.6, top / 3.0, 1.6, 0.03);
			level.sendParticles(ParticleTypes.POOF, middle.x, middle.y, middle.z, broke, (last - left) / 3.5, top / 4.0, (last - left) / 3.5, 0.08);
		}
		return broke > 0;
	}

	/** Whether that place lies behind the walls, not in them nor in the room. */
	private boolean beyond(BlockPos pos) {
		return Math.abs(pos.getX() - centre.getX()) > room.hx() + 1 || Math.abs(pos.getZ() - centre.getZ()) > room.hz() + 1;
	}

	private void set(BlockPos pos, BlockState state) {
		before.putIfAbsent(pos.immutable(), level.getBlockState(pos));
		level.setBlock(pos, state, FLAGS);
	}

	/** Something heavy pushes against that wall from outside, around {@code middle}: it cracks where it will break, more and more ({@code done}: from 0 to 1). */
	public void tremble(Direction side, int middle, int width, int height, double done) {
		RandomSource random = level.getRandom();
		Direction right = side.getClockWise();
		BlockPos wall = centre.relative(side, room.reach(side) + 1);
		for (int i = 0; i < 7; i++) {
			int w = Mth.clamp(middle + random.nextInt(width * 2 + 1) - width, -STRAIGHT, STRAIGHT);
			BlockPos pos = wall.relative(right, w).above(random.nextInt(height));
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || state == SEALED) {
				continue;
			}
			cracked.add(pos);
			level.destroyBlockProgress(crack(pos), pos, Math.clamp((int) (done * 9.0) + random.nextInt(3), 0, 9));
			Vec3 at = pos.getCenter().relative(side.getOpposite(), 0.6);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.1);
			if (i < 3) {
				Vec3 way = Vec3.atLowerCornerOf(side.getOpposite().getUnitVec3i());
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, way.x, 0.0, way.z, 0.12 + done * 0.2);
			}
		}
		for (int i = 0; i < 4; i++) { // and dust falls from the ceiling everywhere
			level.sendParticles(ParticleTypes.WHITE_ASH, centre.getX() + (random.nextDouble() * 2.0 - 1.0) * room.hx(), centre.getY() + room.height() - 1.0,
					centre.getZ() + (random.nextDouble() * 2.0 - 1.0) * room.hz(), 12, 0.8, 0.2, 0.8, 0.0);
		}
	}

	/** Cracks belong to whoever makes them: these to nobody, and every block has its own. */
	private static int crack(BlockPos pos) {
		return Integer.MIN_VALUE | pos.hashCode();
	}

	/** The cracks are gone, with or without the blocks they were in. */
	private void smooth() {
		cracked.forEach(pos -> level.destroyBlockProgress(crack(pos), pos, -1));
		cracked.clear();
	}

	/** Everybody he could hurt in there. */
	public List<LivingEntity> within() {
		return level.getEntitiesOfClass(LivingEntity.class, inside(), LivingEntity::isAlive);
	}

	/** Makes the walls whole again. */
	void mend() {
		smooth();
		before.forEach((pos, state) -> level.setBlock(pos, state, FLAGS));
		before.clear();
		open.clear();
	}

	/** After a crash in the middle of the fight nobody remembers the walls; plain ones will do. */
	static void repair(ServerLevel level, Dungeon dungeon, Room room) {
		BlockPos centre = dungeon.origin().offset(room.floor());
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos wall = centre.relative(side, room.reach(side) + 1);
			for (int w = -STRAIGHT - 1; w <= STRAIGHT + 1; w++) {
				for (int y = -1; y < room.height(); y++) {
					for (int deep = 0; deep <= DEEP; deep++) {
						BlockPos pos = wall.relative(side, deep).relative(side.getClockWise(), w).above(y);
						BlockState state = level.getBlockState(pos);
						if (state == SEALED || state == DARK) {
							level.setBlock(pos, deep == 0 ? dungeon.layout().theme.wall(level.getRandom()).defaultBlockState() : Blocks.AIR.defaultBlockState(), FLAGS);
						}
					}
				}
			}
		}
	}
}
