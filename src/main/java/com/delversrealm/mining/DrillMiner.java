package com.delversrealm.mining;

import com.delversrealm.item.DrillItem;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Breaks a square area (perpendicular to the mined face) when a player mines with a {@link DrillItem}. */
public final class DrillMiner {
	/** Face the player was looking at when the break started, captured before the block disappears. */
	private static final Map<UUID, Direction> FACES = new ConcurrentHashMap<>();

	private DrillMiner() {}

	public static void init() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (!level.isClientSide() && player.getMainHandItem().getItem() instanceof DrillItem) {
				Direction face = lookedFace(player, pos);
				if (face != null) {
					FACES.put(player.getUUID(), face);
				}
			}
			return true;
		});
		PlayerBlockBreakEvents.CANCELED.register((level, player, pos, state, blockEntity) -> FACES.remove(player.getUUID()));
		PlayerBlockBreakEvents.AFTER.register(DrillMiner::onBlockBroken);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FACES.remove(handler.getPlayer().getUUID()));
	}

	private static Direction lookedFace(Player player, BlockPos expected) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1.0f).scale(player.blockInteractionRange() + 1.0));
		BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(expected)) {
			return hit.getDirection();
		}
		return null;
	}

	private static void onBlockBroken(Level level, Player player, BlockPos origin, BlockState state, BlockEntity blockEntity) {
		Direction face = FACES.remove(player.getUUID());
		if (face == null || !(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (BulkBreak.isActive(player) || BulkBreak.isCreativeMode(serverPlayer)) {
			return;
		}
		if (!(player.getMainHandItem().getItem() instanceof DrillItem drill)) {
			return;
		}

		int r = drill.radius();
		BulkBreak.begin(player);
		try {
			for (int a = -r; a <= r; a++) {
				for (int b = -r; b <= r; b++) {
					if (a == 0 && b == 0) {
						continue;
					}
					ItemStack tool = player.getMainHandItem();
					// Stop before the drill breaks so a wide sweep never destroys it.
					if (tool.isEmpty() || !(tool.getItem() instanceof DrillItem)
							|| BulkBreak.isToolNearlyBroken(tool)) {
						return;
					}
					BlockPos pos = switch (face.getAxis()) {
						case X -> origin.offset(0, a, b);
						case Y -> origin.offset(a, 0, b);
						case Z -> origin.offset(a, b, 0);
					};
					if (canBreak(serverLevel, pos, tool)) {
						serverPlayer.gameMode.destroyBlock(pos);
					}
				}
			}
		} finally {
			BulkBreak.end(player);
		}
	}

	private static boolean canBreak(ServerLevel level, BlockPos pos, ItemStack tool) {
		BlockState target = level.getBlockState(pos);
		return !target.isAir()
				&& target.getDestroySpeed(level, pos) >= 0.0f        // skip bedrock etc.
				&& level.getBlockEntity(pos) == null                 // never sweep up chests/furnaces
				&& tool.isCorrectToolForDrops(target);
	}
}
