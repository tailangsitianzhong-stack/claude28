package com.delversrealm.test;

import com.delversrealm.dungeon.Course.Stone;
import com.delversrealm.dungeon.Course;
import com.delversrealm.dungeon.CourseWork.Kind;
import com.delversrealm.dungeon.CourseWork;
import com.delversrealm.dungeon.Crossing;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.DungeonLayout.Type;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.ModItems;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The plans of the dungeons under the Forgotten Ruins, of the ways over their chasms and of what moves there. Playing one is tested in client/ChasmClientTest. */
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

	private record Planned(DungeonLayout plan, Room room, Course course) {}

	/** Planning takes the longest, so all processors do it. */
	private static List<Planned> plans(int seeds) {
		return plans(seeds, false);
	}

	private static List<Planned> plans(int seeds, boolean sunlit) {
		return IntStream.range(0, seeds * 3).parallel().boxed().flatMap(i -> {
			DungeonLayout plan = DungeonLayout.forgotten(i * 104729L, DungeonTheme.FORGOTTEN.get(i % 3), sunlit);
			return plan.rooms.stream().filter(r -> r.type() == Type.COURSE).map(room -> new Planned(plan, room, Course.of(plan, room)));
		}).toList();
	}

	@GameTest
	public void everyChasmCanBeCrossedBothWaysAndNothingLeftOut(GameTestHelper ctx) {
		crossable(ctx, plans(15));
	}

	/** The same rooms in the same places, but harder from the start and with less time between two blows. */
	@GameTest
	public void theSunMakesEveryWayHarderAndLeavesItPassable(GameTestHelper ctx) {
		DungeonLayout plain = DungeonLayout.forgotten(42, DungeonTheme.MIST);
		DungeonLayout sunlit = DungeonLayout.forgotten(42, DungeonTheme.MIST, true);
		ctx.assertTrue(sunlit.rooms.equals(plain.rooms) && plain.infusion == null && sunlit.infusion == Infusion.SUN, "the same rooms");
		ctx.assertTrue(sunlit.tier(sunlit.rooms.get(1)) == 2 && sunlit.tier(sunlit.rooms.get(4)) == 3 && sunlit.tier(sunlit.rooms.get(10)) == 3, "harder from the start");
		ctx.assertTrue(sunlit.toughness() > plain.toughness() * 1.3 && sunlit.force() > plain.force() * 1.2, "and so are the monsters");
		ctx.assertTrue(Course.of(sunlit, sunlit.rooms.get(1)) != Course.of(plain, plain.rooms.get(1)), "a way of its own");
		Map<Kind, Integer> most = Map.of(Kind.BLINK, 60, Kind.RAM, 60, Kind.SPEARS, 48, Kind.PENDULUM, 48);
		List<Planned> all = plans(12, true);
		for (Planned planned : all) {
			for (CourseWork work : planned.course().works) {
				ctx.assertTrue(work.cycle() <= most.getOrDefault(work.kind(), CourseWork.ALL_CYCLES) && CourseWork.ALL_CYCLES % work.cycle() == 0, "quicker: " + work);
			}
		}
		crossable(ctx, all);
	}

	private static void crossable(GameTestHelper ctx, List<Planned> all) {
		int fewest = 99;
		int most = 0;
		double sum = 0;
		for (Planned planned : all) {
			DungeonLayout plan = planned.plan();
			Room room = planned.room();
			Course course = planned.course();
			int tier = plan.tier(room);
			String at = plan.theme + " seed " + plan.seed + " room " + room.index() + ": ";
			List<Stone> way = course.way();
			ctx.assertTrue(way.equals(Course.of(plan, room).way()), at + "the same again");
			Direction in = room.fromParent();
			ctx.assertTrue(course.entry.contains(in.getStepX() * -Course.REACH, in.getStepZ() * -Course.REACH), at + "starts at the door");
			Direction out = plan.childrenOf(room).getFirst().fromParent();
			ctx.assertTrue(course.exit.contains(out.getStepX() * Course.REACH, out.getStepZ() * Course.REACH), at + "ends at the next door");
			for (int s = 1; s < way.size(); s++) {
				Stone from = way.get(s - 1);
				Stone to = way.get(s);
				int before = s - 1;
				int step = Math.abs(to.y() - from.y());
				boolean carried = course.works.stream().anyMatch(w -> w.at() == before && (w.kind() == Kind.DRAFT || w.kind() == Kind.PAD && step == 3));
				ctx.assertTrue(from.gap(to) >= 1.0 && (carried || step <= 1 && from.gap(to) <= Course.widest(tier, step)), at + "jump " + from + " to " + to);
				for (int other = 0; other < s - 1; other++) {
					ctx.assertTrue(way.get(other).gap(to) >= 3.0, at + "nothing can be left out easily: " + way.get(other) + " to " + to);
				}
			}
			for (Stone stone : course.stones) {
				ctx.assertTrue(stone.x() > -Course.REACH && stone.z() > -Course.REACH && stone.x() + stone.wx() <= Course.REACH && stone.z() + stone.wz() <= Course.REACH, at + "in the room: " + stone);
			}
			for (boolean back : new boolean[] {false, true}) {
				Crossing crossing = new Crossing(course, back, Crossing.spare(tier));
				ctx.assertTrue(crossing.possible(), at + "can be crossed " + (back ? "back" : "") + " with time to spare");
				// and by somebody who goes as soon as they can, from whatever moment on
				ctx.assertTrue(!Double.isNaN(LongStream.range(0, 240).mapToDouble(t -> crossing.leave(crossing.first(), 0.0, t)).filter(d -> !Double.isNaN(d)).findFirst().orElse(Double.NaN)), at + "a moment to start");
			}
			fewest = Math.min(fewest, course.stones.size());
			most = Math.max(most, course.stones.size());
			sum += course.stones.size();
		}
		System.out.println("[course] stones in a room: " + fewest + " to " + most + ", " + sum / all.size() + " on average");
		ctx.assertTrue(fewest >= 3, "long enough: " + fewest);
		ctx.succeed();
	}

	/** One kind of work in each of the first three rooms, two in each of the next, all three in the last. */
	@GameTest
	public void everyRoomHasItsWorks(GameTestHelper ctx) {
		Map<DungeonTheme, List<Kind>> own = Map.of(DungeonTheme.CLOCKTOWER, List.of(Kind.BLINK, Kind.RAM, Kind.PENDULUM), DungeonTheme.TOMB,
				List.of(Kind.CRUMBLE, Kind.SPEARS, Kind.BOULDER), DungeonTheme.MIST, List.of(Kind.BRIDGE, Kind.PAD, Kind.DRAFT));
		Map<Integer, List<Integer>> rooms = Map.of(1, List.of(0), 2, List.of(1), 4, List.of(2), 5, List.of(0, 1), 8, List.of(0, 2), 9, List.of(1, 2), 10, List.of(0, 1, 2));
		for (Planned planned : plans(4)) {
			Set<Kind> there = planned.course().works.stream().map(CourseWork::kind).collect(Collectors.toSet());
			Set<Kind> expected = rooms.get(planned.room().index()).stream().map(own.get(planned.plan().theme)::get).collect(Collectors.toSet());
			ctx.assertTrue(there.equals(expected), planned.plan().theme + " room " + planned.room().index() + ": " + there + " instead of " + expected);
			for (CourseWork work : planned.course().works) {
				ctx.assertTrue(CourseWork.ALL_CYCLES % work.cycle() == 0, "it repeats: " + work);
				ctx.assertTrue(work.at() >= 0 && work.at() < planned.course().way().size() - 1, "it belongs to a stone or a gap: " + work);
			}
		}
		ctx.succeed();
	}

	private static AABB standing(double x, double y, double z) {
		return new AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
	}

	/** What strikes does so just where and when it is seen, never without a warning, and always leaves time to pass. */
	@GameTest
	public void whatStrikesCanBeSeenComing(GameTestHelper ctx) {
		CourseWork ram = new CourseWork(Kind.RAM, 1, new Vec3(0.0, 0.0, 1.0), Direction.EAST, 0.0, 2.1, 2.0, 80, 0);
		CourseWork spears = new CourseWork(Kind.SPEARS, 1, new Vec3(0.0, 0.0, 1.0), Direction.EAST, 0.0, 2.1, 2.0, 60, 0);
		for (CourseWork work : List.of(ram, spears)) {
			AABB far = standing(1.7, 0.0, 1.0);
			int hits = 0;
			for (int t = 0; t < work.cycle(); t++) {
				Vec3 push = work.hits(far, t);
				if (push != null) {
					hits++;
					ctx.assertTrue(push.x > 0.0 && push.z == 0.0, "pushes away from the pillar: " + push);
					int warned = 0;
					for (int before = t - 30; before < t; before++) {
						warned += work.trembles(before) ? 1 : 0;
					}
					ctx.assertTrue(warned >= 10, work.kind() + " trembles first: " + warned);
				}
				ctx.assertTrue(work.hits(standing(1.0, 0.0, 3.0), t) == null && work.hits(standing(2.8, 0.0, 1.0), t) == null, "nothing beside it or beyond");
			}
			ctx.assertTrue(hits >= 5 && hits <= 12, work.kind() + " strikes for " + hits + " ticks");
		}
		CourseWork blade = new CourseWork(Kind.PENDULUM, 1, new Vec3(0.0, 12.0, 0.0), Direction.UP, 0.0, 10.7, 3.2, 60, 0);
		long struck = LongStream.range(0, 60).filter(t -> blade.hits(standing(0.0, 0.8, 0.0), t) != null).count();
		ctx.assertTrue(struck >= 8 && struck <= 24, "the blade is in the middle for " + struck + " of 60 ticks");
		ctx.assertTrue(LongStream.range(0, 60).allMatch(t -> blade.hits(standing(0.0, 0.8, 1.0), t) == null), "it never comes to the stones");
		CourseWork boulder = new CourseWork(Kind.BOULDER, 1, Vec3.ZERO, Direction.SOUTH, 0.0, 7.0, 3.0, 60, 0);
		for (int lane = -1; lane <= 1; lane += 2) {
			AABB body = standing(lane, 0.0, 0.0);
			boolean first = LongStream.range(0, 60).anyMatch(t -> boulder.hits(body, t) != null);
			boolean second = LongStream.range(60, 120).anyMatch(t -> boulder.hits(body, t) != null);
			ctx.assertTrue(first != second, "each side of the runway is struck by every other boulder");
		}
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
