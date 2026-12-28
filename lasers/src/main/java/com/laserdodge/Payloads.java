package com.laserdodge;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Payloads {
	private Payloads() {}

	/** Server to client: a game begins there; the first wave comes after so many ticks. */
	public record Begin(Square square, Mode mode, int countdown) implements CustomPacketPayload {
		public static final Type<Begin> TYPE = new Type<>(LaserDodge.id("begin"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Begin> CODEC = StreamCodec.composite(Square.CODEC, Begin::square, Mode.CODEC, Begin::mode, ByteBufCodecs.VAR_INT, Begin::countdown, Begin::new);

		@Override
		public Type<Begin> type() {
			return TYPE;
		}
	}

	/** How a game ends. */
	public enum End {
		HIT, LEFT, CLEAR, STOPPED;

		static final StreamCodec<RegistryFriendlyByteBuf, End> CODEC = ByteBufCodecs.idMapper(i -> values()[Math.clamp(i, 0, values().length - 1)], End::ordinal).cast();
	}

	/** Server to client: it is over. */
	public record Over(End how) implements CustomPacketPayload {
		public static final Type<Over> TYPE = new Type<>(LaserDodge.id("over"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Over> CODEC = End.CODEC.map(Over::new, Over::how);

		@Override
		public Type<Over> type() {
			return TYPE;
		}
	}

	/** Server to client: so many are dodged by now. */
	public record Score(int dodged) implements CustomPacketPayload {
		public static final Type<Score> TYPE = new Type<>(LaserDodge.id("score"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Score> CODEC = ByteBufCodecs.VAR_INT.map(Score::new, Score::dodged).cast();

		@Override
		public Type<Score> type() {
			return TYPE;
		}
	}

	/** Client to server: the same once more. */
	public record Again() implements CustomPacketPayload {
		public static final Type<Again> TYPE = new Type<>(LaserDodge.id("again"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Again> CODEC = StreamCodec.unit(new Again());

		@Override
		public Type<Again> type() {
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
		PayloadTypeRegistry.clientboundPlay().register(Begin.TYPE, Begin.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Over.TYPE, Over.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Score.TYPE, Score.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Again.TYPE, Again.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Launch.TYPE, Launch.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Hit.TYPE, Hit.CODEC);
	}
}
