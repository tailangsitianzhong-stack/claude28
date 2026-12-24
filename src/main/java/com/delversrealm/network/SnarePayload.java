package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: thorns grow around somebody {@code width} blocks wide who stands at {@code at}, and stay for {@code ticks}. */
public record SnarePayload(Vec3 at, float width, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SnarePayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("snare"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SnarePayload> CODEC = StreamCodec.composite(
			Vec3.STREAM_CODEC, SnarePayload::at,
			ByteBufCodecs.FLOAT, SnarePayload::width,
			ByteBufCodecs.VAR_INT, SnarePayload::ticks,
			SnarePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
