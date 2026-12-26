package com.delversrealm.test;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonRecord;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.ModItems;
import com.delversrealm.world.RealmGate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 3-6: key, ore, crown, rewards and the plan of the castle. The realm itself is tested in client/AbyssClientTest and CastleClientTest. */
public class AbyssTests {
	private static final BlockPos CORNER = new BlockPos(3, 2, 3);

	private static ItemStack craft(GameTestHelper ctx, int width, int height, Item... items) {
		CraftingInput input = CraftingInput.of(width, height, Arrays.stream(items).map(ItemStack::new).toList());
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static List<ItemStack> roll(GameTestHelper ctx, String table) {
		var loot = ctx.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id(table)));
		return loot.getRandomItems(new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST));
	}

	private static int count(List<ItemStack> items, Item item) {
		return items.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
	}

	@GameTest
	public void recipes(GameTestHelper ctx) {
		Item a = ModItems.ANCIENT_SHARD;
		Item s = ModItems.ROYAL_SEAL;
		Item v = ModItems.ABYSS_SHARD;
		Item g = Items.GOLD_INGOT;
		ctx.assertTrue(craft(ctx, 3, 3, a, s, a, s, ModItems.FORGOTTEN_TABLET, s, a, s, a).isEmpty(), "no abyss key without the treasures of the sunlit dungeons (see SunDungeonTests)");
		ctx.assertTrue(craft(ctx, 3, 3, v, g, v, g, v, g, v, g, Items.AIR).is(Items.NETHERITE_INGOT), "netherite");
		Item d = Items.DEEPSLATE_BRICKS;
		ctx.assertTrue(craft(ctx, 3, 3, d, d, d, d, v, d, d, d, d).getCount() == 8, "eight bricks");
		Item b = ModBlocks.ABYSS_BRICKS.asItem();
		ctx.assertTrue(craft(ctx, 3, 2, b, b, b, b, b, b).is(ModBlocks.ABYSS_BRICK_WALL.asItem()), "walls");
		ctx.succeed();
	}

	@GameTest
	public void theAbyssKeyOnlyWorksInTheRuins(GameTestHelper ctx) {
		for (int w = -1; w <= 2; w++) {
			for (int h = -1; h <= 3; h++) {
				if (w == -1 || w == 2 || h == -1 || h == 3) {
					ctx.setBlock(CORNER.east(w).above(h), Blocks.CHISELED_DEEPSLATE);
				}
			}
		}
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		ItemStack key = new ItemStack(ModItems.ABYSS_KEY);
		player.setItemInHand(InteractionHand.MAIN_HAND, key);
		BlockPos abs = ctx.absolutePos(CORNER.below());
		InteractionResult result = key.useOn(new UseOnContext(ctx.getLevel(), player, InteractionHand.MAIN_HAND, key, new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false)));
		ctx.assertTrue(result == InteractionResult.FAIL && ctx.getBlockState(CORNER).isAir(), "stays shut in the overworld");
		ctx.assertTrue(!RealmGate.FORGOTTEN.open(ctx.getLevel(), ctx.absolutePos(CORNER)) && RealmGate.ABYSS.open(ctx.getLevel(), ctx.absolutePos(CORNER)), "an abyss gate and no other");
		ctx.assertTrue(ctx.getBlockState(CORNER).is(ModBlocks.ABYSS_GATE), "filled with its own surface");
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void blocksOfTheKingdom(GameTestHelper ctx) {
		var ore = ModBlocks.ABYSS_ORE.defaultBlockState();
		ctx.assertTrue(ore.is(ConventionalBlockTags.ORES), "radar, vein miner and miners see it");
		ctx.assertTrue(new ItemStack(ModItems.DRILL_PICK_MK1).isCorrectToolForDrops(ore) && !new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "needs diamond");
		ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
		ctx.assertTrue(count(Block.getDrops(ore, ctx.getLevel(), ctx.absolutePos(CORNER), null, null, pick), ModItems.ABYSS_SHARD) == 1, "drops a shard");
		for (Block block : BuiltInRegistries.BLOCK) {
			var id = BuiltInRegistries.BLOCK.getKey(block);
			if (id.getNamespace().equals("delversrealm") && id.getPath().contains("abyss") && block != ModBlocks.ABYSS_ORE && block != ModBlocks.ABYSS_GATE) {
				var state = block.defaultBlockState();
				ctx.assertTrue(pick.isCorrectToolForDrops(state) && count(Block.getDrops(state, ctx.getLevel(), ctx.absolutePos(CORNER), null, null, pick), block.asItem()) == 1, id + " drops itself");
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void loot(GameTestHelper ctx) {
		int crowns = 0;
		for (int i = 0; i < 60; i++) {
			List<ItemStack> reward = roll(ctx, "chests/abyss_reward");
			ctx.assertTrue(count(reward, ModItems.DRILL_CORE) >= 2 && count(reward, Items.NETHERITE_INGOT) >= 2 && reward.size() >= 9, "the king's treasure: " + reward);
			crowns += count(reward, ModItems.ABYSS_CROWN);
			ctx.assertTrue(roll(ctx, "chests/abyss_common").size() >= 3 && !roll(ctx, "spawners/abyss_supply").isEmpty(), "chests are not empty");
		}
		ctx.assertTrue(crowns > 0 && crowns < 30, "a spare crown now and then: " + crowns);
		ctx.assertTrue(count(roll(ctx, "spawners/abyss_sigil"), ModItems.ABYSS_SIGIL) == 1, "a sigil from every tower");
		ctx.succeed();
	}

	@GameTest
	public void theFirstVictoryOverTheKingGivesHisCrown(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		ctx.assertTrue(DungeonRecord.win(player, DungeonTheme.ABYSS) && !DungeonRecord.win(player, DungeonTheme.ABYSS), "once");
		ctx.assertTrue(player.getInventory().countItem(ModItems.ABYSS_CROWN) == 1 && player.getInventory().countItem(CompanionItems.PARTY_CHARTER) == 1, "crown and charter");
		SimpleContainer bag = new SimpleContainer(2);
		bag.setItem(0, new ItemStack(ModItems.ABYSS_CROWN));
		ctx.assertTrue(DungeonRun.removeLoot(bag, List.of()) == 0, "falling afterwards does not cost it");
		player.discard();
		ctx.succeed();
	}

	@GameTest(maxTicks = 120)
	public void theCrownHelpsItsWearerAndTheirCompanions(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		Vec3 spot = Vec3.atBottomCenterOf(ctx.absolutePos(CORNER));
		player.snapTo(spot);
		CompanionEntity companion = CompanionContracts.recruit(ctx.getLevel(), player, spot.add(1, 0, 0), CompanionJob.WARRIOR);
		ctx.assertTrue(!companion.hasEffect(MobEffects.STRENGTH), "nothing without the crown");
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.ABYSS_CROWN));
		ctx.assertTrue(player.getEquipmentSlotForItem(new ItemStack(ModItems.ABYSS_CROWN)) == EquipmentSlot.HEAD, "worn on the head");
		ctx.succeedWhen(() -> {
			ctx.assertTrue(companion.hasEffect(MobEffects.STRENGTH) && companion.hasEffect(MobEffects.RESISTANCE), "companions are encouraged");
			player.discard();
			companion.discard();
		});
	}

	@GameTest
	public void everyCastlePlanIsSound(GameTestHelper ctx) {
		Set<List<Room>> different = new HashSet<>();
		for (long seed = 0; seed < 1500; seed++) {
			DungeonLayout plan = DungeonLayout.castle(seed * 7919);
			String at = "castle " + seed * 7919 + ": ";
			different.add(plan.rooms);
			Set<Long> cells = new HashSet<>();
			ctx.assertTrue(plan.theme == DungeonTheme.ABYSS, at + "theme");
			for (Room room : plan.rooms) {
				ctx.assertTrue(cells.add(BlockPos.asLong(room.floor().getX(), 0, room.floor().getZ())), at + "two rooms in one place");
				ctx.assertTrue(room.floor().getY() > 60, at + "height " + room.floor().getY());
				ctx.assertTrue(room.index() == plan.rooms.indexOf(room), at + "index");
				if (room.parent() < 0) {
					continue;
				}
				Room parent = plan.rooms.get(room.parent());
				Direction d = room.fromParent();
				int down = parent.floor().getY() - room.floor().getY();
				ctx.assertTrue(parent.floor().relative(d, DungeonLayout.CELL).below(down).equals(room.floor()), at + "next to its parent");
				int corridor = DungeonLayout.CELL - parent.reach(d) - room.reach(d) - 3;
				ctx.assertTrue(down >= 0 && corridor >= down + 2, at + "stairs fit: " + corridor + " long, " + down + " down");
			}
			ctx.assertTrue(plan.last().depth() == DungeonLayout.CASTLE_LENGTH - 1 && plan.childrenOf(plan.last()).isEmpty(), at + "the throne is at the end");
			ctx.assertTrue(plan.rooms.stream().filter(r -> r.type() == Type.REST).count() == 2 && plan.rooms.stream().filter(plan::isGuarded).count() == 3, at + "two fires, three guardians");
			ctx.assertTrue(plan.rooms.stream().filter(plan::isGuarded).allMatch(r -> r.type() == Type.COMBAT), at + "guardians in fighting rooms");
			ctx.assertTrue(plan.isGuarded(plan.rooms.get(plan.last().parent())), at + "one before the throne");
			ctx.assertTrue(DungeonLayout.castle(seed * 7919).rooms.equals(plan.rooms), at + "same seed, same castle");
		}
		ctx.assertTrue(different.size() > 1400, "variety: " + different.size());
		for (long seed = 0; seed < 3000; seed++) {
			ctx.assertTrue(DungeonLayout.generate(seed).theme != DungeonTheme.ABYSS, "never under an ordinary altar");
		}
		ctx.succeed();
	}
}
