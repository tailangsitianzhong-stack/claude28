package com.laserdodge;

import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Payloads {
	private Payloads() {}

	/** Server to client: a game begins there, or, without a square, is over. */
	public record Game(Optional<Square> square) implements CustomPacketPayload {
		public static final Type<Game> TYPE = new Type<>(LaserDodge.id("game"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Game> CODEC = ByteBufCodecs.optional(Square.CODEC).map(Game::new, Game::square);

		@Override
		public Type<Game> type() {
			return TYPE;
		}
	}

	/** Server to client: that one comes now. */
	public record Launch(Wave wave) implements CustomPacketPayload {
		public static final Type<Launch> TYPE = new Type<>(LaserDodge.id("launch"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Launch> CODEC = Wave.CODEC.map(Launch::new, Launch::wave);

		@Override
		public Type<Launch> type() {
			return TYPE;
		}
	}

	/** Client to server: that one has hit me. The player's own game decides, as only it knows both where one stands and what one sees. */
	public record Hit(int wave) implements CustomPacketPayload {
		public static final Type<Hit> TYPE = new Type<>(LaserDodge.id("hit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Hit> CODEC = ByteBufCodecs.VAR_INT.map(Hit::new, Hit::wave).cast();

		@Override
		public Type<Hit> type() {
			return TYPE;
		}
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Game.TYPE, Game.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Launch.TYPE, Launch.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Hit.TYPE, Hit.CODEC);
	}
}
