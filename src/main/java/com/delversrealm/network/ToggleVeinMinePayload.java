package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: set vein-miner on/off for the sending player. */
public record ToggleVeinMinePayload(boolean enabled) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ToggleVeinMinePayload> TYPE =
			new CustomPacketPayload.Type<>(DelversRealm.id("toggle_vein_mine"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ToggleVeinMinePayload> CODEC =
			ByteBufCodecs.BOOL.map(ToggleVeinMinePayload::new, ToggleVeinMinePayload::enabled).cast();

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
