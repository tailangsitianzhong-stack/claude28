package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Server -> Client: a step of a player's dash with the thunder sword. {@code from} and {@code to} are the feet of the
 * player before and after a blink; for the blow {@code to} is the feet of the enemy.
 */
public record DashPayload(int player, int step, Vec3 from, Vec3 to) implements CustomPacketPayload {
	public static final int START = 0;
	public static final int BLINK = 1;
	public static final int BLOW = 2;

	public static final CustomPacketPayload.Type<DashPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("dash"));

	public static final StreamCodec<RegistryFriendlyByteBuf, DashPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DashPayload::player,
			ByteBufCodecs.VAR_INT, DashPayload::step,
			Vec3.STREAM_CODEC, DashPayload::from,
			Vec3.STREAM_CODEC, DashPayload::to,
			DashPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
