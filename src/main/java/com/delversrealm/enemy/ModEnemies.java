package com.delversrealm.enemy;

import com.delversrealm.DelversRealm;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/** The monsters made for this mod, and their spawn eggs. Which dungeon role each fills is set by the entity type tags. */
public final class ModEnemies {
	private static final List<Item> EGGS = new ArrayList<>();

	public static final EntityType<RuinSoldier> RUIN_SOLDIER = register("ruin_soldier", RuinSoldier::new, 0.7f, 1.3f, RuinSoldier.attributes());
	public static final EntityType<RuinArcher> RUIN_ARCHER = register("ruin_archer", RuinArcher::new, 0.6f, 1.3f, RuinArcher.attributes());
	public static final EntityType<RuinGolem> RUIN_GOLEM = register("ruin_golem", RuinGolem::new, 1.1f, 1.5f, RuinGolem.attributes());
	public static final EntityType<RuinAcolyte> RUIN_ACOLYTE = register("ruin_acolyte", RuinAcolyte::new, 0.7f, 1.5f, RuinAcolyte.attributes());
	public static final EntityType<RuinSeraph> RUIN_SERAPH = register("ruin_seraph", RuinSeraph::new, 1.2f, 3.0f, RuinSeraph.attributes());
	public static final EntityType<RuinKnightLord> RUIN_KNIGHT_LORD = register("ruin_knight_lord", RuinKnightLord::new, 2.4f, 5.8f, RuinKnightLord.attributes());

	private ModEnemies() {}

	private static <T extends RuinMonster> EntityType<T> register(String name, EntityType.EntityFactory<T> factory, float width, float height,
			AttributeSupplier.Builder attributes) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, DelversRealm.id(name));
		EntityType<T> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
				EntityType.Builder.of(factory, MobCategory.MONSTER).sized(width, height).eyeHeight(height * 0.75f).clientTrackingRange(10).build(key));
		FabricDefaultAttributeRegistry.register(type, attributes);
		ResourceKey<Item> egg = ResourceKey.create(Registries.ITEM, DelversRealm.id(name + "_spawn_egg"));
		EGGS.add(Registry.register(BuiltInRegistries.ITEM, egg, new SpawnEggItem(new Item.Properties().setId(egg).spawnEgg(type))));
		return type;
	}

	public static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> EGGS.forEach(output::accept));
	}
}
