package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: the player fires the cannon they sit on. */
public record CannonPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<CannonPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("cannon"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CannonPayload> CODEC = StreamCodec.unit(new CannonPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
