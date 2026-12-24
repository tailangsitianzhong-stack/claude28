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
	/** The techniques of the first three weapons. */
	public static final int STORM = 16;
	public static final int SURGE = 17;
	public static final int BLINK1 = 18;
	public static final int BLINK2 = 19;
	public static final int FISSURE = 20;
	public static final int SUN_GATHER = 21;
	public static final int SUN_BREAK = 22;
	public static final int WHIRL = 23;
	public static final int WHIRL_THROW = 24;
	public static final int UMBRAL_GATHER = 25;
	public static final int GREAT_REAP = 26;
	/** What the player was doing is over before its time. */
	public static final int STOP = 27;
	/** The four cuts of the twin blades and what else they do. */
	public static final int TWIN1 = 28;
	public static final int TWIN2 = 29;
	public static final int TWIN3 = 30;
	public static final int TWIN4 = 31;
	public static final int VANISH = 32;
	public static final int BACKSTAB = 33;
	public static final int FRENZY = 34;
	public static final int SANDSTORM = 35;
	public static final int BLADES = 36;
	/** The mist longbow: struck with to either side, let go after it was drawn, and its three techniques. */
	public static final int SWIPE1 = 37;
	public static final int SWIPE2 = 38;
	public static final int SHOOT = 39;
	public static final int RAIN = 40;
	public static final int BACKSTEP = 41;
	public static final int MIST_SHOT = 42;
	/** The axe of the withered king: its two swings, spun until it is let go, and its three techniques. */
	public static final int CLEAVE1 = 43;
	public static final int CLEAVE2 = 44;
	public static final int SPIN = 45;
	public static final int SPIN_END = 46;
	public static final int ROOT_BIND = 47;
	public static final int GUARD_BREAK = 48;
	public static final int AXE_THROW = 49;
	/** The soulfire staff: its two throws and its four techniques. */
	public static final int BOLT1 = 50;
	public static final int BOLT2 = 51;
	public static final int PILLAR = 52;
	public static final int HEAL = 53;
	public static final int EMPOWER = 54;
	public static final int FLAME_RING = 55;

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
