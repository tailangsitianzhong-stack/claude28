package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.PerkTests.companion;
import static com.delversrealm.test.PerkTests.owner;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.EmberShell;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.SiegeBeast;
import com.delversrealm.enemy.StormGolem;
import com.delversrealm.enemy.StormSoldier;
import com.delversrealm.enemy.WaterBolt;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.Seraph;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** The monsters of the dungeons: their blows come after a wind-up, land where the animation shows them and can be stepped out of. */
public class MonsterTests {
	/** A monster looking towards +z. Without AI it only does what the test tells it to. */
	static <T extends DungeonMonster> T monster(GameTestHelper ctx, EntityType<T> type, double x, double z, boolean ai) {
		T mob = type.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		Vec3 at = ctx.absoluteVec(new Vec3(x, 1.0, z));
		mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		mob.setYBodyRot(0.0f);
		mob.setNoAi(!ai);
		mob.setPersistenceRequired();
		ctx.getLevel().addFreshEntity(mob);
		return mob;
	}

	static ServerPlayer player(GameTestHelper ctx, double x, double z) {
		ServerPlayer player = owner(ctx);
		place(ctx, player, x, z);
		return player;
	}

	static void place(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		Vec3 at = ctx.absoluteVec(new Vec3(x, 1.0, z));
		player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
		player.setOnGround(true);
	}

	static boolean hurt(ServerPlayer player) {
		return player.getHealth() < player.getMaxHealth();
	}

	@GameTest
	public void everyDungeonIsFilledByItsOwnMonsters(GameTestHelper ctx) {
		EntityType<?>[][] expected = {
				{ModEnemies.RUIN_SOLDIER, ModEnemies.RUIN_ARCHER, ModEnemies.RUIN_GOLEM, ModEnemies.RUIN_ACOLYTE,
						ModEnemies.RUIN_SERAPH, ModEnemies.RUIN_KNIGHT_LORD},
				{ModEnemies.CRYSTAL_SOLDIER, ModEnemies.CRYSTAL_ARCHER, ModEnemies.CRYSTAL_GOLEM, ModEnemies.CRYSTAL_ACOLYTE,
						ModEnemies.CRYSTAL_SERAPH, ModEnemies.CRYSTAL_COLOSSUS},
				{ModEnemies.EMBER_SOLDIER, ModEnemies.EMBER_ARCHER, ModEnemies.EMBER_GOLEM, ModEnemies.EMBER_ACOLYTE,
						ModEnemies.EMBER_SIEGE_BEAST, ModEnemies.EMBER_FORGE_MASTER},
				{ModEnemies.OCEAN_SOLDIER, ModEnemies.OCEAN_ARCHER, ModEnemies.OCEAN_GOLEM, ModEnemies.OCEAN_ACOLYTE,
						ModEnemies.OCEAN_SERAPH, ModEnemies.OCEAN_LEVIATHAN},
				{ModEnemies.STORM_SOLDIER, ModEnemies.STORM_ARCHER, ModEnemies.STORM_GOLEM, ModEnemies.STORM_ACOLYTE,
						ModEnemies.STORM_SERAPH, ModEnemies.STORM_SWORDMASTER},
				{ModEnemies.BLOOD_SOLDIER, ModEnemies.BLOOD_ARCHER, ModEnemies.BLOOD_GOLEM, ModEnemies.BLOOD_ACOLYTE,
						ModEnemies.BLOOD_SERAPH, ModEnemies.BLOOD_REAPER}};
		DungeonTheme[] themes = {DungeonTheme.RUINS, DungeonTheme.CRYSTAL, DungeonTheme.EMBER, DungeonTheme.OCEAN, DungeonTheme.STORM, DungeonTheme.BLOOD};
		EnemyRole[] roles = {EnemyRole.FRONT, EnemyRole.RANGED, EnemyRole.HEAVY, EnemyRole.SUPPORT, EnemyRole.GUARDIAN, EnemyRole.BOSS};
		for (int t = 0; t < themes.length; t++) {
			for (int i = 0; i < roles.length; i++) {
				for (int n = 0; n < 8; n++) {
					EntityType<?> picked = roles[i].pick(themes[t], ctx.getLevel().getRandom());
					ctx.assertTrue(picked == expected[t][i], themes[t] + " " + roles[i] + " is " + picked);
				}
			}
		}
		ctx.succeed();
	}

	/** The heavy one of each Forgotten dungeon is its own, not the golem of the ruins. */
	@GameTest
	public void theForgottenDungeonsHaveHeavyOnesOfTheirOwn(GameTestHelper ctx) {
		EntityType<?>[] own = {ModEnemies.PISTON_BRUTE, ModEnemies.COFFIN_GUARD, ModEnemies.RESIN_HULK};
		DungeonTheme[] themes = {DungeonTheme.CLOCKTOWER, DungeonTheme.TOMB, DungeonTheme.MIST};
		for (int t = 0; t < themes.length; t++) {
			for (int n = 0; n < 8; n++) {
				EntityType<?> picked = EnemyRole.HEAVY.pick(themes[t], ctx.getLevel().getRandom());
				ctx.assertTrue(picked == own[t], themes[t] + " heavy is " + picked);
			}
		}
		ctx.succeed();
	}

	/** Each soldier and golem, one after the other: nothing before its blow, a hit at it. */
	@GameTest(maxTicks = 330)
	public void everySoldierAndGolemHitsAtItsOwnMoment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		java.util.List<EntityType<? extends Brawler>> types = java.util.List.of(ModEnemies.RUIN_SOLDIER, ModEnemies.CRYSTAL_SOLDIER, ModEnemies.EMBER_SOLDIER, ModEnemies.OCEAN_SOLDIER, ModEnemies.STORM_SOLDIER,
				ModEnemies.RUIN_GOLEM, ModEnemies.CRYSTAL_GOLEM, ModEnemies.EMBER_GOLEM, ModEnemies.OCEAN_GOLEM, ModEnemies.STORM_GOLEM);
		int[] blows = {7, 7, 8, 8, 7, 11, 10, 11, 11, 12};
		for (int i = 0; i < types.size(); i++) {
			int n = i;
			int start = 1 + i * 30;
			Brawler[] mob = new Brawler[1];
			ctx.runAfterDelay(start, () -> {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				place(ctx, player, 3.5, 4.0);
				mob[0] = monster(ctx, types.get(n), 3.5, n < 5 ? 2.8 : 2.2, false);
				mob[0].attack();
			});
			ctx.runAfterDelay(start + blows[i] - 2, () -> ctx.assertTrue(!hurt(player), n + ": too early"));
			ctx.runAfterDelay(start + blows[i] + 2, () -> {
				ctx.assertTrue(hurt(player), n + ": no hit");
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(310, ctx::succeed);
	}

	@GameTest(maxTicks = 100)
	public void theEmberArchersArrowsBurn(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		Archer archer = monster(ctx, ModEnemies.EMBER_ARCHER, 3.5, 0.5, false);
		archer.setTarget(player);
		archer.draw();
		ctx.runAfterDelay(13, () -> ctx.assertTrue(arrows(ctx, archer).isEmpty(), "still drawing"));
		ctx.runAfterDelay(17, () -> {
			var shot = arrows(ctx, archer);
			ctx.assertTrue(shot.isEmpty() ? player.isOnFire() : shot.get(0).isOnFire(), "a burning arrow");
			archer.discard();
			ctx.succeed();
		});
	}

	private static java.util.List<AbstractArrow> arrows(GameTestHelper ctx, DungeonMonster from) {
		return ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, from.getBoundingBox().inflate(12.0), a -> a.getOwner() == from);
	}

	private static final java.util.List<EntityType<Boss>> BOSSES = java.util.List.of(ModEnemies.RUIN_KNIGHT_LORD, ModEnemies.CRYSTAL_COLOSSUS, ModEnemies.EMBER_FORGE_MASTER,
			ModEnemies.OCEAN_LEVIATHAN, ModEnemies.STORM_SWORDMASTER, ModEnemies.BLOOD_REAPER, ModEnemies.ABYSS_KING, ModEnemies.CLOCKWORK_REGENT,
			ModEnemies.TRIAL_PHARAOH, ModEnemies.MIST_SOVEREIGN, ModEnemies.GAOLER_KING, ModEnemies.JUDGMENT_ARCHBISHOP, ModEnemies.LIGHT_EATER);

	@GameTest
	public void theScenesOfTheBossesLastAsLongAsTheirAnimations(GameTestHelper ctx) {
		for (EntityType<Boss> type : BOSSES) {
			String file = "/assets/delversrealm/monster_animations/" + EntityType.getKey(type).getPath() + ".json";
			try (var in = new java.io.InputStreamReader(Boss.class.getResourceAsStream(file), java.nio.charset.StandardCharsets.UTF_8)) {
				var animations = com.google.gson.JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("animations");
				var scene = type.create(ctx.getLevel(), EntitySpawnReason.TRIGGERED).style().scene();
				ctx.assertTrue(Math.round(animations.getAsJsonObject("spawn").get("length").getAsFloat() * 20) == scene.spawnTicks(), "spawn of " + file);
				ctx.assertTrue(Math.round(animations.getAsJsonObject("death").get("length").getAsFloat() * 20) == scene.deathTicks(), "death of " + file);
			} catch (java.io.IOException e) {
				throw new java.io.UncheckedIOException(e);
			}
		}
		ctx.succeed();
	}

	@GameTest(maxTicks = 260)
	public void theKingMakesHisEntranceAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.RUIN_KNIGHT_LORD);
	}

	@GameTest(maxTicks = 260)
	public void theRegentMakesHisEntranceAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.CLOCKWORK_REGENT);
	}

	@GameTest(maxTicks = 260)
	public void thePharaohMakesHisEntranceAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.TRIAL_PHARAOH);
	}

	@GameTest(maxTicks = 260)
	public void theSovereignComesOutOfTheMistAndGoesBack(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.MIST_SOVEREIGN);
	}

	@GameTest(maxTicks = 260)
	public void theGaolerFallsFromTheCeilingAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.GAOLER_KING);
	}

	@GameTest(maxTicks = 260)
	public void theArchbishopComesDownAndLeavesHisMask(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.JUDGMENT_ARCHBISHOP);
	}

	@GameTest(maxTicks = 260)
	public void theLightEaterRisesAndIsSwallowed(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.LIGHT_EATER);
	}

	@GameTest(maxTicks = 260)
	public void theColossusMakesItsEntranceAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.CRYSTAL_COLOSSUS);
	}

	@GameTest(maxTicks = 260)
	public void theForgeMasterMakesHisEntranceAndFallsApart(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.EMBER_FORGE_MASTER);
	}

	@GameTest(maxTicks = 260)
	public void theLeviathanRisesFromTheWaterAndSinksBack(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.OCEAN_LEVIATHAN);
	}

	@GameTest(maxTicks = 260)
	public void theSwordmasterComesAndGoesWithLightning(GameTestHelper ctx) {
		entranceAndEnd(ctx, ModEnemies.STORM_SWORDMASTER);
	}

	private static void wall(GameTestHelper ctx, int z) {
		for (int x = 0; x <= 7; x++) {
			for (int y = 1; y <= 6; y++) {
				ctx.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
			}
		}
	}

	/** From one wall to the other in an instant; from the second phase on lightning follows it. */
	@GameTest(maxTicks = 80)
	public void theSwordmasterCutsAcrossTheRoom(GameTestHelper ctx) {
		floor(ctx);
		wall(ctx, 7);
		ServerPlayer near = player(ctx, 3.5, 4.2);
		ServerPlayer beside = player(ctx, 1.2, 4.2);
		Boss boss = monster(ctx, ModEnemies.STORM_SWORDMASTER, 3.5, 1.2, false);
		boss.onDungeonPhase(2);
		double start = boss.getZ();
		ServerPlayer[] late = new ServerPlayer[1];
		boss.flash();
		ctx.runAfterDelay(22, () -> ctx.assertTrue(!hurt(near) && boss.getZ() == start, "only the lane so far"));
		ctx.runAfterDelay(31, () -> {
			ctx.assertTrue(hurt(near) && !hurt(beside), "cuts who is on the lane: " + near.getHealth() + ", " + beside.getHealth());
			ctx.assertTrue(boss.getZ() - start > 3.4 && boss.getZ() - start < 4.6, "to the wall, not " + (boss.getZ() - start));
			late[0] = player(ctx, 3.5, 2.5);
		});
		ctx.runAfterDelay(39, () -> ctx.assertTrue(!hurt(late[0]), "the lightning takes a moment"));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(late[0]) && !hurt(beside), "lightning on the lane, and only there");
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 160)
	public void theSwordmasterCutsThreeTimesInTheLastPhase(GameTestHelper ctx) {
		floor(ctx);
		wall(ctx, 0);
		wall(ctx, 7);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
		player.setHealth(1000.0f);
		Boss boss = monster(ctx, ModEnemies.STORM_SWORDMASTER, 3.5, 2.6, true);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		boss.setTarget(player);
		boss.onDungeonPhase(3);
		boss.flash();
		int[] seen = {0, 0}; // rushes, and when the last one was
		Vec3[] at = {boss.position()};
		int[] time = {0};
		ctx.onEachTick(() -> {
			time[0]++;
			place(ctx, player, 3.5, 4.0); // is thrown about otherwise
			if (boss.position().distanceTo(at[0]) > 0.4) {
				if (time[0] - seen[1] > 10) {
					seen[0]++;
				}
				seen[1] = time[0];
			}
			at[0] = boss.position();
		});
		ctx.runAfterDelay(110, () -> {
			ctx.assertTrue(seen[0] == 3, "three rushes, not " + seen[0]);
			ctx.assertTrue(boss.leavesRoomForWave() || boss.shownAction() == Action.SLAM || boss.shownAction() == Action.DASH, "and no more of them to come");
			boss.discard();
			ctx.succeed();
		});
	}

	/** Three cuts, each of which counts; the last reaches further. */
	@GameTest(maxTicks = 60)
	public void theSwordmastersFlurryEndsWithTheWidestCut(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 3.6);
		ServerPlayer far = player(ctx, 3.5, 7.0);
		for (ServerPlayer player : java.util.List.of(near, far)) {
			player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
			player.setHealth(1000.0f);
		}
		Boss boss = monster(ctx, ModEnemies.STORM_SWORDMASTER, 3.5, 0.3, false);
		boss.flurry();
		java.util.List<Float> health = new java.util.ArrayList<>();
		for (int at : new int[] {14, 19, 26, 34}) {
			ctx.runAfterDelay(at, () -> {
				health.add(near.getHealth());
				if (at == 26) {
					ctx.assertTrue(!hurt(far), "the first two do not reach that far");
				}
			});
		}
		ctx.runAfterDelay(35, () -> {
			ctx.assertTrue(health.get(0) == 1000.0f && health.get(1) < health.get(0) && health.get(2) < health.get(1), "cut after cut: " + health);
			ctx.assertTrue(health.get(2) - health.get(3) > health.get(1) - health.get(2) && hurt(far), "the last is the worst: " + health);
			boss.discard();
			ctx.succeed();
		});
	}

	/** It rushes past where its target stood and cuts everybody on the line, but nobody beside it. */
	@GameTest(maxTicks = 60)
	public void theStormSoldierRushesAlongItsLine(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 3.5);
		ServerPlayer far = player(ctx, 3.5, 5.5);
		ServerPlayer beside = player(ctx, 5.5, 4.5);
		StormSoldier soldier = monster(ctx, ModEnemies.STORM_SOLDIER, 3.5, 0.6, false);
		double start = soldier.getZ();
		soldier.dash();
		ctx.runAfterDelay(9, () -> ctx.assertTrue(!hurt(near) && !hurt(far) && soldier.getZ() == start, "only the line so far"));
		ctx.runAfterDelay(16, () -> {
			ctx.assertTrue(hurt(near) && hurt(far), "both cut: " + near.getHealth() + ", " + far.getHealth());
			ctx.assertTrue(!hurt(beside), "a step to the side is enough");
			ctx.assertTrue(Math.abs(soldier.getZ() - start - 7.0) < 0.2, "seven blocks further on, not " + (soldier.getZ() - start));
			soldier.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theStormSoldierDashesAtThoseWhoKeepAway(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		StormSoldier soldier = monster(ctx, ModEnemies.STORM_SOLDIER, 3.5, 1.0, true);
		soldier.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		soldier.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(soldier.shownAction() == Action.DASH && hurt(player), "a dash, not " + soldier.shownAction());
			soldier.discard();
		});
	}

	/** The lightning goes where the target was a third of a second earlier, through everybody on the way. */
	@GameTest(maxTicks = 100)
	public void theStormArchersLightningCanBeSteppedOutOf(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 7.0);
		ServerPlayer between = player(ctx, 3.5, 4.5);
		Archer archer = monster(ctx, ModEnemies.STORM_ARCHER, 3.5, 1.0, false);
		archer.setTarget(target);
		archer.draw();
		ctx.runAfterDelay(13, () -> {
			ctx.assertTrue(!hurt(target) && !hurt(between), "only the line so far");
			place(ctx, target, 5.5, 7.0);
		});
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(!hurt(target), "out of the line in time");
			ctx.assertTrue(hurt(between), "who stayed on it is hit");
			place(ctx, target, 3.5, 7.0);
			archer.draw();
		});
		ctx.runAfterDelay(41, () -> {
			ctx.assertTrue(hurt(target), "who stands still is hit");
			archer.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theStormGolemsRingPassesUnderWhoeverJumps(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer standing = player(ctx, 5.0, 5.5);
		ServerPlayer jumping = player(ctx, 2.0, 5.5);
		StormGolem golem = monster(ctx, ModEnemies.STORM_GOLEM, 3.5, 1.5, false);
		golem.attack();
		ctx.onEachTick(() -> jumping.setOnGround(false));
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(standing), "out of reach of the blow itself"));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(hurt(standing), "but not of the ring");
			ctx.assertTrue(!hurt(jumping), "it passes under who is in the air");
			golem.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theStormAcolyteQuickensTheOthers(GameTestHelper ctx) {
		floor(ctx);
		Acolyte acolyte = monster(ctx, ModEnemies.STORM_ACOLYTE, 2.5, 2.5, false);
		StormSoldier soldier = monster(ctx, ModEnemies.STORM_SOLDIER, 5.5, 4.5, false);
		acolyte.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		ctx.runAfterDelay(12, () -> {
			ctx.assertTrue(soldier.hasEffect(net.minecraft.world.effect.MobEffects.SPEED) && !acolyte.hasEffect(net.minecraft.world.effect.MobEffects.SPEED), "faster");
			acolyte.discard();
			soldier.discard();
			ctx.succeed();
		});
	}

	/** Lightning falls in front of the seraph and to both sides of there, but not right before it. */
	@GameTest(maxTicks = 60)
	public void theStormSeraphsLightningFallsOnBothSides(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer target = player(ctx, 3.5, 4.0);
		ServerPlayer left = player(ctx, 7.0, 4.0);
		ServerPlayer close = player(ctx, 3.5, 2.2);
		Seraph seraph = monster(ctx, ModEnemies.STORM_SERAPH, 3.5, 0.5, false);
		seraph.judge(target.position());
		ctx.runAfterDelay(16, () -> ctx.assertTrue(!hurt(target) && !hurt(left), "only marked so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(target) && hurt(left), "both circles: " + target.getHealth() + ", " + left.getHealth());
			ctx.assertTrue(!hurt(close), "close to it is safe");
			seraph.discard();
			ctx.succeed();
		});
	}

	/** It does not aim perfectly, so it gets several shots. */
	@GameTest(maxTicks = 220)
	public void theOceanArcherShootsWater(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		player.igniteForSeconds(60.0f);
		Archer archer = monster(ctx, ModEnemies.OCEAN_ARCHER, 3.5, 1.0, false);
		archer.setTarget(player);
		archer.draw();
		ctx.runAfterDelay(8, () -> ctx.assertTrue(bolts(ctx, archer) == 0, "not yet"));
		ctx.runAfterDelay(11, () -> ctx.assertTrue(bolts(ctx, archer) == 1, "a ball of water"));
		for (int shot = 1; shot < 6; shot++) {
			ctx.runAfterDelay(shot * 30, () -> {
				player.setHealth(player.getMaxHealth());
				archer.draw();
			});
		}
		ctx.runAfterDelay(12, () -> ctx.succeedWhen(() -> {
			ctx.assertTrue(!player.isOnFire(), "a hit puts out the fire");
			ctx.assertTrue(hurt(player) && bolts(ctx, archer) == 0, "it hurts, and the ball is gone");
			archer.discard();
		}));
	}

	private static int bolts(GameTestHelper ctx, DungeonMonster from) {
		return ctx.getLevel().getEntitiesOfClass(WaterBolt.class, from.getBoundingBox().inflate(12.0), b -> b.getOwner() == from).size();
	}

	@GameTest(maxTicks = 100)
	public void theOceanSeraphThrustsAndCallsTheTide(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer front = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 6.5, 4.5);
		Seraph seraph = monster(ctx, ModEnemies.OCEAN_SERAPH, 3.5, 2.5, false);
		seraph.slash();
		ctx.assertTrue(seraph.shownAction() == Action.THRUST, "a thrust");
		ctx.runAfterDelay(6, () -> ctx.assertTrue(!hurt(front), "the spear is still drawn back"));
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(hurt(front), "hit from afar");
			ctx.assertTrue(!hurt(beside), "but only straight ahead: " + beside.getHealth());
			front.setHealth(front.getMaxHealth());
			front.invulnerableTime = 0;
			place(ctx, front, 3.5, 5.9);
		});
		ctx.runAfterDelay(25, () -> {
			place(ctx, front, 3.5, 5.9);
			seraph.judge(front.position());
			ctx.assertTrue(seraph.shownAction() == Action.TIDE, "the tide");
		});
		ctx.runAfterDelay(40, () -> ctx.assertTrue(!hurt(front), "only marked so far"));
		ctx.runAfterDelay(44, () -> {
			ctx.assertTrue(hurt(front), "the water breaks out");
			seraph.discard();
			ctx.succeed();
		});
	}

	/** The jet sweeps from its right to its left: one after the other is hit, those at its feet and behind it are not. */
	@GameTest(maxTicks = 100)
	public void theLeviathansBreathSweepsAcross(GameTestHelper ctx) {
		floor(ctx);
		// it looks along +z, so its right is at lower x
		ServerPlayer right = player(ctx, 1.4, 6.0);
		ServerPlayer left = player(ctx, 5.6, 6.0);
		ServerPlayer below = player(ctx, 3.5, 3.4);
		Boss boss = monster(ctx, ModEnemies.OCEAN_LEVIATHAN, 3.5, 1.0, false);
		boss.breathe();
		ctx.runAfterDelay(19, () -> ctx.assertTrue(!hurt(right) && !hurt(left), "drawing breath"));
		ctx.runAfterDelay(27, () -> ctx.assertTrue(hurt(right) && !hurt(left), "its right first: " + right.getHealth() + ", " + left.getHealth()));
		ctx.runAfterDelay(38, () -> {
			ctx.assertTrue(hurt(left), "then its left");
			ctx.assertTrue(!hurt(below), "it passes over whoever stands at its feet");
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theLeviathanBreathesAtThoseWhoKeepAway(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.5);
		Boss boss = monster(ctx, ModEnemies.OCEAN_LEVIATHAN, 3.5, 1.5, true);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		boss.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(boss.shownAction() == Action.BREATH, "a breath, not " + boss.shownAction());
			boss.discard();
		});
	}

	/** From the second phase on a ring of water runs outwards from where it slams: whoever is in the air lets it pass. */
	@GameTest(maxTicks = 160)
	public void theLeviathansSlamSendsARingOfWater(GameTestHelper ctx) {
		floor(ctx);
		// it looks along +z and slams 4.6 blocks ahead
		ServerPlayer stands = player(ctx, 0.5, 3.0);
		ServerPlayer jumps = player(ctx, 6.5, 3.0);
		Boss boss = monster(ctx, ModEnemies.OCEAN_LEVIATHAN, 3.5, 1.0, false);
		boss.slam();
		ctx.runAfterDelay(47, () -> ctx.assertTrue(!hurt(stands) && !hurt(jumps), "in the first phase it only hits where it lands"));
		ctx.runAfterDelay(50, () -> {
			boss.onDungeonPhase(2);
			boss.slam();
		});
		ctx.runAfterDelay(73, () -> {
			ctx.assertTrue(!hurt(stands), "not there yet");
			jumps.setOnGround(false);
		});
		for (int t = 74; t < 96; t++) {
			ctx.runAfterDelay(t, () -> jumps.setOnGround(false));
		}
		ctx.runAfterDelay(96, () -> {
			ctx.assertTrue(hurt(stands), "the ring arrives");
			ctx.assertTrue(!hurt(jumps), "and passes under who jumps");
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 210)
	public void inTheLastPhaseTheLeviathanBreathesTwiceButNeverIntoItsWave(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.5);
		Boss boss = monster(ctx, ModEnemies.OCEAN_LEVIATHAN, 3.5, 1.5, true);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		boss.setTarget(player);
		boss.onWave(true);
		ctx.onEachTick(() -> {
			player.setHealth(player.getMaxHealth());
			place(ctx, player, 3.5, 7.5);
		});
		ctx.runAfterDelay(95, () -> {
			ctx.assertTrue(boss.shownAction() != Action.BREATH, "not while the wave is under way");
			boss.onWave(false);
			boss.onDungeonPhase(3);
			boss.breathe(); // 48 ticks
		});
		ctx.runAfterDelay(97, () -> ctx.assertTrue(!boss.leavesRoomForWave(), "and the wave waits for it, too"));
		ctx.runAfterDelay(170, () -> ctx.assertTrue(boss.shownAction() == Action.BREATH && !boss.leavesRoomForWave(), "a second one"));
		ctx.runAfterDelay(196, () -> {
			ctx.assertTrue(boss.leavesRoomForWave(), "but no third: " + boss.shownAction());
			boss.discard();
			ctx.succeed();
		});
	}

	static void entranceAndEnd(GameTestHelper ctx, EntityType<Boss> type) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.5);
		Boss boss = monster(ctx, type, 3.5, 3.0, true);
		boss.finalizeSpawn(ctx.getLevel(), ctx.getLevel().getCurrentDifficultyAt(boss.blockPosition()), EntitySpawnReason.TRIGGERED, null);
		boss.setTarget(player);
		Vec3 start = boss.position();
		int spawn = boss.style().scene().spawnTicks();
		int death = boss.style().scene().deathTicks();
		var blow = ctx.getLevel().damageSources().playerAttack(player);
		ctx.assertTrue(boss.isAppearing() && boss.shownAction() == Action.SPAWN, "it appears");
		ctx.runAfterDelay(spawn - 4, () -> {
			ctx.assertTrue(boss.isAppearing() && boss.position().distanceTo(start) < 0.1, "it stays where it is");
			ctx.assertTrue(!boss.hurtServer(ctx.getLevel(), blow, 10.0f) && boss.getHealth() == boss.getMaxHealth(), "unhurt until it is there");
			ctx.assertTrue(!hurt(player), "and hurts nobody either: " + player.getHealth());
		});
		ctx.runAfterDelay(spawn + 3, () -> {
			ctx.assertTrue(!boss.isAppearing() && boss.shownAction() != Action.SPAWN, "it is there");
			boss.setNoAi(true);
			ctx.assertTrue(boss.hurtServer(ctx.getLevel(), blow, 10.0f), "now it can be hurt");
			boss.kill(ctx.getLevel());
			ctx.assertTrue(!boss.isAlive(), "beaten");
		});
		ctx.runAfterDelay(spawn + 3 + death - 5, () -> ctx.assertTrue(!boss.isRemoved(), "it takes its time to fall"));
		ctx.runAfterDelay(spawn + 3 + death + 5, () -> {
			ctx.assertTrue(boss.isRemoved(), "and is gone");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theColossusSlamBreaksOutInFront(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer front = player(ctx, 3.5, 6.0);
		ServerPlayer beside = player(ctx, 6.8, 1.5);
		Boss boss = monster(ctx, ModEnemies.CRYSTAL_COLOSSUS, 3.5, 1.5, false);
		boss.slam();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(front), "only marked so far"));
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(hurt(front), "the crystals break out in front");
			ctx.assertTrue(!hurt(beside), "but not beside it: " + beside.getHealth());
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theForgeMastersLavaBurns(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer front = player(ctx, 3.5, 6.0);
		Boss boss = monster(ctx, ModEnemies.EMBER_FORGE_MASTER, 3.5, 1.5, false);
		boss.slam();
		ctx.runAfterDelay(24, () -> {
			ctx.assertTrue(hurt(front) && front.isOnFire(), "hit and set alight");
			boss.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theMausoleumJudgmentFallsInFrontOfTheSeraph(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer front = player(ctx, 3.5, 6.0);
		ServerPlayer behind = player(ctx, 3.5, 0.5);
		Seraph seraph = monster(ctx, ModEnemies.CRYSTAL_SERAPH, 3.5, 3.0, false);
		seraph.judge(front.position());
		ctx.runAfterDelay(15, () -> ctx.assertTrue(!hurt(front), "only marked so far"));
		ctx.runAfterDelay(19, () -> {
			ctx.assertTrue(hurt(front), "judged");
			ctx.assertTrue(!hurt(behind), "not behind it: " + behind.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theSiegeBeastGoresAndStamps(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.3);
		SiegeBeast beast = monster(ctx, ModEnemies.EMBER_SIEGE_BEAST, 3.5, 2.0, false);
		beast.gore();
		ctx.runAfterDelay(14, () -> {
			ctx.assertTrue(hurt(player), "gored");
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
		});
		ctx.runAfterDelay(30, () -> {
			place(ctx, player, 3.5, 5.3);
			beast.setYRot(0.0f);
			beast.stomp();
		});
		ctx.runAfterDelay(46, () -> ctx.assertTrue(!hurt(player), "the foot is still up"));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(player) && player.isOnFire(), "lava from the floor");
			beast.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theCannonShellBurstsWhereItWasAimed(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer stays = player(ctx, 1.5, 7.0);
		ServerPlayer runs = player(ctx, 6.5, 7.0);
		SiegeBeast beast = monster(ctx, ModEnemies.EMBER_SIEGE_BEAST, 3.5, 1.5, false);
		beast.fire(stays.position());
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(!hurt(stays), "the shell is still flying");
			ctx.assertTrue(!ctx.getLevel().getEntitiesOfClass(EmberShell.class, beast.getBoundingBox().inflate(8.0)).isEmpty(), "a shell");
		});
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(stays), "burst at the marked spot");
			ctx.assertTrue(!hurt(runs), "five blocks away is safe: " + runs.getHealth());
			ctx.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, new BlockPos(1, 0, 7));
			beast.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void theOtherBossesCallSoldiersOfTheirOwn(GameTestHelper ctx) {
		floor(ctx);
		Boss colossus = monster(ctx, ModEnemies.CRYSTAL_COLOSSUS, 3.5, 2.0, false);
		colossus.call();
		var around = colossus.getBoundingBox().inflate(7.0);
		ctx.runAfterDelay(25, () -> {
			var called = ctx.getLevel().getEntitiesOfClass(DungeonMonster.class, around, m -> m != colossus);
			ctx.assertTrue(called.size() == 2 && called.stream().allMatch(m -> m.getType() == ModEnemies.CRYSTAL_SOLDIER), "crystal soldiers: " + called);
			called.forEach(DungeonMonster::discard);
			colossus.discard();
		});
		ctx.runAfterDelay(30, () -> {
			Boss forge = monster(ctx, ModEnemies.EMBER_FORGE_MASTER, 3.5, 2.0, false);
			forge.call();
			ctx.runAfterDelay(26, () -> {
				var called = ctx.getLevel().getEntitiesOfClass(DungeonMonster.class, around, m -> m != forge);
				ctx.assertTrue(called.size() == 2 && called.stream().allMatch(m -> m.getType() == ModEnemies.EMBER_SOLDIER), "ember soldiers: " + called);
				called.forEach(DungeonMonster::discard);
				forge.discard();
				ctx.succeed();
			});
		});
	}

	@GameTest
	public void theSoldierCutsOnlyAfterRaisingTheSword(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.7);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 2.5, false);
		soldier.startAction(Action.ATTACK, 14, 7);
		ctx.runAfterDelay(4, () -> ctx.assertTrue(!hurt(player) && soldier.busy(), "still winding up"));
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(hurt(player), "the blow fell");
			soldier.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void steppingBehindTheSoldierAvoidsTheCut(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.7);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 2.5, false);
		soldier.setTarget(player);
		soldier.startAction(Action.ATTACK, 14, 7);
		// it no longer turns shortly before the blow
		ctx.runAfterDelay(5, () -> place(ctx, player, 3.5, 1.3));
		ctx.runAfterDelay(12, () -> {
			ctx.assertTrue(!hurt(player), "missed: " + player.getHealth());
			soldier.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theSoldierAttacksByItself(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 1.5, true);
		soldier.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(hurt(player) && soldier.shownAction() == Action.ATTACK, "cut: " + player.getHealth());
			soldier.discard();
		});
	}

	@GameTest(maxTicks = 300)
	public void theArcherShootsFromAfar(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.5);
		var archer = monster(ctx, ModEnemies.RUIN_ARCHER, 3.5, 0.5, true);
		archer.setTarget(player);
		ctx.succeedWhen(() -> {
			ctx.assertTrue(archer.shownAction() == Action.SHOOT, "draws the bow");
			ctx.assertTrue(hurt(player) || !ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, archer.getBoundingBox().inflate(12.0),
					a -> a.getOwner() == archer).isEmpty(), "an arrow flies");
			archer.discard();
		});
	}

	@GameTest
	public void theGolemsSlamThrowsBack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		var golem = monster(ctx, ModEnemies.RUIN_GOLEM, 3.5, 2.0, false);
		golem.startAction(Action.ATTACK, 19, 11);
		ctx.runAfterDelay(8, () -> ctx.assertTrue(!hurt(player), "the arms are still up"));
		ctx.runAfterDelay(13, () -> {
			ctx.assertTrue(hurt(player), "slammed");
			ctx.assertTrue(player.getDeltaMovement().z > 0.1, "pushed away: " + player.getDeltaMovement());
			golem.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void theAcolyteRaisesTheStaffWhenItHeals(GameTestHelper ctx) {
		floor(ctx);
		var acolyte = monster(ctx, ModEnemies.RUIN_ACOLYTE, 3.5, 3.5, false);
		acolyte.swing(InteractionHand.MAIN_HAND); // what the dungeon does when it heals
		ctx.assertTrue(acolyte.shownAction() == Action.HEAL, "heal: " + acolyte.shownAction());
		acolyte.discard();
		ctx.succeed();
	}

	@GameTest(maxTicks = 60)
	public void theJudgmentFallsOnlyWhereItWasMarked(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer stays = player(ctx, 1.5, 6.0);
		ServerPlayer runs = player(ctx, 2.0, 6.5);
		Seraph seraph = monster(ctx, ModEnemies.RUIN_SERAPH, 3.5, 1.5, false);
		seraph.judge(stays.position());
		ctx.runAfterDelay(8, () -> place(ctx, runs, 7.0, 6.5));
		ctx.runAfterDelay(12, () -> ctx.assertTrue(!hurt(stays), "only marked so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(stays), "judged");
			ctx.assertTrue(!hurt(runs), "got out of the circle: " + runs.getHealth());
			seraph.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theKingsSlamMissesThoseInTheAir(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer standing = player(ctx, 2.0, 6.5);
		ServerPlayer jumping = player(ctx, 5.0, 6.5);
		Boss king = monster(ctx, ModEnemies.RUIN_KNIGHT_LORD, 3.5, 2.5, false);
		king.slam();
		ctx.runAfterDelay(18, () -> {
			ctx.assertTrue(!hurt(standing), "not yet");
			jumping.setOnGround(false);
		});
		ctx.runAfterDelay(22, () -> {
			ctx.assertTrue(hurt(standing), "the floor cracks under whoever stands");
			ctx.assertTrue(!hurt(jumping), "jumped over it: " + jumping.getHealth());
			king.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void theKingCallsSoldiersOfTheSameFight(GameTestHelper ctx) {
		floor(ctx);
		Boss king = monster(ctx, ModEnemies.RUIN_KNIGHT_LORD, 3.5, 3.5, false);
		king.addTag(DungeonFight.TAG);
		king.call();
		var around = king.getBoundingBox().inflate(6.0);
		ctx.runAfterDelay(40, () -> ctx.assertTrue(ctx.getLevel().getEntitiesOfClass(DungeonMonster.class, around, m -> m != king).isEmpty(),
				"not before the call is done"));
		ctx.runAfterDelay(50, () -> {
			var called = ctx.getLevel().getEntitiesOfClass(DungeonMonster.class, around, m -> m != king);
			ctx.assertTrue(called.size() == 2 && called.stream().allMatch(m -> m.getType() == ModEnemies.RUIN_SOLDIER
					&& m.entityTags().contains(DungeonFight.TAG) && EnemyRole.FRONT.isRoleOf(m)), "two soldiers of the fight: " + called);
			called.forEach(DungeonMonster::discard);
			king.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void companionsAreFoesToo(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 0.5, 0.5);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 1, 3, 4);
		var soldier = monster(ctx, ModEnemies.RUIN_SOLDIER, 3.5, 3.0, false);
		var friend = monster(ctx, ModEnemies.RUIN_SOLDIER, 4.0, 4.3, false);
		soldier.startAction(Action.ATTACK, 14, 7);
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(warrior.getHealth() < warrior.getMaxHealth(), "the companion is hit");
			ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "its own side is not");
			soldier.discard();
			friend.discard();
			ctx.succeed();
		});
	}
}
