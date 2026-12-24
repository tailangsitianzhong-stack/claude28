package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Server -> Client: what a technique of a weapon puts into the world. What the values mean depends on {@code what}. */
public record TechniqueShowPayload(int player, int what, Vec3 at, Vec3 to, float turn, float size, int ticks) implements CustomPacketPayload {
	/** The five cuts and the bolt of the thunder sword, on the floor at {@code at}, facing {@code turn}. */
	public static final int STORM = 0;
	/** Lightning is around the player for so many {@code ticks}. */
	public static final int AURA = 1;
	/** The player blinks from {@code at} to {@code to} (feet) and cuts; {@code ticks} is 1 for a cut from the left. */
	public static final int BLINK = 2;
	/** A piece of the lava crack begins at {@code at} and faces {@code turn}; {@code size} is how much of its length there is room for, {@code ticks} counts them. */
	public static final int CRACK = 3;
	/** The huge cut of the sun greatsword flies from {@code at} to {@code to}, tilted by {@code turn}. */
	public static final int SUN_CUT = 4;
	/** That of the umbral scythe, which breaks apart there; and one of the five it breaks into. */
	public static final int UMBRAL_CUT = 5;
	public static final int SHARD = 6;
	/** The player has vanished from {@code at} and comes out of the sand at {@code to}, facing {@code turn}. */
	public static final int APPEAR = 7;
	/** A cloud of sand hangs at {@code at} for so many {@code ticks}. */
	public static final int CLOUD = 8;
	/** A root runs through the ground from {@code at} to {@code to}, facing {@code turn}. */
	public static final int ROOT = 9;
	/** Roots hold somebody whose feet are at {@code at}: the entity with the id {@code ticks}, for {@code size} times those of a human. */
	public static final int ROOTS = 10;
	/** The place of a pillar of fire is marked at {@code at}; when it has come out, it burns for so many {@code ticks}. */
	public static final int PILLAR = 11;
	/** The entity with the id {@code player}, {@code size} times as large as a human, has been healed. */
	public static final int MEND = 12;
	/** The same is stronger for so many {@code ticks}. */
	public static final int MIGHT = 13;

	public static final CustomPacketPayload.Type<TechniqueShowPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("technique_show"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TechniqueShowPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TechniqueShowPayload::player,
			ByteBufCodecs.VAR_INT, TechniqueShowPayload::what,
			Vec3.STREAM_CODEC, TechniqueShowPayload::at,
			Vec3.STREAM_CODEC, TechniqueShowPayload::to,
			ByteBufCodecs.FLOAT, TechniqueShowPayload::turn,
			ByteBufCodecs.FLOAT, TechniqueShowPayload::size,
			ByteBufCodecs.VAR_INT, TechniqueShowPayload::ticks,
			TechniqueShowPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
