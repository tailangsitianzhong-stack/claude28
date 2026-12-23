package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server: the player is about to strike with the umbral scythe at full strength, which sends a cut flying.
 * {@code step} is 0 or 1 (the sweep and the sweep back); {@code aimed} is the id of the enemy to send it at, or -1.
 * Sent just before the game's own attack.
 */
public record ScytheReapPayload(int step, int aimed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScytheReapPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("scythe_reap"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ScytheReapPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ScytheReapPayload::step,
			ByteBufCodecs.VAR_INT, ScytheReapPayload::aimed,
			ScytheReapPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
