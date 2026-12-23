package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: a cut of the umbral scythe flies from {@code from} to {@code to}, where it fades. */
public record ScytheSlashPayload(Vec3 from, Vec3 to) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScytheSlashPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("scythe_slash"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ScytheSlashPayload> CODEC = StreamCodec.composite(
			Vec3.STREAM_CODEC, ScytheSlashPayload::from,
			Vec3.STREAM_CODEC, ScytheSlashPayload::to,
			ScytheSlashPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
