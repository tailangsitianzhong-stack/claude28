package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: dash at the distant enemy (entity id) the player attacked with the thunder sword. */
public record ThunderDashPayload(int target) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ThunderDashPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("thunder_dash"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ThunderDashPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(ThunderDashPayload::new, ThunderDashPayload::target).cast();

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
