package com.delversrealm.network;

import com.delversrealm.DelversRealm;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> Client: a player starts a motion with one of the weapons of the realms. */
public record WeaponMotionPayload(int player, int motion) implements CustomPacketPayload {
	public static final int SWING1 = 0;
	public static final int SWING2 = 1;
	public static final int SLAM = 2;
	public static final int IGNITE = 3;
	public static final int REAP = 4;
	public static final int REAP_BACK = 5;
	public static final int SLASH = 6;
	public static final int THRUST = 7;
	public static final int THROW = 8;
	public static final int LASH = 9;
	public static final int SWEEP = 10;
	public static final int FLURRY = 11;
	public static final int KNOCK = 12;
	public static final int SMASH = 13;
	public static final int BLAST = 14;
	public static final int HURL = 15;

	public static final CustomPacketPayload.Type<WeaponMotionPayload> TYPE = new CustomPacketPayload.Type<>(DelversRealm.id("weapon_motion"));

	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponMotionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, WeaponMotionPayload::player,
			ByteBufCodecs.VAR_INT, WeaponMotionPayload::motion,
			WeaponMotionPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
