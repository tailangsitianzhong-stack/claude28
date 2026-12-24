package com.delversrealm.test;

import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.ModItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** Phase 13-1: the plans of the dungeons under the Forgotten Ruins and of the ways over their chasms. Playing one is tested in client/ChasmClientTest. */
public class CourseTests {
	@GameTest
	public void everyForgottenPlanIsOneWayToItsMaster(GameTestHelper ctx) {
		List<Type> way = List.of(Type.ENTRANCE, Type.COURSE, Type.COURSE, Type.COMBAT, Type.COURSE, Type.COURSE, Type.REST, Type.COMBAT, Type.COURSE, Type.COURSE,
				Type.COURSE, Type.FINAL);
		for (long i = 0; i < 2000; i++) {
			DungeonTheme theme = DungeonTheme.FORGOTTEN.get((int) (i % 3));
			DungeonLayout plan = DungeonLayout.forgotten(i * 7919, theme);
			String at = "seed " + plan.seed + ": ";
			ctx.assertTrue(plan.theme == theme && plan.rooms.stream().map(Room::type).toList().equals(way), at + "rooms " + plan.rooms);
			Set<Long> cells = new HashSet<>();
			for (Room room : plan.rooms) {
				ctx.assertTrue(cells.add(BlockPos.asLong(room.floor().getX(), 0, room.floor().getZ())), at + "two rooms in one place");
				ctx.assertTrue(plan.childrenOf(room).size() == (room.type() == Type.FINAL ? 0 : 1), at + "one way on");
				ctx.assertTrue(room.floor().getY() - room.pit() > 60, at + "height " + room.floor().getY());
				if (room.parent() >= 0) {
					Room parent = plan.rooms.get(room.parent());
					int down = parent.floor().getY() - room.floor().getY();
					ctx.assertTrue(parent.floor().relative(room.fromParent(), DungeonLayout.CELL).below(down).equals(room.floor()), at + "next to its parent");
					ctx.assertTrue(down >= 0 && DungeonLayout.CELL - parent.reach(room.fromParent()) - room.reach(room.fromParent()) - 3 >= down + 2, at + "stairs fit");
				}
			}
			ctx.assertTrue(plan.rooms.stream().filter(plan::isGuarded).map(Room::index).toList().equals(List.of(7)), at + "a guardian in the last fight before the master");
			ctx.assertTrue(plan.rooms.stream().filter(plan::isCheckpoint).map(Room::index).toList().equals(List.of(1, 2, 4, 5, 8, 10)), at + "checkpoints");
			ctx.assertTrue(plan.tier(plan.rooms.get(1)) == 1 && plan.tier(plan.rooms.get(4)) == 2 && plan.tier(plan.rooms.get(10)) == 3, at + "harder and harder");
		}
		ctx.assertTrue(DungeonLayout.forgotten(42, DungeonTheme.TOMB).rooms.equals(DungeonLayout.forgotten(42, DungeonTheme.TOMB).rooms), "the same again");
		ctx.succeed();
	}

	@GameTest
	public void everyChasmCanBeCrossedBothWaysAndNothingLeftOut(GameTestHelper ctx) {
		int fewest = 99;
		int most = 0;
		double sum = 0;
		int courses = 0;
		for (long i = 0; i < 500; i++) {
			DungeonLayout plan = DungeonLayout.forgotten(i * 104729, DungeonTheme.CLOCKTOWER);
			for (Room room : plan.rooms.stream().filter(r -> r.type() == Type.COURSE).toList()) {
				Course course = Course.of(plan, room);
				int tier = plan.tier(room);
				String at = "seed " + plan.seed + " room " + room.index() + ": ";
				List<Stone> way = course.way();
				ctx.assertTrue(way.equals(Course.of(plan, room).way()), at + "the same again");
				Direction in = room.fromParent();
				ctx.assertTrue(course.entry.contains(in.getStepX() * -Course.REACH, in.getStepZ() * -Course.REACH), at + "starts at the door");
				Direction out = plan.childrenOf(room).getFirst().fromParent();
				ctx.assertTrue(course.exit.contains(out.getStepX() * Course.REACH, out.getStepZ() * Course.REACH), at + "ends at the next door");
				for (int s = 1; s < way.size(); s++) {
					Stone from = way.get(s - 1);
					Stone to = way.get(s);
					int step = Math.abs(to.y() - from.y());
					ctx.assertTrue(step <= 1 && from.gap(to) >= 1.0 && from.gap(to) <= Course.widest(tier, step), at + "jump " + from + " to " + to);
					for (int other = 0; other < s - 1; other++) {
						ctx.assertTrue(way.get(other).gap(to) >= 3.0, at + "nothing can be left out easily: " + way.get(other) + " to " + to);
					}
				}
				for (Stone stone : course.stones) {
					ctx.assertTrue(stone.x() > -Course.REACH && stone.z() > -Course.REACH && stone.x() + stone.wx() <= Course.REACH && stone.z() + stone.wz() <= Course.REACH, at + "in the room: " + stone);
				}
				fewest = Math.min(fewest, course.stones.size());
				most = Math.max(most, course.stones.size());
				sum += course.stones.size();
				courses++;
			}
		}
		System.out.println("[course] stones in a room: " + fewest + " to " + most + ", " + sum / courses + " on average");
		ctx.assertTrue(fewest >= 4, "long enough: " + fewest);
		ctx.succeed();
	}

	/** By the numbers of the game itself: how far a sprinting jump takes somebody who ran up over one block only. */
	@GameTest
	public void theWidestGapsAreWithinReach(GameTestHelper ctx) {
		for (int tier = 1; tier <= 3; tier++) {
			for (int step = 0; step <= 1; step++) {
				double speed = 0.0;
				for (double run = 0.0; run < 1.0; run += speed) {
					speed = speed * 0.546 + 0.1274;
				}
				speed = speed * 0.546 + 0.1274 + 0.2;
				double far = 0.0;
				double up = 0.42;
				double height = 0.0;
				boolean ground = true;
				while (height + up >= step || up > 0.0) {
					height += up;
					far += speed;
					up = (up - 0.08) * 0.98;
					speed = speed * (ground ? 0.546 : 0.91) + 0.0255;
					ground = false;
				}
				// a foot may stick out over both edges by almost a third of a block
				double needed = Course.widest(tier, step) - 0.5;
				System.out.println("[course] tier " + tier + " step " + step + ": " + needed + " of " + far);
				ctx.assertTrue(far >= needed + 0.1, "tier " + tier + ", " + step + " up: " + needed + " needed, " + far + " possible");
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void theForgottenDungeonKeyIsMadeOfAnOrdinaryOne(GameTestHelper ctx) {
		ItemStack a = new ItemStack(ModItems.ANCIENT_SHARD);
		ItemStack e = ItemStack.EMPTY;
		CraftingInput input = CraftingInput.of(3, 3, List.of(e, a, e, a, new ItemStack(ModItems.DUNGEON_KEY), a, e, new ItemStack(ModItems.FORGOTTEN_TABLET), e));
		var recipe = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel());
		ctx.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input).is(ModItems.FORGOTTEN_DUNGEON_KEY), "recipe");
		ctx.succeed();
	}
}
