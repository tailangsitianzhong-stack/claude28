package com.arrowchain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The stage's two portals. They do not lead to the Nether: what goes into the one in the cave comes out of the one in the set, going on the
 * same way, and back. So there is no loading screen in the middle of a video.
 */
public final class Gates {
	/** Where each player was a tick ago. */
	private static final Map<UUID, Vec3> LAST = new HashMap<>();

	private Gates() {}

	static void clear() {
		LAST.clear();
	}

	/** Whether this is a portal of a stage: one with a lodestone under its frame. */
	public static boolean ours(BlockGetter level, BlockPos pos) {
		BlockPos.MutableBlockPos at = pos.mutable();
		for (int down = 0; down < 6 && level.getBlockState(at).is(Blocks.NETHER_PORTAL); down++) {
			at.move(Direction.DOWN);
		}
		return level.getBlockState(at).is(Blocks.OBSIDIAN) && level.getBlockState(at.move(Direction.DOWN)).is(Blocks.LODESTONE);
	}

	static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Vec3 now = player.position();
			Vec3 before = LAST.put(player.getUUID(), now);
			if (before == null || before.distanceToSqr(now) > 4) { // teleported, not walked
				continue;
			}
			Vec3 jump = through(player.level(), before, now);
			if (jump != null) {
				player.teleportTo(player.level(), jump.x, 0, jump.z, Relative.ALL, 0, 0, false);
				LAST.put(player.getUUID(), now.add(jump));
			}
		}
	}

	/**
	 * How far to move what has gone from before to now, if that took it through the middle of one of the portals from its open side; else
	 * null. Behind each portal is rock, so the open side tells which of the two it is.
	 */
	public static Vec3 through(BlockGetter level, Vec3 before, Vec3 now) {
		BlockPos pos = BlockPos.containing(now.x, now.y + 0.1, now.z);
		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.NETHER_PORTAL) || !ours(level, pos)) {
			return null;
		}
		Direction.Axis plane = state.getValue(NetherPortalBlock.AXIS);
		Direction positive = plane == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
		Direction open = level.getBlockState(pos.relative(positive)).isSolid() ? positive.getOpposite() : positive;
		Vec3 middle = Vec3.atCenterOf(pos);
		Vec3 out = Vec3.atLowerCornerOf(open.getUnitVec3i());
		if (before.subtract(middle).dot(out) <= 0 || now.subtract(middle).dot(out) > 0) {
			return null;
		}
		return out.scale(-Arena.APART);
	}
}
