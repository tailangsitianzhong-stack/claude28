package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: the player pressed the key for the weapon's skill (the flames of the sun greatsword, the rush of the trident, the thorns of the whip, the throw of the hammer). */
public record WeaponSkillPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WeaponSkillPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("weapon_skill"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponSkillPayload> CODEC = StreamCodec.unit(new WeaponSkillPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
