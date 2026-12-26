package com.delversrealm.companion;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** Companions go along when their owner travels between any two dimensions. */
public final class CompanionTravel {
	/** A companion travels along when it was near its owner this recently (in its own ticks). */
	private static final int NEAR_OWNER_GRACE = 60;

	private CompanionTravel() {}

	static void init() {
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (!Companions.realm().refusesCompanions(player)) {
				bring(player, origin, destination);
			} else if (!following(player, origin).isEmpty()) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.companions_wait").withStyle(ChatFormatting.YELLOW));
			}
		});
	}

	private static List<? extends CompanionEntity> following(ServerPlayer player, ServerLevel origin) {
		return origin.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c ->
				c.isAlive() && c.isOwnedBy(player) && c.getMode() != CompanionMode.STAY && c.wasNearOwner(NEAR_OWNER_GRACE));
	}

	/** Companions that are not told to stay follow their owner through any portal or teleport. Returns how many came. */
	public static int bring(ServerPlayer player, ServerLevel origin, ServerLevel destination) {
		List<? extends CompanionEntity> party = following(player, origin);
		Set<BlockPos> taken = new HashSet<>();
		for (CompanionEntity companion : party) {
			companion.stopRiding();
			companion.getNavigation().stop();
			companion.setTarget(null);
			companion.setPortalCooldown();
			companion.teleport(new TeleportTransition(destination, landing(destination, player, companion, taken), Vec3.ZERO, player.getYRot(), 0.0f, TeleportTransition.DO_NOTHING));
		}
		return party.size();
	}

	/** A free spot with solid ground close to the player (not inside a portal), or the player's own position. */
	private static Vec3 landing(ServerLevel level, ServerPlayer player, CompanionEntity companion, Set<BlockPos> taken) {
		for (BlockPos pos : BlockPos.withinManhattan(player.blockPosition(), 4, 2, 4)) {
			Vec3 spot = Vec3.atBottomCenterOf(pos);
			if (!taken.contains(pos) && !pos.equals(player.blockPosition()) && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
					&& level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
					&& !level.getBlockState(pos.below()).is(Blocks.MAGMA_BLOCK)
					&& level.noCollision(companion.getDimensions(companion.getPose()).makeBoundingBox(spot))) {
				taken.add(pos.immutable());
				return spot;
			}
		}
		return player.position();
	}
}
