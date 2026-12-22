package com.delversrealm.companion;

import com.delversrealm.DelversRealm;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> COMPANION_KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, DelversRealm.id("companion"));

	public static final EntityType<CompanionEntity> COMPANION = Registry.register(BuiltInRegistries.ENTITY_TYPE, COMPANION_KEY,
			EntityType.Builder.of(CompanionEntity::new, MobCategory.CREATURE)
					// A little smaller than a player: 1.5 blocks tall (the model is scaled to match in CompanionRenderer).
					// The chibi redesign (about 1.3 blocks, eye height 0.95) is on hold; see PLAN.md Phase 2-5b.
					.sized(0.5f, 1.5f)
					.eyeHeight(1.35f)
					.clientTrackingRange(10)
					.build(COMPANION_KEY));

	private ModEntities() {}

	public static void init() {
		FabricDefaultAttributeRegistry.register(COMPANION, CompanionEntity.createAttributes());
	}
}
