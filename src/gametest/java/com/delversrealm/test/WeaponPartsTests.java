package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.DungeonKeyItem;
import com.delversrealm.item.ModItems;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** The way to the weapons: keys to one theme, what its monsters leave and the parts made from that. */
public class WeaponPartsTests {
	private static ItemStack craft(GameTestHelper ctx, Item... items) {
		int size = items.length > 4 ? 3 : 2;
		CraftingInput input = CraftingInput.of(size, size, Arrays.stream(items).map(i -> i == null ? ItemStack.EMPTY : new ItemStack(i)).toList());
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest
	public void theGuideBookIsGivenOnceAndCanBeMadeAgain(GameTestHelper ctx) {
		var player = ctx.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		com.delversrealm.item.GuideBookItem.giveOnce(player);
		ctx.assertTrue(!com.delversrealm.item.GuideBookItem.giveOnce(player), "only once");
		ctx.assertTrue(player.getInventory().countItem(ModItems.GUIDE_BOOK) <= 1, "no second book");
		ctx.assertTrue(craft(ctx, Items.BOOK, ModItems.MANA_CRYSTAL, null, null).is(ModItems.GUIDE_BOOK), "a book and a mana crystal make one");
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void joiningPutsEveryRecipeOfTheModIntoTheBook(GameTestHelper ctx) {
		var player = ctx.makeMockServerPlayerInLevel();
		com.delversrealm.item.RecipeUnlock.all(player);
		var ours = ctx.getLevel().getServer().getRecipeManager().getRecipes().stream()
				.filter(r -> r.id().identifier().getNamespace().equals("delversrealm")).toList();
		ctx.assertTrue(ours.size() > 40, "recipes: " + ours.size());
		ctx.assertTrue(ours.stream().allMatch(r -> player.getRecipeBook().contains(r.id())), "all of them are in the book");
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void partsAreMadeFromWhatIsLeftAndOre(GameTestHelper ctx) {
		// ore, shard, core, crest, blade, guard, hilt
		Item[][] weapons = {
				{ModItems.THUNDER_CRYSTAL, ModItems.STORM_SHARD, ModItems.STORM_CORE, ModItems.STORM_CREST, ModItems.THUNDER_BLADE, ModItems.THUNDER_GUARD, ModItems.THUNDER_HILT},
				{ModItems.SUN_IRON, ModItems.EMBER_IRON, ModItems.EMBER_CORE, ModItems.FORGE_SPARK, ModItems.SUN_BLADE, ModItems.SUN_GUARD, ModItems.SUN_HILT},
				{ModItems.UMBRAL_CRYSTAL, ModItems.BLOOD_SHARD, ModItems.BLOOD_CORE, ModItems.REAPER_SKULL, ModItems.UMBRAL_BLADE, ModItems.UMBRAL_JOINT,
						ModItems.UMBRAL_SHAFT},
				{Items.DIAMOND, ModItems.OCEAN_SCALE, ModItems.TIDE_CORE, ModItems.LEVIATHAN_PEARL, ModItems.TRIDENT_PRONGS, ModItems.TRIDENT_COLLAR,
						ModItems.TRIDENT_SHAFT},
				{Items.EMERALD, ModItems.MOSSY_SHARD, ModItems.MOSSY_CORE, ModItems.CITADEL_CREST, ModItems.VERDANT_LASH, ModItems.VERDANT_CROWN, ModItems.VERDANT_GRIP},
				{Items.AMETHYST_BLOCK, ModItems.MAUSOLEUM_SHARD, ModItems.MAUSOLEUM_SOUL, ModItems.COLOSSUS_HEART, ModItems.PRISM_HEAD, ModItems.PRISM_BAND, ModItems.PRISM_HANDLE},
				{ModItems.SUN_IRON, ModItems.TOMB_STEEL, ModItems.SENTINEL_GEAR, ModItems.WARDEN_CORE, ModItems.SAND_BLADES, ModItems.SAND_GUARDS, ModItems.SAND_HILTS},
				{ModItems.SUN_IRON, ModItems.MIST_THREAD, ModItems.SENTINEL_GEAR, ModItems.WARDEN_CORE, ModItems.MIST_STRING, ModItems.MIST_PEARL, ModItems.MIST_LIMBS},
				{ModItems.UMBRAL_CRYSTAL, ModItems.ASH_EMBER, ModItems.PALE_HEARTWOOD, ModItems.ROYAL_CREST, ModItems.KING_AXE_HEAD, ModItems.KING_AXE_VORTEX, ModItems.KING_AXE_HAFT},
				{ModItems.UMBRAL_CRYSTAL, ModItems.SOUL_IRON, ModItems.MIRE_FANG, ModItems.ROYAL_CREST, ModItems.SOULFIRE_CLAWS, ModItems.SOULFIRE_ORB, ModItems.SOULFIRE_HAFT}};
		for (Item[] w : weapons) {
			Item o = w[0];
			Item s = w[1];
			Item c = w[2];
			Item b = w[3];
			ctx.assertTrue(craft(ctx, s, s, s, s, o, s, s, s, s).is(w[4]), "blade " + w[4]);
			if (w[4] == ModItems.MIST_STRING) { // made of the same as the twin blades, so in other patterns
				ctx.assertTrue(craft(ctx, s, b, s, o, b, o, null, null, null).is(w[5]), "orb " + w[5]);
				ctx.assertTrue(craft(ctx, c, Items.STICK, null, c, c, null, c, Items.STICK, null).is(w[6]), "limbs " + w[6]);
				continue;
			}
			boolean orb = w[4] == ModItems.SOULFIRE_CLAWS; // crest and crystal alone make the vortex of the axe
			ctx.assertTrue(craft(ctx, orb ? s : o, b, orb ? s : o, o, b, o, null, null, null).is(w[5]), "guard " + w[5]);
			ctx.assertTrue(craft(ctx, c, Items.STICK, c, c, Items.STICK, c, null, null, null).is(w[6]), "hilt " + w[6]);
		}
		ctx.succeed();
	}

	@GameTest
	public void keysLeadToTheirTheme(GameTestHelper ctx) {
		Object[][] keys = {{ModItems.RUINS_DUNGEON_KEY, Items.COBBLESTONE, DungeonTheme.RUINS}, {ModItems.CRYSTAL_DUNGEON_KEY, Items.AMETHYST_SHARD, DungeonTheme.CRYSTAL},
				{ModItems.EMBER_DUNGEON_KEY, Items.COAL, DungeonTheme.EMBER}, {ModItems.OCEAN_DUNGEON_KEY, Items.LAPIS_LAZULI, DungeonTheme.OCEAN},
				{ModItems.STORM_DUNGEON_KEY, Items.COPPER_INGOT, DungeonTheme.STORM},
				{ModItems.BLOOD_DUNGEON_KEY, Items.REDSTONE, DungeonTheme.BLOOD}};
		for (Object[] k : keys) {
			Item key = (Item) k[0];
			ctx.assertTrue(craft(ctx, ModItems.DUNGEON_KEY, (Item) k[1], null, null).is(key), "recipe of " + key);
			ctx.assertTrue(((DungeonKeyItem) key).theme == k[2], "theme of " + key);
		}
		ctx.assertTrue(((DungeonKeyItem) ModItems.DUNGEON_KEY).theme == null, "the plain key goes anywhere");
		EnumSet<DungeonTheme> seen = EnumSet.noneOf(DungeonTheme.class);
		for (long seed = -100; seed < 100; seed++) {
			DungeonTheme theme = DungeonLayout.themeOf(seed);
			ctx.assertTrue(DungeonLayout.generate(seed).theme == theme, "the theme of seed " + seed + " can be told beforehand");
			seen.add(theme);
		}
		ctx.assertTrue(seen.equals(EnumSet.copyOf(DungeonTheme.ORDINARY)), "all come up: " + seen);
		ctx.succeed();
	}

	@GameTest
	public void theGuardsOfTheRuinsAndTheFoesOfTheAbyssLeaveMaterials(GameTestHelper ctx) {
		floor(ctx);
		Object[][] guards = {{ModEnemies.TOMB_WARRIOR, ModItems.TOMB_STEEL}, {ModEnemies.SAND_ARCHER, ModItems.TOMB_STEEL},
				{ModEnemies.MOSS_SENTINEL, ModItems.SENTINEL_GEAR}, {ModEnemies.MOSS_ARBALIST, ModItems.SENTINEL_GEAR},
				{ModEnemies.MIST_STALKER, ModItems.MIST_THREAD}, {ModEnemies.MIST_CALLER, ModItems.MIST_THREAD},
				{ModEnemies.WITHERED_WALKER, ModItems.PALE_HEARTWOOD}, {ModEnemies.ASH_REVENANT, ModItems.ASH_EMBER},
				{ModEnemies.ABYSS_SOLDIER, ModItems.SOUL_IRON}, {ModEnemies.SOULFIRE_ARCHER, ModItems.SOUL_IRON}, {ModEnemies.MIRE_CRAWLER, ModItems.MIRE_FANG}};
		for (Object[] g : guards) {
			@SuppressWarnings("unchecked")
			EntityType<? extends Mob> type = (EntityType<? extends Mob>) g[0];
			fromTheStart(ctx, type);
			int found = 0;
			for (int i = 0; i < 60; i++) {
				found += left(ctx, type, (Item) g[1]);
			}
			ctx.assertTrue(found > 10 && found < 40, "about two in five: " + found + " of 60 " + g[0]);
		}
		for (int i = 0; i < 5; i++) {
			ctx.assertTrue(left(ctx, ModEnemies.RUIN_COLOSSUS, ModItems.WARDEN_CORE) == 1, "the colossus always leaves its core");
			ctx.assertTrue(left(ctx, ModEnemies.ABYSS_ROYAL_GUARD, ModItems.ROYAL_CREST) == 1, "and the royal guard its crest");
		}
		ctx.succeed();
	}

	/**
	 * What monsters leave is drawn from one long row of numbers for each kind, and the world of the tests remembers from run to run how far
	 * it got. From the start again, so that every run counts the same ones and none of them comes to a rare stretch of luck.
	 */
	private static void fromTheStart(GameTestHelper ctx, EntityType<? extends Mob> type) {
		ctx.getLevel().getServer().getRandomSequences().reset(type.getDefaultLootTable().orElseThrow().identifier(), ctx.getLevel().getSeed());
	}

	/** Kills one monster and takes away what it left, returning how much of {@code item} that was. */
	private static int left(GameTestHelper ctx, EntityType<? extends Mob> type, Item item) {
		Mob mob = ctx.spawn(type, new BlockPos(4, 1, 4));
		mob.setNoAi(true);
		mob.kill(ctx.getLevel());
		List<ItemEntity> drops = ctx.getLevel().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3.0));
		int count = drops.stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
		drops.forEach(ItemEntity::discard);
		mob.discard();
		return count;
	}

	private static void drops(GameTestHelper ctx, EntityType<? extends Mob> soldier, EntityType<? extends Mob> archer, EntityType<? extends Mob> golem,
			EntityType<? extends Mob> acolyte, EntityType<? extends Mob> guardian, EntityType<? extends Mob> boss, Item shard, Item core) {
		floor(ctx);
		for (EntityType<? extends Mob> type : List.of(soldier, archer)) {
			fromTheStart(ctx, type);
			int shards = 0;
			for (int i = 0; i < 60; i++) {
				shards += left(ctx, type, shard);
			}
			ctx.assertTrue(shards > 10 && shards < 40, "about two in five leave a shard: " + shards + " of 60 " + type);
		}
		for (EntityType<? extends Mob> type : List.of(golem, acolyte)) {
			fromTheStart(ctx, type);
			int cores = 0;
			for (int i = 0; i < 60; i++) {
				cores += left(ctx, type, core);
			}
			ctx.assertTrue(cores > 16 && cores < 46, "about half leave a core: " + cores + " of 60 " + type);
		}
		ctx.assertTrue(left(ctx, guardian, shard) == 3 && left(ctx, guardian, core) == 2, "a guardian always leaves both");
		ctx.assertTrue(left(ctx, boss, shard) == 0, "the crest is in the chest, not on the boss");
		ctx.succeed();
	}

	@GameTest
	public void monstersOfTheMossyRuinsLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.RUIN_SOLDIER, ModEnemies.RUIN_ARCHER, ModEnemies.RUIN_GOLEM, ModEnemies.RUIN_ACOLYTE, ModEnemies.RUIN_SERAPH,
				ModEnemies.RUIN_KNIGHT_LORD, ModItems.MOSSY_SHARD, ModItems.MOSSY_CORE);
	}

	@GameTest
	public void monstersOfTheVioletFlashLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.STORM_SOLDIER, ModEnemies.STORM_ARCHER, ModEnemies.STORM_GOLEM, ModEnemies.STORM_ACOLYTE, ModEnemies.STORM_SERAPH,
				ModEnemies.STORM_SWORDMASTER, ModItems.STORM_SHARD, ModItems.STORM_CORE);
	}

	@GameTest
	public void monstersOfTheCrimsonSoulLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.BLOOD_SOLDIER, ModEnemies.BLOOD_ARCHER, ModEnemies.BLOOD_GOLEM, ModEnemies.BLOOD_ACOLYTE, ModEnemies.BLOOD_SERAPH,
				ModEnemies.BLOOD_REAPER, ModItems.BLOOD_SHARD, ModItems.BLOOD_CORE);
	}

	@GameTest
	public void monstersOfTheOceanDropletLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.OCEAN_SOLDIER, ModEnemies.OCEAN_ARCHER, ModEnemies.OCEAN_GOLEM, ModEnemies.OCEAN_ACOLYTE, ModEnemies.OCEAN_SERAPH,
				ModEnemies.OCEAN_LEVIATHAN, ModItems.OCEAN_SCALE, ModItems.TIDE_CORE);
	}

	@GameTest
	public void monstersOfTheEmberFortressLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.EMBER_SOLDIER, ModEnemies.EMBER_ARCHER, ModEnemies.EMBER_GOLEM, ModEnemies.EMBER_ACOLYTE, ModEnemies.EMBER_SIEGE_BEAST,
				ModEnemies.EMBER_FORGE_MASTER, ModItems.EMBER_IRON, ModItems.EMBER_CORE);
	}

	@GameTest
	public void monstersOfTheCrystalMausoleumLeaveTheirs(GameTestHelper ctx) {
		drops(ctx, ModEnemies.CRYSTAL_SOLDIER, ModEnemies.CRYSTAL_ARCHER, ModEnemies.CRYSTAL_GOLEM, ModEnemies.CRYSTAL_ACOLYTE, ModEnemies.CRYSTAL_SERAPH,
				ModEnemies.CRYSTAL_COLOSSUS, ModItems.MAUSOLEUM_SHARD, ModItems.MAUSOLEUM_SOUL);
	}
}
