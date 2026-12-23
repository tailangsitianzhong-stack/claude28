package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server: the player starts the next blow of the sun greatsword. {@code step} is 0, 1 or 2 (swing, swing back,
 * slam); {@code aimed} is the id of the enemy under the crosshair, or -1.
 */
public record SunSwingPayload(int step, int aimed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SunSwingPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("sun_swing"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SunSwingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SunSwingPayload::step,
			ByteBufCodecs.VAR_INT, SunSwingPayload::aimed,
			SunSwingPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
