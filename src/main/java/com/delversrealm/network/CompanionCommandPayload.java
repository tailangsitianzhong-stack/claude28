package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: give an order to one companion (entity id) or all ({@code -1}). */
public record CompanionCommandPayload(int command, int target) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CompanionCommandPayload> TYPE =
			new CustomPacketPayload.Type<>(DelversRealm.id("companion_command"));

	public static final StreamCodec<RegistryFriendlyByteBuf, CompanionCommandPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CompanionCommandPayload::command,
			ByteBufCodecs.INT, CompanionCommandPayload::target,
			CompanionCommandPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
