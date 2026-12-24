package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: a ball of fire from a player's soulfire staff. Both sides work out its way, see {@link com.delversrealm.item.SoulBall}. */
public record SoulBallPayload(int player, int what, int ball, Vec3 at, Vec3 way, int target) implements CustomPacketPayload {
	/** Ball number {@code ball} leaves the eyes at {@code at} towards {@code way} and bends to the entity {@code target} (-1 for nobody); one for each of the two throws. */
	public static final int BOLT1 = 0;
	public static final int BOLT2 = 1;
	/** That ball has burst at {@code at}. */
	public static final int HIT = 2;

	public static final CustomPacketPayload.Type<SoulBallPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("soul_ball"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SoulBallPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SoulBallPayload::player,
			ByteBufCodecs.VAR_INT, SoulBallPayload::what,
			ByteBufCodecs.VAR_INT, SoulBallPayload::ball,
			Vec3.STREAM_CODEC, SoulBallPayload::at,
			Vec3.STREAM_CODEC, SoulBallPayload::way,
			ByteBufCodecs.VAR_INT, SoulBallPayload::target,
			SoulBallPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
