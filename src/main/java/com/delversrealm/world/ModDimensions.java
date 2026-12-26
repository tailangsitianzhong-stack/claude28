package com.delversrealm.world;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.dungeon.Courses;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/** The mod's dimensions, and what happens when a player travels between any two dimensions. */
public final class ModDimensions {
	public static final ResourceKey<Level> CRYSTAL_CAVERNS = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("crystal_caverns"));
	public static final ResourceKey<Level> FORGOTTEN_RUINS = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("forgotten_ruins"));
	public static final ResourceKey<Level> ABYSSAL_KINGDOM = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("abyssal_kingdom"));
	/** A companion travels along when it was near its owner this recently (in its own ticks). */
	private static final int NEAR_OWNER_GRACE = 60;

	private ModDimensions() {}

	public static void init() {
		Registry.register(BuiltInRegistries.FEATURE, DelversRealm.id("crystal_spike"), new CrystalSpikeFeature(CrystalSpikeFeature.Config.CODEC));
		GreatRuins.init();
		AbyssSites.init();
		RealmGate.init();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (destination.dimension() != Dungeons.DUNGEON || !Courses.isForgotten(player)) {
				bringCompanions(player, origin, destination);
			} else if (!following(player, origin).isEmpty()) {
				player.sendSystemMessage(Component.translatable("dungeon.delversrealm.companions_wait").withStyle(ChatFormatting.YELLOW));
			}
			if (destination.dimension() == CRYSTAL_CAVERNS) {
				showTitle(player, Component.translatable("dimension.delversrealm.crystal_caverns").withStyle(ChatFormatting.AQUA),
						Component.translatable("dimension.delversrealm.crystal_caverns.subtitle").withStyle(ChatFormatting.GRAY));
			} else if (destination.dimension() == FORGOTTEN_RUINS) {
				showTitle(player, Component.translatable("dimension.delversrealm.forgotten_ruins").withStyle(ChatFormatting.GOLD),
						Component.translatable("dimension.delversrealm.forgotten_ruins.subtitle").withStyle(ChatFormatting.GRAY));
			} else if (destination.dimension() == ABYSSAL_KINGDOM) {
				showTitle(player, Component.translatable("dimension.delversrealm.abyssal_kingdom").withStyle(ChatFormatting.AQUA),
						Component.translatable("dimension.delversrealm.abyssal_kingdom.subtitle").withStyle(ChatFormatting.GRAY));
			} else if (destination.dimension() == Dungeons.DUNGEON) {
				DungeonData.get(destination.getServer()).at(player.blockPosition()).ifPresent(dungeon -> showTitle(player, dungeon.layout().title(),
						Component.translatable(dungeon.layout().theme == DungeonTheme.ABYSS ? "dungeon.delversrealm.subtitle.abyss"
								: dungeon.layout().sunlit ? "dungeon.delversrealm.subtitle.sunlit" : dungeon.layout().theme.isForgotten() ? "dungeon.delversrealm.subtitle.forgotten"
								: dungeon.layout().theme.isDeep() ? "dungeon.delversrealm.subtitle.deep" : "dungeon.delversrealm.subtitle").withStyle(ChatFormatting.GRAY)));
			}
		});
	}

	private static List<? extends CompanionEntity> following(ServerPlayer player, ServerLevel origin) {
		return origin.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c ->
				c.isAlive() && c.isOwnedBy(player) && c.getMode() != CompanionMode.STAY && c.wasNearOwner(NEAR_OWNER_GRACE));
	}

	/** Companions that are not told to stay follow their owner through any portal or teleport. Returns how many came. */
	public static int bringCompanions(ServerPlayer player, ServerLevel origin, ServerLevel destination) {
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

	public static void showTitle(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}
}
