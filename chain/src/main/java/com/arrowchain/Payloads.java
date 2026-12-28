package com.arrowchain;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class Payloads {
	private Payloads() {}

	/** Server to client: the scene begins on that stage, after so many ticks; it is only played there. */
	public record Start(BlockPos middle, Direction facing, int in) implements CustomPacketPayload {
		public static final Type<Start> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArrowChain.ID, "start"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Start> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Start::middle, Direction.STREAM_CODEC, Start::facing,
				ByteBufCodecs.VAR_INT, Start::in, Start::new);

		@Override
		public Type<Start> type() {
			return TYPE;
		}
	}

	/** Server to client: enough. */
	public record Stop() implements CustomPacketPayload {
		public static final Type<Stop> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArrowChain.ID, "stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Stop> CODEC = StreamCodec.unit(new Stop());

		@Override
		public Type<Stop> type() {
			return TYPE;
		}
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Start.TYPE, Start.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Stop.TYPE, Stop.CODEC);
	}
}
