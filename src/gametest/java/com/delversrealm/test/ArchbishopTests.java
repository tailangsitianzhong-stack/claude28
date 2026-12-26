package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.enemy.Judgment;
import com.delversrealm.enemy.JudgmentArchbishop;
import com.delversrealm.enemy.LightPillar;
import com.delversrealm.enemy.ModEnemies;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;

/** The master of the cathedral away from it, and the floors on which he passes judgment. The judgment itself is played in client/ArchbishopClientTest. */
public class ArchbishopTests {
	private static JudgmentArchbishop archbishop(GameTestHelper ctx, double x, double z) {
		return (JudgmentArchbishop) monster(ctx, ModEnemies.JUDGMENT_ARCHBISHOP, x, z, false);
	}

	/** So that his light does not reach those who test something else beside him. */
	private static void walls(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y <= 5; y++) {
				for (int[] at : new int[][] {{i, 0}, {i, 7}, {0, i}, {7, i}}) {
					ctx.setBlock(at[0], y, at[1], net.minecraft.world.level.block.Blocks.STONE);
				}
			}
		}
	}

	private static List<LightPillar> pillars(GameTestHelper ctx, JudgmentArchbishop from) {
		return ctx.getLevel().getEntitiesOfClass(LightPillar.class, from.getBoundingBox().inflate(14.0));
	}

	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void hisCrosierComesDownInFront(GameTestHelper ctx) {
		floor(ctx);
		JudgmentArchbishop archbishop = archbishop(ctx, 3.5, 2.7);
		ServerPlayer before = player(ctx, 3.5, 5.6);
		ServerPlayer behind = player(ctx, 3.5, 0.5);
		archbishop.sweep();
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(before), "raised first"));
		ctx.runAfterDelay(18, () -> {
			ctx.assertTrue(hurt(before) && !hurt(behind), "who stands before him: " + before.getHealth() + ", behind: " + behind.getHealth());
			archbishop.discard();
			ctx.succeed();
		});
	}

	/** Four rays with room between them; later a second volley goes where there was room. */
	@GameTest(maxTicks = 120, environment = "delversrealm-test:apart")
	public void thereIsRoomBetweenHisRays(GameTestHelper ctx) {
		walls(ctx);
		JudgmentArchbishop archbishop = archbishop(ctx, 3.5, 1.2);
		ServerPlayer between = player(ctx, 3.5, 6.5);
		ServerPlayer hit = player(ctx, 3.5 - Math.tan(Math.toRadians(11.0)) * 5.0, 6.2);
		archbishop.onDungeonPhase(2);
		archbishop.rays();
		ctx.runAfterDelay(20, () -> ctx.assertTrue(!hurt(between) && !hurt(hit), "only lines so far"));
		ctx.runAfterDelay(38, () -> {
			boolean first = hurt(between);
			ctx.assertTrue(first != hurt(hit), "one of the two stands between them: " + between.getHealth() + ", " + hit.getHealth());
			between.setHealth(between.getMaxHealth());
			hit.setHealth(hit.getMaxHealth());
			between.clearFire();
			between.invulnerableTime = 0;
			hit.invulnerableTime = 0;
			place(ctx, between, 3.5, 6.5);
			place(ctx, hit, 3.5 - Math.tan(Math.toRadians(11.0)) * 5.0, 6.2);
		});
		ctx.runAfterDelay(48, () -> {
			ctx.assertTrue(!archbishop.busy(), "done");
			boolean[] was = {hurt(between)};
			ctx.assertTrue(!was[0], "nothing left behind");
			archbishop.rays();
		});
		ctx.runAfterDelay(90, () -> {
			ctx.assertTrue(hurt(between) != hurt(hit), "again one of them: " + between.getHealth() + ", " + hit.getHealth());
			archbishop.discard();
			ctx.succeed();
		});
	}

	/** Light falls where somebody stood when he raised his crosier. */
	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void whoeverStaysIsUnderTheFallingLight(GameTestHelper ctx) {
		walls(ctx);
		JudgmentArchbishop archbishop = archbishop(ctx, 3.5, 1.9);
		ServerPlayer stays = player(ctx, 1.5, 6.4);
		ServerPlayer goes = player(ctx, 6.4, 6.4);
		archbishop.slam();
		ctx.runAfterDelay(6, () -> {
			ctx.assertTrue(pillars(ctx, archbishop).size() >= 2, "a mark under both: " + pillars(ctx, archbishop).size());
			pillars(ctx, archbishop).stream().filter(p -> p.distanceTo(stays) > 1.0f && p.distanceTo(goes) > 1.0f).forEach(p -> p.discard()); // those that fall anywhere
			place(ctx, goes, 6.4, 2.0);
		});
		ctx.runAfterDelay(19, () -> ctx.assertTrue(!hurt(stays), "not yet"));
		ctx.runAfterDelay(27, () -> {
			ctx.assertTrue(hurt(stays) && !hurt(goes), "who stayed: " + stays.getHealth() + ", who went: " + goes.getHealth());
			archbishop.discard();
		});
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(pillars(ctx, archbishop).isEmpty(), "no light stays");
			ctx.succeed();
		});
	}

	/** Without a pulpit he passes no judgment, and can be beaten. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void awayFromTheCathedralHeOnlyFights(GameTestHelper ctx) {
		floor(ctx);
		JudgmentArchbishop archbishop = archbishop(ctx, 3.5, 3.5);
		archbishop.setHealth(archbishop.getMaxHealth() * 0.3f);
		archbishop.onDungeonPhase(2);
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(!archbishop.isJudging() && archbishop.judgment() == null && archbishop.getHealth() < archbishop.getMaxHealth() * 0.31f, "no judgment: " + archbishop.getHealth());
			archbishop.setHealth(0.0f);
			ctx.assertTrue(!archbishop.isAlive(), "and mortal");
			archbishop.discard();
			ctx.succeed();
		});
	}

	/** Neither the floor nor the light is saved or stays when he is not there. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void aFloorWithoutAJudgeIsGone(GameTestHelper ctx) {
		floor(ctx);
		Judgment floor = ModEnemies.JUDGMENT.create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
		LightPillar light = ModEnemies.LIGHT_PILLAR.create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
		for (var e : List.of(floor, light)) {
			e.snapTo(ctx.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1.0, 3.5)));
			ctx.getLevel().addFreshEntity(e);
		}
		place(ctx, player(ctx, 1.0, 1.0), 1.0, 1.0);
		ctx.assertTrue(!ModEnemies.JUDGMENT.canSummon() && !ModEnemies.JUDGMENT.canSerialize() && !ModEnemies.LIGHT_PILLAR.canSerialize(), "neither summoned nor saved");
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(floor.isRemoved() && light.isRemoved(), "gone");
			ctx.succeed();
		});
	}

	/** All 24 orders are different ones, and each gives the four parts of a floor four colours. */
	@GameTest
	public void everyOrderDealsOutAllFourColours(GameTestHelper ctx) {
		int[][] quarters = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
		Set<List<Judgment.Hue>> orders = new HashSet<>();
		for (int order = 0; order < 24; order++) {
			List<Judgment.Hue> dealt = new java.util.ArrayList<>();
			for (int[] at : quarters) {
				dealt.add(Judgment.hueAt(Judgment.Pattern.QUARTERS, order, at[0], at[1]));
			}
			ctx.assertTrue(EnumSet.copyOf(dealt).size() == 4, "order " + order + ": " + dealt);
			orders.add(dealt);
		}
		ctx.assertTrue(orders.size() == 24, "different orders: " + orders.size());
		ctx.succeed();
	}

	/** From wherever somebody stands they reach every colour in time, walking, and with half a second to look first. */
	@GameTest
	public void everyColourIsReachedInTime(GameTestHelper ctx) {
		double walks = 4.317 / 20.0;
		ctx.assertTrue(JudgmentArchbishop.trials().get(0).size() == 3 && JudgmentArchbishop.trials().get(1).size() == 4, "three times, then four");
		for (List<JudgmentArchbishop.Trial> trials : JudgmentArchbishop.trials()) {
			for (JudgmentArchbishop.Trial trial : trials) {
				double[] longest = new double[4];
				for (int x = -Judgment.REACH; x <= Judgment.REACH; x++) {
					for (int z = -Judgment.REACH; z <= Judgment.REACH; z++) {
						if (!Judgment.isFloor(x, z)) {
							continue;
						}
						double[] nearest = {99.0, 99.0, 99.0, 99.0};
						for (int i = -Judgment.REACH; i <= Judgment.REACH; i++) {
							for (int j = -Judgment.REACH; j <= Judgment.REACH; j++) {
								if (Judgment.isFloor(i, j)) {
									int hue = Judgment.hueAt(trial.pattern(), 0, i, j).ordinal();
									nearest[hue] = Math.min(nearest[hue], Math.hypot(Math.max(Math.abs(i - x) - 0.5, 0.0), Math.max(Math.abs(j - z) - 0.5, 0.0)));
								}
							}
						}
						for (int hue = 0; hue < 4; hue++) {
							longest[hue] = Math.max(longest[hue], nearest[hue]);
						}
					}
				}
				for (double way : longest) {
					ctx.assertTrue(way / walks + 10.0 <= trial.limit(), trial + " needs " + way / walks + " ticks for " + way + " blocks");
				}
			}
		}
		ctx.succeed();
	}
}
