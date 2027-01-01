package com.babyoil;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** All there is. It is made when a loader asks for it, blocks first. */
public final class BabyOil {
	public static final String ID = "babyoil";
	/** Blue ice has 0.989. A puddle may have more than 1, as only who walks in it slides on it, and the game takes nine tenths of it for them. */
	private static final float SLIPPERY = 0.989F;

	public static Block BOTTLE, PUDDLE, POOL;
	public static EntityType<Thrown.Oil> THROWN_OIL;
	public static EntityType<Thrown.Soap> THROWN_SOAP;
	public static EntityType<OilGolem> GOLEM;
	public static Item OIL, SOAP, EGG;

	private BabyOil() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	private static BlockBehaviour.Properties block(String name) {
		return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id(name)));
	}

	private static Item.Properties item(String name) {
		return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name)));
	}

	public static void blocks(BiConsumer<Identifier, Block> to) {
		BOTTLE = new BottleBlock(block("baby_oil").mapColor(MapColor.COLOR_PINK).instabreak().noOcclusion().sound(SoundType.SLIME_BLOCK).pushReaction(PushReaction.DESTROY));
		PUDDLE = new PuddleBlock(block("puddle").mapColor(MapColor.SAND).instabreak().noCollision().noOcclusion().replaceable().noLootTable().friction(1.04F).sound(SoundType.HONEY_BLOCK).pushReaction(PushReaction.DESTROY));
		POOL = new PoolBlock(block("pool").mapColor(MapColor.SAND).strength(0.3F).noOcclusion().noLootTable().friction(SLIPPERY).sound(SoundType.HONEY_BLOCK));
		to.accept(id("baby_oil"), BOTTLE);
		to.accept(id("puddle"), PUDDLE);
		to.accept(id("pool"), POOL);
	}

	public static void entities(BiConsumer<Identifier, EntityType<?>> to) {
		THROWN_OIL = entity("thrown_oil", EntityType.Builder.<Thrown.Oil>of(Thrown.Oil::new, MobCategory.MISC).noLootTable().sized(0.35F, 0.35F).clientTrackingRange(4).updateInterval(10));
		THROWN_SOAP = entity("thrown_soap", EntityType.Builder.<Thrown.Soap>of(Thrown.Soap::new, MobCategory.MISC).noLootTable().sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10));
		GOLEM = entity("oil_golem", EntityType.Builder.of(OilGolem::new, MobCategory.MONSTER).noLootTable().sized(2.4F, 5.0F).eyeHeight(4.5F).fireImmune().clientTrackingRange(10));
		to.accept(id("thrown_oil"), THROWN_OIL);
		to.accept(id("thrown_soap"), THROWN_SOAP);
		to.accept(id("oil_golem"), GOLEM);
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		return builder.build(ResourceKey.create(Registries.ENTITY_TYPE, id(name)));
	}

	public static void items(BiConsumer<Identifier, Item> to) {
		OIL = new Thrown.OilItem(BOTTLE, item("baby_oil").useBlockDescriptionPrefix());
		SOAP = new Thrown.SoapItem(item("soap"));
		EGG = new SpawnEggItem(item("oil_golem_spawn_egg").spawnEgg(GOLEM));
		to.accept(id("baby_oil"), OIL);
		to.accept(id("soap"), SOAP);
		to.accept(id("oil_golem_spawn_egg"), EGG);
	}

	/** In the creative menu, with the tools. */
	public static List<ItemStack> shown() {
		return List.of(new ItemStack(OIL), new ItemStack(SOAP), new ItemStack(EGG));
	}
}
