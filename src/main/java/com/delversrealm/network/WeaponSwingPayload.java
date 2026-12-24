package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client -> Server: the player starts a swing with one of the weapons of the realms. {@code step} counts the swings that
 * follow one another, or is below 0 for a stroke with a key of its own ({@code WeaponSwings.SECOND}, {@code THIRD}); {@code aimed} is the id of whoever is under the crosshair, or -1.
 */
public record WeaponSwingPayload(int step, int aimed) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WeaponSwingPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("weapon_swing"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponSwingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, WeaponSwingPayload::step,
			ByteBufCodecs.VAR_INT, WeaponSwingPayload::aimed,
			WeaponSwingPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
