package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: what leaves a player's mist longbow. */
public record BowPayload(int player, int what, int arrow, Vec3 at, int ticks) implements CustomPacketPayload {
	/** Arrow number {@code arrow} is on its way to {@code at}, where it ends unless it hits somebody before; one for each of the ways to shoot. */
	public static final int SHOT = 0;
	public static final int BACKSTEP_SHOT = 1;
	public static final int MIST_SHOT = 2;
	/** One goes up into the air. */
	public static final int RAIN_SHOT = 3;
	/** That arrow has struck somebody at {@code at}. */
	public static final int HIT = 4;
	/** Arrows rain down at {@code at}, or a mist lies there, for so many {@code ticks}. */
	public static final int RAIN = 5;
	public static final int MIST = 6;

	public static final CustomPacketPayload.Type<BowPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("bow"));

	public static final StreamCodec<RegistryFriendlyByteBuf, BowPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, BowPayload::player,
			ByteBufCodecs.VAR_INT, BowPayload::what,
			ByteBufCodecs.VAR_INT, BowPayload::arrow,
			Vec3.STREAM_CODEC, BowPayload::at,
			ByteBufCodecs.VAR_INT, BowPayload::ticks,
			BowPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
