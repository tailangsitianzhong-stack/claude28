package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.delversrealm.storage.ModComponents;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import java.util.List;

/**
 * A shaped recipe that makes something better out of a piece of armour: enchantments, name and wear stay, as they do at
 * a smithing table. Only a trim is lost, since it could not be seen any more. With a result marked sunlit it is the sun
 * shards' upgrade, of a weapon as well: then the thing stays what it is and grows stronger, once.
 */
public record ArmorUpgradeRecipe(ShapedRecipe shaped) implements CraftingRecipe {
	public static final MapCodec<ArmorUpgradeRecipe> CODEC = ShapedRecipe.MAP_CODEC.xmap(ArmorUpgradeRecipe::new, ArmorUpgradeRecipe::shaped);
	public static final StreamCodec<RegistryFriendlyByteBuf, ArmorUpgradeRecipe> STREAM_CODEC = ShapedRecipe.STREAM_CODEC.map(ArmorUpgradeRecipe::new, ArmorUpgradeRecipe::shaped);
	public static final RecipeSerializer<ArmorUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

	static void init() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, DelversRealm.id("armor_upgrade"), SERIALIZER);
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		if (!shaped.matches(input, level)) {
			return false;
		}
		// what is sunlit already would take the shards and be no better for them
		return input.items().stream().noneMatch(stack -> stack.has(ModComponents.SUNLIT));
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		ItemStack result = shaped.assemble(input);
		for (ItemStack stack : input.items()) {
			if (stack.isDamageableItem()) { // the one that is not a material
				result.applyComponents(stack.getComponentsPatch());
				result.remove(DataComponents.TRIM);
			}
		}
		if (result.has(ModComponents.SUNLIT)) {
			SunUpgrade.strengthen(result);
		}
		return result;
	}

	@Override
	public RecipeSerializer<ArmorUpgradeRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	public CraftingBookCategory category() {
		return shaped.category();
	}

	@Override
	public String group() {
		return shaped.group();
	}

	@Override
	public boolean showNotification() {
		return shaped.showNotification();
	}

	@Override
	public PlacementInfo placementInfo() {
		return shaped.placementInfo();
	}

	@Override
	public List<RecipeDisplay> display() {
		return shaped.display();
	}
}
