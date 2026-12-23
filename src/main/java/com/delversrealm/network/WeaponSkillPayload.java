package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> Server: the player pressed the key that releases what the weapon has gathered (the flames of the sun greatsword). */
public record WeaponSkillPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WeaponSkillPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("weapon_skill"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponSkillPayload> CODEC = StreamCodec.unit(new WeaponSkillPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
