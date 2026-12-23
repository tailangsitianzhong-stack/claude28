package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: a player does something with the verdant whip. */
public record WhipPayload(int player, int step, Vec3 at, float yaw) implements CustomPacketPayload {
	/** Sends the vine to {@code at}. */
	public static final int PULL = 0;
	/** Is drawn to {@code at} by it. */
	public static final int FLY = 1;
	/** Raises the whip to strike the ground. */
	public static final int BIND = 2;
	/** Thorns grow out of the ground from {@code at} on, that way. */
	public static final int THORNS = 3;
	/** The lash cracks there. */
	public static final int SNAP = 4;

	public WhipPayload(int player, int step, Vec3 at) {
		this(player, step, at, 0.0f);
	}

	public static final CustomPacketPayload.Type<WhipPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("whip"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WhipPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, WhipPayload::player,
			ByteBufCodecs.VAR_INT, WhipPayload::step,
			Vec3.STREAM_CODEC, WhipPayload::at,
			ByteBufCodecs.FLOAT, WhipPayload::yaw,
			WhipPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
