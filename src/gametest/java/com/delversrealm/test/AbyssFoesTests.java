package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.enemy.AbyssKing;
import com.delversrealm.enemy.AbyssKnight;
import com.delversrealm.enemy.AbyssPriest;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Leaper;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.RoyalGuard;
import com.delversrealm.enemy.SoulOrb;
import com.delversrealm.enemy.WitheredWalker;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;

/** The monsters of the Abyssal Kingdom: each attack can be seen coming, hits where it is marked, and nowhere else. */
public class AbyssFoesTests {
	/** One after the other: nothing before the blow, a hit at it, and none on who has stepped back. */
	@GameTest(maxTicks = 420)
	public void eachHitsAtItsOwnMoment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		List<EntityType<? extends Brawler>> types = List.of(ModEnemies.ABYSS_SOLDIER, ModEnemies.ABYSS_KNIGHT, ModEnemies.ASH_REVENANT, ModEnemies.WITHERED_WALKER, ModEnemies.MIRE_CRAWLER);
		int[] blows = {7, 13, 8, 11, 6};
		for (int i = 0; i < types.size() * 2; i++) {
			int n = i / 2;
			boolean away = i % 2 == 1;
			int start = 1 + i * 40;
			Brawler[] mob = new Brawler[1];
			ctx.runAfterDelay(start, () -> {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				player.removeAllEffects();
				place(ctx, player, 3.5, 5.5);
				double[] reach = {1.6, 2.0, 1.4, 1.7, 1.4};
				double touch = reach[n] + types.get(n).getWidth() / 2.0;
				mob[0] = monster(ctx, types.get(n), 3.5, 5.5 - touch + (away ? -0.5 : 0.3), false);
				mob[0].attack();
			});
			ctx.runAfterDelay(start + blows[n] - 2, () -> ctx.assertTrue(!hurt(player), n + ": too early"));
			ctx.runAfterDelay(start + blows[n] + 2, () -> {
				ctx.assertTrue(hurt(player) != away, n + (away ? ": hits too far" : ": no hit"));
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(405, ctx::succeed);
	}

	@GameTest(maxTicks = 80)
	public void theCrawlerLeapsAndPoisons(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		Leaper crawler = monster(ctx, ModEnemies.MIRE_CRAWLER, 3.5, 1.2, false);
		crawler.setTarget(player);
		crawler.leap();
		ctx.runAfterDelay(14, () -> ctx.assertTrue(!hurt(player), "in the air"));
		ctx.runAfterDelay(19, () -> {
			ctx.assertTrue(hurt(player) && player.hasEffect(MobEffects.POISON), "stung as it lands");
			crawler.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theKnightRunsOverWhoStandsBetweenTheLines(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer before = player(ctx, 3.5, 4.5);
		ServerPlayer beside = player(ctx, 5.6, 4.5);
		AbyssKnight knight = monster(ctx, ModEnemies.ABYSS_KNIGHT, 3.5, 1.0, false);
		double start = knight.getZ();
		knight.charge();
		ctx.runAfterDelay(11, () -> ctx.assertTrue(knight.getZ() == start && !hurt(before), "only the lines so far"));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(hurt(before) && !hurt(beside), "in its way and beside it");
			ctx.assertTrue(Math.abs(knight.getZ() - start - 6.0) < 0.7, "it runs six blocks: " + (knight.getZ() - start));
			knight.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theArchersFireWithersAndCanBeSidestepped(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 5.5, 7.4);
		ServerPlayer nimble = player(ctx, 1.5, 7.4);
		Archer one = monster(ctx, ModEnemies.SOULFIRE_ARCHER, 5.5, 0.6, false);
		Archer other = monster(ctx, ModEnemies.SOULFIRE_ARCHER, 1.5, 0.6, false);
		one.setTarget(player);
		other.setTarget(nimble);
		one.draw();
		other.draw();
		ctx.runAfterDelay(17, () -> ctx.assertTrue(orbs(ctx, one).isEmpty() && !hurt(player), "still held in the hand"));
		ctx.runAfterDelay(21, () -> {
			ctx.assertTrue(!orbs(ctx, one).isEmpty(), "thrown");
			place(ctx, nimble, 3.4, 7.4);
		});
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(hurt(player) && player.hasEffect(MobEffects.WITHER), "burnt and withering");
			ctx.assertTrue(!hurt(nimble), "it bends only a little");
			one.discard();
			other.discard();
			ctx.succeed();
		});
	}

	private static List<SoulOrb> orbs(GameTestHelper ctx, Archer from) {
		return ctx.getLevel().getEntitiesOfClass(SoulOrb.class, from.getBoundingBox().inflate(12.0), o -> o.getOwner() == from);
	}

	@GameTest(maxTicks = 80)
	public void thePriestsPillarComesWhereTheRingWasLast(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer slow = player(ctx, 5.5, 5.5);
		ServerPlayer quick = player(ctx, 1.5, 5.5);
		AbyssPriest one = monster(ctx, ModEnemies.ABYSS_PRIEST, 5.5, 0.8, false);
		AbyssPriest other = monster(ctx, ModEnemies.ABYSS_PRIEST, 1.5, 0.8, false);
		one.setTarget(slow);
		other.setTarget(quick);
		one.cast(slow);
		other.cast(quick);
		ctx.runAfterDelay(9, () -> place(ctx, quick, 1.5, 3.2));
		ctx.runAfterDelay(16, () -> ctx.assertTrue(!hurt(slow), "only the ring so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(slow) && slow.hasEffect(MobEffects.WITHER) && !hurt(quick), "a pillar, and none under who has left");
			one.discard();
			other.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theWalkersRootsHoldWhoStays(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer slow = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 0.8, 6.0);
		WitheredWalker walker = monster(ctx, ModEnemies.WITHERED_WALKER, 3.5, 1.0, false);
		walker.setTarget(slow);
		walker.roots(slow);
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(slow), "only the ring so far"));
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(hurt(slow) && slow.hasEffect(MobEffects.SLOWNESS) && !hurt(beside), "held, and only there");
			walker.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theRoyalGuardPiercesItsLaneTwiceWhenHalfDead(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer far = player(ctx, 3.5, 7.4);
		ServerPlayer beside = player(ctx, 5.4, 4.0);
		RoyalGuard guard = monster(ctx, ModEnemies.ABYSS_ROYAL_GUARD, 3.5, 0.9, false);
		guard.setHealth(guard.getMaxHealth() * 0.4f);
		guard.setTarget(far);
		guard.thrust();
		ctx.runAfterDelay(16, () -> ctx.assertTrue(!hurt(far), "only the lane so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(far) && !hurt(beside), "far ahead, but not beside the lane");
			far.setHealth(far.getMaxHealth());
			far.invulnerableTime = 0;
			far.removeAllEffects();
			place(ctx, far, 3.5, 6.0);
		});
		ctx.runAfterDelay(38, () -> ctx.assertTrue(!hurt(far), "it draws back"));
		ctx.runAfterDelay(47, () -> {
			ctx.assertTrue(hurt(far), "and thrusts again");
			guard.discard();
			ctx.succeed();
		});
	}

	private static AbyssKing king(GameTestHelper ctx, double x, double z) {
		return (AbyssKing) monster(ctx, ModEnemies.ABYSS_KING, x, z, false);
	}

	/** One part after the other and in a batch of its own: what he does reaches as far as the next test. */
	@GameTest(maxTicks = 300, environment = "delversrealm-test:alone")
	public void theKingOfTheAbyss(GameTestHelper ctx) {
		theKingsWaveCanBeJumped(ctx, () -> theCracksOfHisSwordLeaveRoomBetweenThem(ctx, () -> hisSpellMovesTheFloorOfHisHallOnly(ctx, ctx::succeed)));
	}

	private static void clear(AbyssKing king, ServerPlayer... players) {
		king.discard();
		for (ServerPlayer player : players) {
			player.discard();
		}
	}

	/** One ring in the first phase, which passes under who jumps. */
	private static void theKingsWaveCanBeJumped(GameTestHelper ctx, Runnable then) {
		floor(ctx);
		ServerPlayer stands = player(ctx, 2.0, 6.0);
		ServerPlayer jumps = player(ctx, 5.0, 6.0);
		AbyssKing king = king(ctx, 3.5, 1.0);
		king.wave();
		ctx.runAfterDelay(23, () -> ctx.assertTrue(!hurt(stands), "still drawing breath"));
		for (int t = 24; t < 50; t++) {
			ctx.runAfterDelay(t, () -> jumps.setOnGround(false));
		}
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(stands) && stands.hasEffect(MobEffects.WITHER) && !hurt(jumps), "over the ring or in it");
			stands.setHealth(stands.getMaxHealth());
			stands.removeAllEffects();
		});
		ctx.runAfterDelay(75, () -> {
			ctx.assertTrue(!hurt(stands), "there is no second one yet");
			clear(king, stands, jumps);
			then.run();
		});
	}

	/** In the second phase cracks run ahead of him and every 60 degrees; between two of them it is safe. */
	private static void theCracksOfHisSwordLeaveRoomBetweenThem(GameTestHelper ctx, Runnable then) {
		floor(ctx);
		ServerPlayer on = player(ctx, 3.5, 7.0);
		ServerPlayer between = player(ctx, 6.9, 5.9);
		AbyssKing king = king(ctx, 3.5, 0.5);
		king.onDungeonPhase(2);
		king.slam();
		ctx.runAfterDelay(21, () -> ctx.assertTrue(!hurt(on), "only marked so far"));
		ctx.runAfterDelay(40, () -> {
			ctx.assertTrue(hurt(on) && !hurt(between), "on a crack and between two: " + on.getHealth() + ", " + between.getHealth());
			clear(king, on, between);
			then.run();
		});
	}

	/** In his hall the floor does it, elsewhere pillars where his foes stood. */
	private static void hisSpellMovesTheFloorOfHisHallOnly(GameTestHelper ctx, Runnable then) {
		floor(ctx);
		ServerPlayer stays = player(ctx, 3.5, 6.5);
		AbyssKing king = king(ctx, 3.5, 1.0);
		king.cast();
		ctx.assertTrue(king.commandsFloor() && !king.raisesFloor(), "no hall here");
		ctx.runAfterDelay(24, () -> ctx.assertTrue(!hurt(stays), "only a ring so far"));
		ctx.runAfterDelay(29, () -> {
			ctx.assertTrue(hurt(stays), "a pillar");
			king.discard();
			stays.setHealth(stays.getMaxHealth());
			stays.removeAllEffects();
			stays.invulnerableTime = 0;
			AbyssKing home = king(ctx, 3.5, 1.0);
			home.addTag(DungeonFight.TAG);
			home.cast();
			ctx.assertTrue(home.raisesFloor() && !home.raisesFloor(), "the floor is told once");
			ctx.runAfterDelay(30, () -> {
				ctx.assertTrue(!hurt(stays), "he leaves it to the floor");
				clear(home, stays);
				then.run();
			});
		});
	}

	/** Whoever stands beside him and lets him swing sees as much of his spells as whoever keeps away. In a batch of its own too. */
	@GameTest(maxTicks = 700, environment = "delversrealm-test:toetotoe")
	public void theKingCastsWhileFoughtToeToToe(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer close = player(ctx, 3.5, 5.0);
		close.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
		AbyssKing king = (AbyssKing) monster(ctx, ModEnemies.ABYSS_KING, 3.5, 2.0, true);
		Map<Action, Integer> begun = new EnumMap<>(Action.class);
		Action[] doing = {null};
		ctx.onEachTick(() -> {
			if (ctx.getTick() > 600) {
				return;
			}
			place(ctx, close, 3.5, 5.0);
			close.setHealth(close.getMaxHealth());
			king.setTarget(close);
			Action now = king.busy() ? king.shownAction() : null;
			if (now != null && now != doing[0]) {
				begun.merge(now, 1, Integer::sum);
			}
			doing[0] = now;
		});
		ctx.runAtTickTime(601, () -> {
			clear(king, close);
			ctx.assertTrue(begun.getOrDefault(Action.SLASH, 0) > 0, "he swings: " + begun);
			ctx.assertTrue(begun.getOrDefault(Action.CAST, 0) >= 2 && begun.getOrDefault(Action.WAVE, 0) >= 1, "and casts while he does: " + begun);
			ctx.succeed();
		});
	}

	/** The doors of the castle are three blocks wide and three high; the king waits in his hall. */
	@GameTest
	public void theyFitWhereTheyLive(GameTestHelper ctx) {
		for (EntityType<? extends DungeonMonster> type : List.of(ModEnemies.ABYSS_SOLDIER, ModEnemies.SOULFIRE_ARCHER, ModEnemies.ABYSS_KNIGHT, ModEnemies.ABYSS_PRIEST,
				ModEnemies.ASH_REVENANT, ModEnemies.WITHERED_WALKER, ModEnemies.MIRE_CRAWLER)) {
			ctx.assertTrue(type.getWidth() * 1.15f < 2.0f && type.getHeight() * 1.15f < 3.4f, type + " " + type.getWidth() + " x " + type.getHeight());
		}
		AABB king = ModEnemies.ABYSS_KING.getDimensions().makeBoundingBox(0.0, 0.0, 0.0);
		ctx.assertTrue(king.getXsize() < 3.0 && king.getYsize() < 6.0, "the king");
		ctx.succeed();
	}
}
