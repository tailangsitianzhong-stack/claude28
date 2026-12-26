package com.delversrealm.dungeon;

import com.delversrealm.dungeon.DungeonLayout.Room;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The last chamber of the cathedral: as high as the nave, so that its whole floor is seen from the top, and with a pulpit at the wall
 * across from the door, on which the archbishop stands while he passes judgment.
 *
 * @param centre the middle of the room, on its floor
 */
public record Chancel(ServerLevel level, BlockPos centre, Room room) {
	/** Of the room. */
	public static final int HEIGHT = 27;
	/** The pulpit: so high, so far to either side of its middle and so far out from the wall. */
	public static final int UP = 4;
	static final int SIDE = 2;
	static final int DEEP = 3;

	/** From the door to the pulpit. */
	public Direction forward() {
		return room.fromParent();
	}

	/** Where he stands on it. */
	public Vec3 pulpit() {
		return Vec3.atBottomCenterOf(centre.relative(forward(), room.reach(forward()) - 1).above(UP));
	}

	/** The middle of the floor. */
	public Vec3 middle() {
		return Vec3.atBottomCenterOf(centre);
	}

	public AABB inside() {
		return room.inside(centre.subtract(room.floor()));
	}

	public List<LivingEntity> within() {
		return level.getEntitiesOfClass(LivingEntity.class, inside(), LivingEntity::isAlive);
	}
}
