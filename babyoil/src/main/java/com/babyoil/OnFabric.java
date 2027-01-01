package com.babyoil;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class OnFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		BabyOil.blocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
		BabyOil.entities((id, type) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type));
		BabyOil.items((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
	}
}
