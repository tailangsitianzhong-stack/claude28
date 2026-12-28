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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The stage's two portals. They do not lead to the Nether: what goes into the one in the cave comes out of the one in the set above it, going
 * on the same way, and back. So there is no loading screen in the middle of a video.
 */
public final class Gates {
	/** Where each player was a tick ago. */
	private static final Map<UUID, Vec3> LAST = new HashMap<>();

	private Gates() {}

	static void clear() {
		LAST.clear();
	}

	/** Whether this is a portal of a stage: one with a lodestone or crying obsidian under its frame. */
	public static boolean ours(BlockGetter level, BlockPos pos) {
		return leads(level, pos) != 0;
	}

	/** How far up what goes through it comes out; 0 for a portal that is none of ours. */
	private static int leads(BlockGetter level, BlockPos pos) {
		BlockPos.MutableBlockPos at = pos.mutable();
		for (int down = 0; down < 6 && level.getBlockState(at).is(Blocks.NETHER_PORTAL); down++) {
			at.move(Direction.DOWN);
		}
		if (!level.getBlockState(at).is(Blocks.OBSIDIAN)) {
			return 0;
		}
		BlockState sign = level.getBlockState(at.move(Direction.DOWN));
		return sign.is(Blocks.LODESTONE) ? Terrain.ABOVE : sign.is(Blocks.CRYING_OBSIDIAN) ? -Terrain.ABOVE : 0;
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
				player.teleportTo(player.level(), 0, jump.y, 0, Relative.ALL, 0, 0, false);
				LAST.put(player.getUUID(), now.add(jump));
			}
		}
	}

	/** How far to move what has gone from before to now, if that took it through the middle of one of the portals the right way; else null. */
	public static Vec3 through(BlockGetter level, Vec3 before, Vec3 now) {
		BlockPos pos = BlockPos.containing(now.x, now.y + 0.1, now.z);
		BlockState state = level.getBlockState(pos);
		int up = state.is(Blocks.NETHER_PORTAL) ? leads(level, pos) : 0;
		if (up == 0) {
			return null;
		}
		double middle = pos.getX() + 0.5; // the stage always looks east
		boolean goes = up > 0 ? before.x < middle && now.x >= middle : before.x > middle && now.x <= middle;
		return goes ? new Vec3(0, up, 0) : null;
	}
}
