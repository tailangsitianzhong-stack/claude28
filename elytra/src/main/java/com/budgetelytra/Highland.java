package com.budgetelytra;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The place where it happens: a dimension that has nothing but the village in it and in which it is always highland. */
public final class Highland {
	public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(BudgetElytra.ID, "highland"));
	/** Where the player waits, unseen, while somebody else plays them: in the middle, so that all of it is loaded. */
	private static final Vec3 WAITS = new Vec3(16.5, Terrain.floor(16.5, -2.5, 70), -2.5);
	/** Under all of it, once it is built. */
	private static final BlockPos BUILT = new BlockPos(0, 1, 0);
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;

	private record From(ResourceKey<Level> level, Vec3 at, float yaw, float pitch) {}

	private static final Map<UUID, From> FROM = new HashMap<>();

	private Highland() {}

	static void clear() {
		FROM.clear();
	}

	/** Takes the player there; whether they have been there already. */
	static boolean enter(ServerPlayer player) {
		ServerLevel level = player.level().getServer().getLevel(KEY);
		boolean there = player.level() == level;
		if (!there) {
			FROM.put(player.getUUID(), new From(player.level().dimension(), player.position(), player.getYRot(), player.getXRot()));
		}
		if (!level.getBlockState(BUILT).is(Blocks.CHISELED_DEEPSLATE)) {
			build(level);
		}
		player.teleportTo(level, WAITS.x, WAITS.y, WAITS.z, Set.of(), 0, 0, true);
		player.resetFallDistance();
		return there;
	}

	private static void build(ServerLevel level) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = Terrain.X; x < Terrain.X + Terrain.WIDE; x++) {
			for (int z = Terrain.Z; z < Terrain.Z + Terrain.LONG; z++) {
				for (int y = Terrain.Y; y < Terrain.Y + Terrain.HIGH; y++) {
					BlockState state = Terrain.state(x, y, z);
					if (state != null && !state.isAir()) {
						level.setBlock(pos.set(x, y, z), state, FLAGS);
					}
				}
			}
		}
		level.setBlock(BUILT, Blocks.CHISELED_DEEPSLATE.defaultBlockState(), FLAGS);
	}

	/** Back to where they came from. */
	static boolean leave(ServerPlayer player) {
		if (player.level().dimension() != KEY) {
			return false;
		}
		From from = FROM.remove(player.getUUID());
		ServerLevel level = from == null ? null : player.level().getServer().getLevel(from.level());
		if (level == null) {
			level = player.level().getServer().overworld();
			BlockPos spawn = level.getRespawnData().pos();
			from = new From(level.dimension(), Vec3.atBottomCenterOf(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn)), 0, 0);
		}
		player.teleportTo(level, from.at().x, from.at().y, from.at().z, Set.of(), from.yaw(), from.pitch(), true);
		player.resetFallDistance();
		return true;
	}
}
