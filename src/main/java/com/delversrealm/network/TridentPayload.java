package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: what becomes of a player's trident that has been thrown, or a rush with it. */
public record TridentPayload(int player, int step, Vec3 at, Vec3 to, int ticks) implements CustomPacketPayload {
	/** Leaves the hand at {@code at} for {@code to}, where nothing stops it before. */
	public static final int THROWN = 0;
	/** Turns round at {@code at} and is back in the hand after {@code ticks}; {@code STRUCK}: with a burst, as it struck something. */
	public static final int TURNED = 1;
	public static final int STRUCK = 2;
	/** The player rushes off in the direction {@code to}. */
	public static final int RUSH = 3;
	/** The rush ends with a burst at {@code at}. */
	public static final int BURST = 4;

	public static final CustomPacketPayload.Type<TridentPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("trident"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TridentPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TridentPayload::player,
			ByteBufCodecs.VAR_INT, TridentPayload::step,
			Vec3.STREAM_CODEC, TridentPayload::at,
			Vec3.STREAM_CODEC, TridentPayload::to,
			ByteBufCodecs.VAR_INT, TridentPayload::ticks,
			TridentPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
