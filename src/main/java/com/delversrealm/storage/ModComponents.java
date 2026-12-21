package com.delversrealm.storage;

import com.delversrealm.DelversRealm;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModComponents {
	public static final DataComponentType<StorageContents> STORAGE = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			DelversRealm.id("storage"),
			DataComponentType.<StorageContents>builder()
					.persistent(StorageContents.CODEC)
					.networkSynchronized(StorageContents.STREAM_CODEC)
					.build());

	private ModComponents() {}

	public static void init() {
		// Class loading registers the component.
	}
}
