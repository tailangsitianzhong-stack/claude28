package com.babyoil;

import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod("babyoil")
public final class OnNeoForge {
	public OnNeoForge(IEventBus bus) {
		bus.addListener(RegisterEvent.class, event -> {
			event.register(Registries.BLOCK, to -> BabyOil.blocks(to::register));
			event.register(Registries.ENTITY_TYPE, to -> BabyOil.entities(to::register));
			event.register(Registries.ITEM, to -> BabyOil.items(to::register));
		});
	}
}
