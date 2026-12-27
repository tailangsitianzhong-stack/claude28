package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> Client: the ground shakes under the player, by so many degrees at first and for so many ticks. */
public record ShakePayload(float strength, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShakePayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("shake"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, ShakePayload::strength,
			ByteBufCodecs.VAR_INT, ShakePayload::ticks, ShakePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
