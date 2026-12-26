package com.delversrealm.test;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.ButtonOrder;
import com.delversrealm.dungeon.DungeonData.Altar;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Riddle;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.LampRing;
import com.delversrealm.dungeon.StatueClues;
import com.delversrealm.item.ModItems;
import com.delversrealm.ruins.AbyssSites;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** The dungeons at the seal towers of the Abyssal Kingdom: their plans, altars, key and treasure. Going there is tested in client/DeepClientTest. */
public class DeepDungeonTests {
	@GameTest
	public void everyPlanHasRiddlesFightsAndAFreeStandingEnd(GameTestHelper ctx) {
		List<Type> way = List.of(Type.ENTRANCE, Type.RIDDLE, Type.COMBAT, Type.RIDDLE, Type.COMBAT, Type.REST, Type.RIDDLE, Type.COMBAT, Type.FINAL);
		Set<List<Riddle>> orders = new HashSet<>();
		Set<List<Room>> different = new HashSet<>();
		for (long i = 0; i < 2000; i++) {
			DungeonTheme theme = DungeonTheme.DEEP.get((int) (i % 3));
			DungeonLayout plan = DungeonLayout.deep(i * 7919, theme);
			String at = "seed " + plan.seed + ": ";
			different.add(plan.rooms);
			ctx.assertTrue(plan.theme == theme && plan.rooms.subList(0, way.size()).stream().map(Room::type).toList().equals(way), at + "the way " + plan.rooms);
			ctx.assertTrue(plan.rooms.size() == way.size() + 2 && plan.rooms.subList(way.size(), plan.rooms.size()).stream()
					.allMatch(r -> r.type() == Type.TREASURE && plan.rooms.get(r.parent()).type() == Type.COMBAT), at + "two treasures behind fights");
			Set<Long> cells = new HashSet<>();
			for (Room room : plan.rooms) {
				ctx.assertTrue(cells.add(BlockPos.asLong(room.floor().getX(), 0, room.floor().getZ())), at + "two rooms in one place");
				ctx.assertTrue(room.floor().getY() > 60, at + "height " + room.floor().getY());
				if (room.parent() >= 0) {
					Room parent = plan.rooms.get(room.parent());
					int down = parent.floor().getY() - room.floor().getY();
					ctx.assertTrue(parent.floor().relative(room.fromParent(), DungeonLayout.CELL).below(down).equals(room.floor()), at + "next to its parent");
					ctx.assertTrue(down >= 0 && DungeonLayout.CELL - parent.reach(room.fromParent()) - room.reach(room.fromParent()) - 3 >= down + 2, at + "stairs fit");
				}
			}
			Room last = plan.last();
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos beside = last.floor().relative(d, DungeonLayout.CELL);
				ctx.assertTrue(cells.contains(BlockPos.asLong(beside.getX(), 0, beside.getZ())) == (d == last.fromParent().getOpposite()), at + "nothing beside the last chamber but the way in");
			}
			ctx.assertTrue(plan.rooms.stream().filter(plan::isGuarded).map(Room::index).toList().equals(List.of(7)), at + "a guardian in the last fight before the master");
			List<Riddle> riddles = plan.rooms.stream().filter(r -> r.type() == Type.RIDDLE).map(plan::riddle).toList();
			ctx.assertTrue(riddles.size() == 3 && EnumSet.copyOf(riddles).size() == 3 && riddles.contains(Riddle.DOORS), at + "three riddles, one of them the doors: " + riddles);
			orders.add(riddles);
		}
		ctx.assertTrue(orders.size() == 18, "every order of riddles comes up: " + orders.size());
		ctx.assertTrue(different.size() > 1900, "variety: " + different.size());
		ctx.assertTrue(DungeonLayout.deep(42, DungeonTheme.GAOL).rooms.equals(DungeonLayout.deep(42, DungeonTheme.GAOL).rooms), "the same again");
		ctx.succeed();
	}

	@GameTest
	public void theTowersOfEveryCellLeadToAllThree(GameTestHelper ctx) {
		for (int x = -7; x <= 7; x++) {
			for (int z = -7; z <= 7; z++) {
				Set<DungeonTheme> themes = EnumSet.noneOf(DungeonTheme.class);
				for (int i = 0; i < AbyssSites.TOWERS; i++) {
					DungeonTheme theme = AbyssAltars.theme(x, z, i);
					themes.add(theme);
					Altar altar = new Altar(x * 2 + i % 2, z * 2 + i / 2, Optional.empty(), Direction.SOUTH);
					ctx.assertTrue(AbyssAltars.theme(altar) == theme, "the altar of tower " + i + " of " + x + ", " + z);
				}
				ctx.assertTrue(themes.equals(EnumSet.copyOf(DungeonTheme.DEEP)), "all three at " + x + ", " + z + ": " + themes);
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void keyAndTreasure(GameTestHelper ctx) {
		var a = new ItemStack(ModItems.ABYSS_SHARD);
		var none = ItemStack.EMPTY;
		CraftingInput input = CraftingInput.of(3, 3, List.of(none, a, none, a, new ItemStack(ModItems.DUNGEON_KEY), a, none, new ItemStack(ModItems.SOUL_IRON), none));
		ctx.assertTrue(ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(none)
				.is(ModItems.ABYSS_DUNGEON_KEY), "the key can be made of what is found outside the castle");
		for (DungeonTheme theme : DungeonTheme.DEEP) {
			var table = ctx.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id("chests/dungeon_reward_" + theme.id)));
			for (long seed = 1; seed <= 40; seed++) {
				List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST), seed);
				int souls = loot.stream().filter(s -> s.is(ModItems.ABYSS_SOUL)).mapToInt(ItemStack::getCount).sum();
				ctx.assertTrue(souls >= 4 && souls <= 6, "souls in " + theme + ": " + souls);
				ctx.assertTrue(loot.stream().noneMatch(s -> s.is(Items.AIR)), "every item exists");
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void theTrueStatueCanBeToldAndEveryHintIsNeeded(GameTestHelper ctx) {
		Set<Integer> answers = new HashSet<>();
		Set<StatueClues.About> about = EnumSet.noneOf(StatueClues.About.class);
		for (int i = 0; i < 1500; i++) {
			int tier = 1 + i % 3;
			StatueClues riddle = StatueClues.create(new Random(i), 3 + tier, 1 + tier);
			ctx.assertTrue(riddle.statues().size() == 3 + tier && riddle.clues().size() == 1 + tier, "size of " + riddle);
			ctx.assertTrue(StatueClues.fitting(riddle.statues(), riddle.clues()).equals(List.of(riddle.answer())), "one answer: " + riddle);
			for (StatueClues.Clue clue : riddle.clues()) {
				ctx.assertTrue(StatueClues.fitting(riddle.statues(), riddle.clues().stream().filter(c -> c != clue).toList()).size() > 1, "needed: " + clue + " of " + riddle);
				about.add(clue.about());
			}
			answers.add(riddle.answer());
		}
		ctx.assertTrue(answers.size() == 6 && about.size() == StatueClues.About.values().length, "variety: " + answers + about);
		ctx.succeed();
	}

	@GameTest
	public void lampsAndLightsCanBeSolved(GameTestHelper ctx) {
		for (int i = 0; i < 1500; i++) {
			int tier = 1 + i % 3;
			boolean[] lit = new boolean[LampRing.lamps(tier)];
			Arrays.fill(lit, true);
			List<Integer> way = LampRing.way(new Random(i), tier);
			way.forEach(at -> LampRing.turn(lit, at));
			ctx.assertTrue(way.size() == 1 + tier && new HashSet<>(way).size() == way.size(), "so many touches: " + way);
			int fewest = Integer.MAX_VALUE; // over all ways there are
			for (int touches = 0; touches < 1 << lit.length; touches++) {
				boolean[] now = lit.clone();
				for (int at = 0; at < now.length; at++) {
					if ((touches >> at & 1) != 0) {
						LampRing.turn(now, at);
					}
				}
				boolean all = true;
				for (boolean lamp : now) {
					all &= lamp;
				}
				fewest = all ? Math.min(fewest, Integer.bitCount(touches)) : fewest;
			}
			ctx.assertTrue(fewest == way.size(), "no shorter way than " + way + ": " + fewest);
			for (int length : ButtonOrder.rounds(tier)) {
				List<Integer> order = ButtonOrder.order(new Random(i), length);
				ctx.assertTrue(order.size() == length && order.stream().allMatch(b -> b >= 0 && b < ButtonOrder.BUTTONS), "lights: " + order);
				for (int at = 1; at < length; at++) {
					ctx.assertTrue(!order.get(at).equals(order.get(at - 1)), "never the same twice in a row: " + order);
				}
			}
		}
		var table = ctx.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id("chests/dungeon_fate")));
		for (long seed = 1; seed <= 60; seed++) {
			List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST), seed);
			ctx.assertTrue(loot.size() >= 5 && loot.stream().noneMatch(ItemStack::isEmpty), "behind the good door: " + loot);
		}
		ctx.succeed();
	}
}
