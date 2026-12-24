package com.delversrealm.test;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.RuinBuilder;
import com.delversrealm.ruins.RuinStyle;
import com.delversrealm.world.RealmGate;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 3-5: key, ore, guards, vault, incense and recall stone. The realm itself is tested in client/RuinsClientTest. */
public class RuinsTests {
	private static final BlockPos CORNER = new BlockPos(3, 2, 3);

	private static List<ItemStack> roll(GameTestHelper ctx, String table) {
		var loot = ctx.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id(table)));
		return loot.getRandomItems(new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST));
	}

	private static boolean has(List<ItemStack> items, Item item) {
		return items.stream().anyMatch(s -> s.is(item));
	}

	private static ItemStack craft(GameTestHelper ctx, int width, int height, Item... items) {
		CraftingInput input = CraftingInput.of(width, height, java.util.Arrays.stream(items).map(i -> i == null ? ItemStack.EMPTY : new ItemStack(i)).toList());
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	@GameTest
	public void recipes(GameTestHelper ctx) {
		Item m = ModItems.MANA_CRYSTAL;
		Item t = ModItems.FORGOTTEN_TABLET;
		Item a = ModItems.ANCIENT_SHARD;
		ctx.assertTrue(craft(ctx, 3, 3, m, t, m, null, Items.DIAMOND, null, m, t, m).is(ModItems.FORGOTTEN_KEY), "forgotten key");
		ItemStack stones = craft(ctx, 2, 2, a, a, a, Items.ENDER_PEARL);
		ctx.assertTrue(stones.is(ModItems.RECALL_STONE) && stones.getCount() == 2, "two recall stones, got " + stones);
		ctx.assertTrue(craft(ctx, 3, 2, a, a, a, Items.GLISTERING_MELON_SLICE, Items.BLAZE_POWDER, null).is(ModItems.HEALING_INCENSE), "healing incense");
		ctx.succeed();
	}

	@GameTest
	public void theForgottenKeyOnlyWorksInTheCaverns(GameTestHelper ctx) {
		for (int w = -1; w <= 2; w++) {
			for (int h = -1; h <= 3; h++) {
				if (w == -1 || w == 2 || h == -1 || h == 3) {
					ctx.setBlock(CORNER.east(w).above(h), Blocks.CHISELED_TUFF_BRICKS);
				}
			}
		}
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		ItemStack key = new ItemStack(ModItems.FORGOTTEN_KEY);
		player.setItemInHand(InteractionHand.MAIN_HAND, key);
		BlockPos abs = ctx.absolutePos(CORNER.below());
		InteractionResult result = key.useOn(new UseOnContext(ctx.getLevel(), player, InteractionHand.MAIN_HAND, key, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
		ctx.assertTrue(result == InteractionResult.FAIL && ctx.getBlockState(CORNER).isAir(), "stays shut in the overworld");
		// The frame itself is right, and the two kinds of gates do not mix.
		ctx.assertTrue(!RealmGate.CRYSTAL.open(ctx.getLevel(), ctx.absolutePos(CORNER)), "not a crystal gate");
		ctx.assertTrue(RealmGate.FORGOTTEN.open(ctx.getLevel(), ctx.absolutePos(CORNER)), "a forgotten gate");
		ctx.assertTrue(ctx.getBlockState(CORNER).is(ModBlocks.FORGOTTEN_GATE), "filled with its own surface");
		ctx.assertTrue(RealmGate.FORGOTTEN.findGate(ctx.getLevel(), ctx.absolutePos(CORNER)).isPresent(), "found again");
		ctx.setBlock(CORNER.west(), Blocks.AIR);
		ctx.succeedWhen(() -> ctx.assertTrue(ctx.getBlockState(CORNER).isAir(), "closes with its frame"));
	}

	@GameTest
	public void ancientOre(GameTestHelper ctx) {
		var ore = ModBlocks.ANCIENT_ORE.defaultBlockState();
		ctx.assertTrue(ore.is(ConventionalBlockTags.ORES), "radar, vein miner and miners see it");
		ctx.assertTrue(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore) && !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "needs diamond");
		ctx.assertTrue(new ItemStack(ModItems.DRILL_PICK_MK1).isCorrectToolForDrops(ore), "the first drill is enough");
		List<ItemStack> drops = Block.getDrops(ore, ctx.getLevel(), ctx.absolutePos(CORNER), null, null, new ItemStack(Items.DIAMOND_PICKAXE));
		ctx.assertTrue(has(drops, ModItems.ANCIENT_SHARD), "drops a shard: " + drops);
		ctx.succeed();
	}

	@GameTest
	public void loot(GameTestHelper ctx) {
		for (int i = 0; i < 20; i++) {
			ctx.assertTrue(has(roll(ctx, "chests/dungeon_reward_" + new String[] {"ruins", "crystal", "ember"}[i % 3]), ModItems.FORGOTTEN_TABLET), "every boss gives a tablet");
			List<ItemStack> vault = roll(ctx, "chests/ruin_vault");
			ctx.assertTrue(has(vault, ModItems.ROYAL_SEAL) && has(vault, ModItems.ANCIENT_SHARD) && vault.size() >= 5, "vault: " + vault);
			ctx.assertTrue(roll(ctx, "chests/ruin_common").size() >= 2 && roll(ctx, "chests/ruin_hidden").size() >= 4, "chests are not empty");
		}
		ctx.assertTrue(has(roll(ctx, "spawners/ruin_sigil"), ModItems.RUIN_SIGIL) && !roll(ctx, "spawners/ruin_supply").isEmpty(), "guards drop something");
		ctx.succeed();
	}

	/** The guards come from data files that others edit, so every one of them must load, and the vault must take the sigil. */
	@GameTest(maxTicks = 200)
	public void guardsAndVault(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		BlockPos ground = ctx.absolutePos(new BlockPos(3, 2, 3));
		RuinBuilder builder = null;
		for (RuinStyle style : RuinStyle.values()) {
			builder = new RuinBuilder(ctx.getLevel(), ground, Direction.SOUTH, style, ctx.getLevel().getRandom());
			for (String kind : new String[] {"patrol", "normal"}) {
				builder.guards(0, 1, 0, kind);
				var spawner = ((TrialSpawnerBlockEntity) ctx.getLevel().getBlockEntity(builder.at(0, 1, 0))).getTrialSpawner();
				for (var config : List.of(spawner.normalConfig(), spawner.ominousConfig())) {
					ctx.assertTrue(config.spawnPotentialsDefinition().unwrap().size() >= (style != RuinStyle.ABYSS && kind.equals("patrol") ? 2 : 3), style + " " + kind + " has its own monsters");
				}
				ctx.assertTrue(spawner.normalConfig().totalMobs() == (kind.equals("normal") ? style == RuinStyle.ABYSS ? 10.0f : 8.0f : style == RuinStyle.ABYSS ? 6.0f : 5.0f), style + " " + kind + " " + spawner.normalConfig().totalMobs());
			}
		}
		builder.vault(3, 1, 3, Direction.NORTH);
		VaultBlockEntity vault = (VaultBlockEntity) ctx.getLevel().getBlockEntity(builder.at(3, 1, 3));
		ctx.assertTrue(ItemStack.isSameItemSameComponents(vault.getConfig().keyItem(), roll(ctx, "spawners/ruin_sigil").get(0)), "the dropped sigil fits the vault");
		ctx.succeed();
	}

	@GameTest
	public void incenseHealsTheParty(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		Vec3 spot = Vec3.atBottomCenterOf(ctx.absolutePos(CORNER));
		player.snapTo(spot);
		CompanionEntity companion = CompanionContracts.recruit(ctx.getLevel(), player, spot.add(1, 0, 0), CompanionJob.WARRIOR);
		player.setHealth(4.0f);
		companion.setHealth(1.0f);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HEALING_INCENSE, 2));
		ModItems.HEALING_INCENSE.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.getHealth() == 12.0f, "player " + player.getHealth());
		ctx.assertTrue(companion.getHealth() >= companion.getMaxHealth() / 2, "companion " + companion.getHealth());
		ctx.assertTrue(player.getMainHandItem().getCount() == 1, "one used up");
		ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "cannot be used again at once");
		ctx.succeed();
	}

	@GameTest
	public void damageInterruptsTheRecall(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RECALL_STONE));
		ctx.assertTrue(ModItems.RECALL_STONE.use(ctx.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && player.isUsingItem(), "starts");
		player.hurtTime = 10;
		ModItems.RECALL_STONE.onUseTick(ctx.getLevel(), player, player.getMainHandItem(), 30);
		ctx.assertTrue(!player.isUsingItem() && player.getMainHandItem().getCount() == 1, "interrupted, the stone is kept");
		ctx.succeed();
	}
}
