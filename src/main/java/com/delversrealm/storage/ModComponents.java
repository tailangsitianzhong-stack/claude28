package com.delversrealm.storage;

import com.delversrealm.DelversRealm;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Unit;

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

	/** Arms and armour that sun shards have made stronger ({@code item/Infusion}). */
	public static final DataComponentType<Unit> SUNLIT = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("sunlit"),
			DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

	/** The same with the souls of the abyss. */
	public static final DataComponentType<Unit> ABYSSAL = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("abyssal"),
			DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

	/** How many sun shards or souls were poured into a thing that is not full yet. */
	public static final DataComponentType<Integer> INFUSED_POWER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("sun_power"),
			DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	/** On a sunlit or an abyssal key: the ids of the dungeons it was carried through ({@code item/InfusedKey}). */
	public static final DataComponentType<List<String>> CONQUERED = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("sun_conquered"),
			DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

	/** On a Key of the Sealed Throne: it has opened the gate there ({@code item/SealedKey}). */
	public static final DataComponentType<Unit> UNSEALED = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("unsealed"),
			DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

	private ModComponents() {}

	public static void init() {
		// Class loading registers the component.
	}
}
