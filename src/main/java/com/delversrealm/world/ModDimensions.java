package com.delversrealm.world;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonData;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.ruins.AbyssSites;
import com.delversrealm.ruins.GreatRuins;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** The mod's dimensions, and what happens when a player travels between any two dimensions. */
public final class ModDimensions {
	public static final ResourceKey<Level> CRYSTAL_CAVERNS = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("crystal_caverns"));
	public static final ResourceKey<Level> FORGOTTEN_RUINS = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("forgotten_ruins"));
	public static final ResourceKey<Level> ABYSSAL_KINGDOM = ResourceKey.create(Registries.DIMENSION, DelversRealm.id("abyssal_kingdom"));

	private ModDimensions() {}

	public static void init() {
		Registry.register(BuiltInRegistries.FEATURE, DelversRealm.id("crystal_spike"), new CrystalSpikeFeature(CrystalSpikeFeature.Config.CODEC));
		GreatRuins.init();
		AbyssSites.init();
		RealmGate.init();
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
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
								: dungeon.layout().infusion != null ? "dungeon.delversrealm.subtitle." + dungeon.layout().infusion.id : dungeon.layout().theme.isForgotten() ? "dungeon.delversrealm.subtitle.forgotten"
								: dungeon.layout().theme.isDeep() ? "dungeon.delversrealm.subtitle.deep" : "dungeon.delversrealm.subtitle").withStyle(ChatFormatting.GRAY)));
			}
		});
	}

	public static void showTitle(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}
}
