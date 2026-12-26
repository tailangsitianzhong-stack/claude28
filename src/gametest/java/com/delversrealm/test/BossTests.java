package com.delversrealm.test;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.DungeonRecord;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Phase 3-4: what a boss gives. The fights themselves are tested in client/BossClientTest. */
public class BossTests {
	@GameTest
	public void everyRewardChestHasDrillCores(GameTestHelper ctx) {
		Object[][] themes = {{"ruins", ModItems.CITADEL_CREST}, {"crystal", ModItems.COLOSSUS_HEART}, {"ember", ModItems.FORGE_SPARK}, {"ocean", ModItems.LEVIATHAN_PEARL},
				{"storm", ModItems.STORM_CREST}, {"blood", ModItems.REAPER_SKULL}};
		for (Object[] theme : themes) {
			rewards(ctx, (String) theme[0], (Item) theme[1]);
		}
		ctx.succeed();
	}

	private static void rewards(GameTestHelper ctx, String theme, Item crest) {
		var table = ctx.getLevel().getServer().reloadableRegistries()
				.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id("chests/dungeon_reward_" + theme)));
		LootParams params = new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, ctx.absoluteVec(net.minecraft.world.phys.Vec3.ZERO)).create(LootContextParamSets.CHEST);
		int charters = 0;
		int two = 0;
		for (int i = 0; i < 200; i++) {
			List<ItemStack> loot = table.getRandomItems(params, i + 1L);
			int cores = loot.stream().filter(s -> s.is(ModItems.DRILL_CORE)).mapToInt(ItemStack::getCount).sum();
			ctx.assertTrue(cores == 1 || cores == 2, "one or two cores, got " + cores);
			two += cores == 2 ? 1 : 0;
			int crests = loot.stream().filter(s -> s.is(crest)).mapToInt(ItemStack::getCount).sum();
			ctx.assertTrue(crests == 1, "one crest of the " + theme + " boss, got " + crests);
			charters += loot.stream().anyMatch(s -> s.is(CompanionItems.PARTY_CHARTER)) ? 1 : 0;
		}
		ctx.assertTrue(two > 50 && two < 150, "both happen: " + two);
		ctx.assertTrue(charters > 15 && charters < 75, "a charter now and then: " + charters);
	}

	@GameTest
	public void theFirstVictoryOverEachBossGivesACharter(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		ctx.assertTrue(DungeonRecord.win(player, DungeonTheme.RUINS) && !DungeonRecord.win(player, DungeonTheme.RUINS), "once per theme");
		ctx.assertTrue(DungeonRecord.win(player, DungeonTheme.EMBER), "another theme counts again");
		ctx.assertTrue(player.getInventory().countItem(CompanionItems.PARTY_CHARTER) == 2 && DungeonRecord.of(player).size() == 2, "two charters");
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void chartersCannotBeCrafted(GameTestHelper ctx) {
		ItemStack gold = new ItemStack(Items.GOLD_INGOT);
		CraftingInput input = CraftingInput.of(2, 2, List.of(new ItemStack(CompanionItems.EMPTY_CONTRACT), new ItemStack(Items.DIAMOND), gold, gold));
		ctx.assertTrue(ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).isEmpty(), "no recipe");
		ctx.succeed();
	}
}
