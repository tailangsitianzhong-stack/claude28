package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: the player pressed or let go of the key for one of the techniques of the weapon in hand ({@code WeaponSwings.SECOND}, {@code THIRD} or {@code SKILL}). */
public record TechniquePayload(int key, boolean down) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TechniquePayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("technique"));

	public static final StreamCodec<RegistryFriendlyByteBuf, TechniquePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, TechniquePayload::key,
			ByteBufCodecs.BOOL, TechniquePayload::down,
			TechniquePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
