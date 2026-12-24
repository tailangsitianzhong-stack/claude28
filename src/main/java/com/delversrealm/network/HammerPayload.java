package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: a player's great hammer flies off, or sends a wave ahead. */
public record HammerPayload(int player, int step, Vec3 from, Vec3 way, float width, int ticks) implements CustomPacketPayload {
	/** Leaves the hand at {@code from}, flies as far as {@code way} and {@code width} to the side, and is back after {@code ticks}. */
	public static final int THROWN = 0;
	/** A wave runs from {@code from} as far as {@code way}. */
	public static final int WAVE = 1;
	/** Like {@link #THROWN}, but it is the umbral scythe. */
	public static final int THROWN_SCYTHE = 2;
	/** The two blades of the sand king, each with a flight of its own: that of the leading hand and that of the other. */
	public static final int THROWN_SUN = 3;
	public static final int THROWN_WIND = 4;
	/** Like {@link #THROWN}, but it is the axe of the withered king. */
	public static final int THROWN_AXE = 5;

	public static final CustomPacketPayload.Type<HammerPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("hammer"));

	public static final StreamCodec<RegistryFriendlyByteBuf, HammerPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, HammerPayload::player,
			ByteBufCodecs.VAR_INT, HammerPayload::step,
			Vec3.STREAM_CODEC, HammerPayload::from,
			Vec3.STREAM_CODEC, HammerPayload::way,
			ByteBufCodecs.FLOAT, HammerPayload::width,
			ByteBufCodecs.VAR_INT, HammerPayload::ticks,
			HammerPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
