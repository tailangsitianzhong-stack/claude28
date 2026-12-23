package com.delversrealm.client.guide;

import com.delversrealm.DelversRealm;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;

/**
 * The recipes the book shows: those of the client's recipe book that make or use something of this mod. Nothing is
 * written into the guide itself, so it says what the game really does (RecipeUnlock puts them all in the recipe book).
 */
public final class GuideRecipes {
	public enum Kind { SHAPED, SHAPELESS, FURNACE, STONECUTTER }

	/** @param inputs row by row for a shaped recipe; each slot lists what may lie in it, nothing for an empty one */
	public record Recipe(Kind kind, int width, List<List<ItemStack>> inputs, ItemStack result) {
		public int rows() {
			return (inputs.size() + width - 1) / width;
		}
	}

	public static List<Recipe> read(Minecraft minecraft) {
		ContextMap context = SlotDisplayContext.fromLevel(minecraft.level);
		Map<RecipeDisplayId, RecipeDisplayEntry> entries = new LinkedHashMap<>();
		minecraft.player.getRecipeBook().getCollections().forEach(c -> c.getRecipes().forEach(e -> entries.put(e.id(), e)));
		List<Recipe> recipes = new ArrayList<>();
		for (RecipeDisplayEntry entry : entries.values()) {
			Recipe recipe = of(entry.display(), context);
			if (recipe != null && !recipe.result().isEmpty()
					&& (ours(recipe.result()) || recipe.inputs().stream().flatMap(List::stream).anyMatch(GuideRecipes::ours))) {
				recipes.add(recipe);
			}
		}
		recipes.sort(Comparator.<Recipe, Kind>comparing(Recipe::kind, Comparator.comparing(k -> k == Kind.STONECUTTER || k == Kind.FURNACE))
				.thenComparing(r -> BuiltInRegistries.ITEM.getKey(r.result().getItem()).toString()).thenComparing(Recipe::kind));
		return recipes;
	}

	private static boolean ours(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(DelversRealm.MOD_ID);
	}

	private static Recipe of(RecipeDisplay display, ContextMap context) {
		return switch (display) {
			case ShapedCraftingRecipeDisplay d -> recipe(Kind.SHAPED, d.width(), d.ingredients(), d.result(), context);
			case ShapelessCraftingRecipeDisplay d -> recipe(Kind.SHAPELESS, Math.min(3, d.ingredients().size()), d.ingredients(), d.result(), context);
			case FurnaceRecipeDisplay d -> recipe(Kind.FURNACE, 1, List.of(d.ingredient()), d.result(), context);
			case StonecutterRecipeDisplay d -> recipe(Kind.STONECUTTER, 1, List.of(d.input()), d.result(), context);
			default -> null;
		};
	}

	private static Recipe recipe(Kind kind, int width, List<SlotDisplay> inputs, SlotDisplay result, ContextMap context) {
		return new Recipe(kind, width, inputs.stream().map(slot -> slot.resolveForStacks(context)).toList(), result.resolveForFirstStack(context));
	}

	private GuideRecipes() {}
}
