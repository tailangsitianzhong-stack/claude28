package com.delversrealm.test;

import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.item.DungeonKeyItem;
import com.delversrealm.item.ModItems;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Phase 3-2: the plan of a dungeon. Building and playing one is tested in client/DungeonClientTest (needs the real dimension). */
public class DungeonTests {
	@GameTest
	public void everyPlanIsSound(GameTestHelper ctx) {
		Set<Object> themes = new HashSet<>();
		Set<Type> types = EnumSet.noneOf(Type.class);
		for (long seed = 0; seed < 4000; seed++) {
			DungeonLayout plan = DungeonLayout.generate(seed * 7919);
			String at = "seed " + seed * 7919 + ": ";
			themes.add(plan.theme);
			Set<Long> cells = new HashSet<>();
			for (Room room : plan.rooms) {
				types.add(room.type());
				ctx.assertTrue(cells.add(BlockPos.asLong(room.floor().getX(), 0, room.floor().getZ())), at + "two rooms in one place");
				ctx.assertTrue(room.floor().getY() > 60 && room.floor().getY() <= DungeonLayout.ENTRANCE_Y, at + "height " + room.floor().getY());
				for (int i = -room.hx(); i <= room.hx(); i++) {
					ctx.assertTrue(room.contains(i, 0) && room.contains(i, 1) && room.contains(i, -1), at + "door line x is open");
				}
				for (int i = -room.hz(); i <= room.hz(); i++) {
					ctx.assertTrue(room.contains(0, i) && room.contains(1, i) && room.contains(-1, i), at + "door line z is open");
				}
				if (room.parent() < 0) {
					continue;
				}
				Room parent = plan.rooms.get(room.parent());
				Direction d = room.fromParent();
				int down = parent.floor().getY() - room.floor().getY();
				ctx.assertTrue(parent.floor().relative(d, DungeonLayout.CELL).below(down).equals(room.floor()), at + "next to its parent");
				int corridor = DungeonLayout.CELL - parent.reach(d) - room.reach(d) - 3;
				ctx.assertTrue(down >= 0 && corridor >= down + 2, at + "stairs fit: " + corridor + " long, " + down + " down");
				ctx.assertTrue(room.parent() < room.index() && room.depth() == parent.depth() + 1, at + "order");
			}
			ctx.assertTrue(plan.childrenOf(plan.last()).isEmpty(), at + "the final chamber is a dead end");
			ctx.assertTrue(plan.childrenOf(plan.entrance()).size() == 1, at + "one way on from the entrance");
			ctx.assertTrue(count(plan, Type.REST) == 1 && count(plan, Type.TREASURE) >= 1 && count(plan, Type.FINAL) == 1 && count(plan, Type.COMBAT) >= 4,
					at + "rooms " + plan.rooms);
			ctx.assertTrue(plan.last().depth() >= 5, at + "long enough");
		}
		ctx.assertTrue(themes.size() == com.delversrealm.dungeon.DungeonTheme.ORDINARY.size() && types.equals(EnumSet.complementOf(EnumSet.of(Type.COURSE, Type.RIDDLE))), "variety");
		ctx.succeed();
	}

	private static long count(DungeonLayout plan, Type type) {
		return plan.rooms.stream().filter(r -> r.type() == type).count();
	}

	@GameTest
	public void theSameSeedGivesTheSamePlan(GameTestHelper ctx) {
		ctx.assertTrue(DungeonLayout.generate(42).rooms.equals(DungeonLayout.generate(42).rooms), "same");
		ctx.assertTrue(!DungeonLayout.generate(42).rooms.equals(DungeonLayout.generate(43).rooms), "different");
		ctx.succeed();
	}

	@GameTest
	public void theKeyIsCraftedFromManaCrystals(GameTestHelper ctx) {
		ItemStack m = new ItemStack(ModItems.MANA_CRYSTAL);
		ItemStack e = ItemStack.EMPTY;
		CraftingInput input = CraftingInput.of(3, 3, List.of(m, m, m, m, new ItemStack(Items.AMETHYST_SHARD), m, e, new ItemStack(Items.IRON_INGOT), e));
		var recipe = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel());
		ctx.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(ModItems.DUNGEON_KEY), "recipe");
		ctx.succeed();
	}

	@GameTest
	public void theKeyPointsTheRightWay(GameTestHelper ctx) {
		BlockPos me = BlockPos.ZERO;
		// yaw 0 looks south (+z); west (-x) is then on the right
		ctx.assertTrue(DungeonKeyItem.arrow(me, new BlockPos(0, 0, 50), 0).equals("↑"), "ahead");
		ctx.assertTrue(DungeonKeyItem.arrow(me, new BlockPos(-50, 0, 0), 0).equals("→"), "right");
		ctx.assertTrue(DungeonKeyItem.arrow(me, new BlockPos(50, 0, 0), 0).equals("←"), "left");
		ctx.assertTrue(DungeonKeyItem.arrow(me, new BlockPos(0, 0, -50), 0).equals("↓"), "behind");
		ctx.assertTrue(DungeonKeyItem.arrow(me, new BlockPos(0, 0, -50), 180).equals("↑"), "ahead when looking north");
		ctx.succeed();
	}
}
