package com.delversrealm.storage;

import com.delversrealm.DelversRealm;
import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

public final class ModComponents {
	public static final DataComponentType<StorageContents> STORAGE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("storage"),
			DataComponentType.<StorageContents>builder()
					.persistent(StorageContents.CODEC)
					.networkSynchronized(StorageContents.STREAM_CODEC)
					.build());

	/** Sun greatsword: blows that have landed since the last flames, and the game time it was last set alight. */
	public static final DataComponentType<Integer> SUN_CHARGE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("sun_charge"),
			DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).ignoreSwapAnimation().build());
	public static final DataComponentType<Long> SUN_IGNITED = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("sun_ignited"),
			DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).ignoreSwapAnimation().build());

	private ModComponents() {}

	public static void init() {
		// Class loading registers the component.
	}
}
