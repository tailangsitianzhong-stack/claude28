package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonLayout.Room;
import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.HolyFires;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.LightEater;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.ShadeThrall;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The master of the palace and the fires that burn his shroud away, in a hall that is much too small for him. The real one is played in client/LightEaterClientTest. */
public class LightEaterTests {
	private static LightEater eater(GameTestHelper ctx, double x, double z) {
		return (LightEater) monster(ctx, ModEnemies.LIGHT_EATER, x, z, false);
	}

	private static void walls(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y <= 5; y++) {
				for (int[] at : new int[][] {{i, 0}, {i, 7}, {0, i}, {7, i}}) {
					ctx.setBlock(at[0], y, at[1], Blocks.STONE);
				}
			}
		}
	}

	/** Braziers in the corners, two blocks from the middle, and stands two blocks before each wall. */
	private static HolyFires fires(GameTestHelper ctx) {
		walls(ctx);
		Room room = new Room(0, -1, Direction.NORTH, BlockPos.ZERO, DungeonLayout.Type.FINAL, DungeonLayout.Shape.RECTANGLE, DungeonLayout.Feature.PILLARS, 3, 3, 6, 0);
		return new HolyFires(ctx.getLevel(), ctx.absolutePos(new BlockPos(3, 1, 3)), room, 2, 2);
	}

	private static float strike(GameTestHelper ctx, LightEater eater, ServerPlayer by, float damage) {
		float before = eater.getHealth();
		eater.invulnerableTime = 0;
		eater.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(by), damage);
		return before - eater.getHealth();
	}

	private static void touch(FirePlace place, ServerPlayer player) {
		place.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
	}

	private static void end(GameTestHelper ctx, HolyFires fires, LightEater eater) {
		if (eater != null) {
			eater.discard();
		}
		fires.end();
		ctx.getLevel().getEntitiesOfClass(ShadeThrall.class, fires.inside().inflate(1.0)).forEach(ShadeThrall::discard);
		ctx.succeed();
	}

	/** A flame is taken from a brazier, one at a time, and lights one stand; without one nothing burns. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void fireIsCarriedFromABrazierToAStand(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.5);
		FirePlace stand = fires.stands().get(0);
		ctx.assertTrue(fires.stands().size() == 4 && fires.braziers().size() == 4 && fires.lit().isEmpty(), "four and four, and no light yet");
		touch(stand, player);
		ctx.assertTrue(fires.lit().isEmpty(), "nothing to light it with");
		touch(fires.braziers().get(0), player);
		ctx.assertTrue(fires.flame(player) != null && fires.carriers().equals(List.of(player)), "a flame of their own");
		var flame = fires.flame(player);
		ctx.runAfterDelay(2, () -> {
			touch(fires.braziers().get(1), player);
			ctx.assertTrue(fires.flame(player) == flame, "not a second one");
			ctx.assertTrue(flame.getY() > player.getY() + player.getBbHeight(), "over their head");
		});
		ctx.runAfterDelay(10, () -> {
			touch(stand, player);
			ctx.assertTrue(stand.isLit() && fires.flame(player) == null, "it burns there now");
			ctx.assertTrue(ctx.getLevel().getBlockState(stand.blockPosition().above()).getLightEmission() == 15, "and lights the hall");
			ctx.assertTrue(fires.lights(stand.position().add(3.0, 0.0, 0.0)) && !fires.lights(stand.position().add(6.0, 0.0, 0.0)), "so far, and no further");
		});
		ctx.runAfterDelay(25, () -> {
			ctx.assertTrue(flame.isRemoved(), "the flame is no longer over their head");
			fires.douse(stand);
			ctx.assertTrue(!stand.isLit() && ctx.getLevel().getBlockState(stand.blockPosition().above()).isAir(), "dark again");
			end(ctx, fires, null);
			ctx.assertTrue(stand.isRemoved(), "nothing of it stays");
		});
	}

	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void aCarriedFlameDoesNotLast(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		fires.dim(5.0, 20);
		ServerPlayer player = player(ctx, 3.5, 3.5);
		touch(fires.braziers().get(0), player);
		ctx.runAfterDelay(15, () -> ctx.assertTrue(fires.flame(player) != null, "still there"));
		ctx.runAfterDelay(24, () -> {
			ctx.assertTrue(fires.flame(player) == null, "burnt down");
			end(ctx, fires, null);
		});
	}

	/** Nothing hurts him before his shroud has burnt in the light of a stand; and when he has put it on again, that light is out. */
	@GameTest(maxTicks = 320, environment = "delversrealm-test:apart")
	public void onlyTheLightMakesHimVulnerable(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = eater(ctx, 3.5, 3.5);
		eater.haunts(fires);
		ServerPlayer player = player(ctx, 1.5, 3.5);
		ctx.assertTrue(strike(ctx, eater, player, 20.0f) == 0.0f && !eater.canBeSeenAsEnemy(), "the shroud swallows it, and companions wait");
		fires.light(fires.stands().get(0));
		ctx.runAfterDelay(8, () -> ctx.assertTrue(!eater.isBurnt() && eater.scorched() > 0.4f && strike(ctx, eater, player, 20.0f) == 0.0f, "it only begins to burn: " + eater.scorched()));
		ctx.runAfterDelay(32, () -> {
			ctx.assertTrue(eater.isBurnt() && !eater.isShrouded() && eater.canBeSeenAsEnemy(), "burnt away");
			ctx.assertTrue(strike(ctx, eater, player, 20.0f) > 15.0f, "now it hurts");
		});
		ctx.runAfterDelay(100, () -> ctx.assertTrue(eater.isDoing(Action.EXPOSED) && !hurt(player), "he kneels and does nothing"));
		ctx.runAfterDelay(20 + 24 + LightEater.EXPOSED + 24 + 10, () -> {
			ctx.assertTrue(eater.isShrouded() && !eater.isBurnt() && fires.lit().isEmpty(), "shrouded, and the light is out");
			ctx.assertTrue(strike(ctx, eater, player, 20.0f) == 0.0f, "nothing hurts him again");
			end(ctx, fires, eater);
		});
	}

	/** Whom he hits loses the flame. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void hisClawsPutOutTheFlame(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = eater(ctx, 3.5, 2.2);
		eater.haunts(fires);
		ServerPlayer player = player(ctx, 3.5, 5.0);
		touch(fires.braziers().get(0), player);
		eater.sweep();
		ctx.runAfterDelay(10, () -> ctx.assertTrue(!hurt(player) && fires.flame(player) != null, "raised first"));
		ctx.runAfterDelay(17, () -> {
			ctx.assertTrue(hurt(player) && fires.flame(player) == null, "hit, and in the dark: " + player.getHealth());
			end(ctx, fires, eater);
		});
	}

	/** What he does by himself when a stand burns and nobody carries a flame. */
	@GameTest(maxTicks = 200, environment = "delversrealm-test:apart")
	public void hePutsOutAStandThatIsLeftAlone(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = (LightEater) monster(ctx, ModEnemies.LIGHT_EATER, 3.5, 3.5, true);
		eater.haunts(fires);
		fires.dim(0.5, 400); // so that it does not burn him
		FirePlace stand = fires.stands().get(0);
		ctx.runAfterDelay(1, () -> fires.light(stand));
		boolean[] reached = {false};
		ctx.onEachTick(() -> reached[0] |= eater.isDoing(Action.SNUFF));
		ctx.runAfterDelay(60, () -> ctx.assertTrue(stand.isLit(), "not at once"));
		ctx.runAfterDelay(170, () -> {
			ctx.assertTrue(!stand.isLit() && reached[0], "his palm closes on it");
			end(ctx, fires, eater);
		});
	}

	/** Two lines show where he goes; who stands beside them is not touched. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void heThrowsHimselfAlongAMarkedLane(GameTestHelper ctx) {
		walls(ctx);
		LightEater eater = eater(ctx, 2.2, 2.2);
		ServerPlayer before = player(ctx, 2.2, 6.4);
		ServerPlayer beside = player(ctx, 6.2, 5.0);
		double start = eater.getZ();
		eater.setTarget(before);
		eater.lunge();
		ctx.runAfterDelay(10, () -> ctx.assertTrue(!hurt(before) && Math.abs(eater.getZ() - start) < 0.1, "only the lane so far"));
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(hurt(before) && !hurt(beside), "who is in the lane: " + before.getHealth() + ", beside: " + beside.getHealth());
			ctx.assertTrue(eater.getZ() - start > 0.8, "he went " + (eater.getZ() - start));
			eater.discard();
			ctx.succeed();
		});
	}

	/** Who stands before him is drawn into the mouth in his belly; if they carry a flame it does him good. */
	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void hisBellySwallowsFlames(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = eater(ctx, 3.5, 2.2);
		eater.haunts(fires);
		eater.setHealth(eater.getMaxHealth() * 0.8f);
		float health = eater.getHealth();
		ServerPlayer player = player(ctx, 3.5, 5.6);
		ServerPlayer behind = player(ctx, 1.6, 1.4);
		touch(fires.braziers().get(0), player);
		eater.devour();
		ctx.runAfterDelay(26, () -> ctx.assertTrue(player.getDeltaMovement().z < -0.05 && !hurt(player), "drawn towards him: " + player.getDeltaMovement()));
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(behind.getDeltaMovement().horizontalDistance() < 0.05, "not who is behind him");
			place(ctx, player, 3.5, 4.4); // these players do not walk by themselves
		});
		ctx.runAfterDelay(44, () -> {
			ctx.assertTrue(hurt(player) && !hurt(behind) && fires.flame(player) == null, "bitten: " + player.getHealth());
			ctx.assertTrue(eater.getHealth() > health, "and he feels better: " + eater.getHealth());
			end(ctx, fires, eater);
		});
	}

	/** He goes through the floor; a ring shows where he comes out. */
	@GameTest(maxTicks = 100, environment = "delversrealm-test:apart")
	public void heSinksIntoTheFloorAndRisesElsewhere(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = eater(ctx, 2.2, 2.2);
		eater.haunts(fires);
		ServerPlayer player = player(ctx, 5.0, 5.0);
		Vec3 start = eater.position();
		eater.vanishTo(ctx.absoluteVec(new Vec3(4.8, 1.0, 4.8)), 0.0);
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(!eater.isPickable() && strike(ctx, eater, player, 20.0f) == 0.0f && !eater.canBeSeenAsEnemy(), "nowhere to be hit");
			ctx.assertTrue(!hurt(player), "and he does nothing yet");
		});
		ctx.runAfterDelay(66, () -> {
			ctx.assertTrue(eater.position().distanceTo(start) > 2.0 && eater.isPickable(), "somewhere else: " + eater.position().subtract(start));
			ctx.assertTrue(hurt(player), "who stood in the ring");
			end(ctx, fires, eater);
		});
	}

	/** At half his health every light goes out and shades come, which the light burns; no blow skips a phase. */
	@GameTest(maxTicks = 160, environment = "delversrealm-test:apart")
	public void atHalfItGetsDarkAndShadesCome(GameTestHelper ctx) {
		HolyFires fires = fires(ctx);
		LightEater eater = eater(ctx, 3.5, 3.5);
		eater.haunts(fires);
		ServerPlayer player = player(ctx, 1.5, 3.5);
		player.setInvulnerable(true);
		fires.light(fires.stands().get(0));
		touch(fires.braziers().get(0), player);
		eater.burn();
		ctx.runAfterDelay(10, () -> {
			strike(ctx, eater, player, 10000.0f);
			ctx.assertTrue(Math.abs(eater.getHealth() / eater.getMaxHealth() - 0.5f) < 0.01f, "not further than the end of the phase: " + eater.getHealth());
			eater.onDungeonPhase(2);
			ctx.assertTrue(fires.lit().isEmpty() && fires.flame(player) == null && eater.dark() == 2, "all is dark");
			ctx.assertTrue(eater.isDoing(Action.RECOVER) && fires.radius() < 5.0, "and he gets up");
			fires.dim(0.5, 400);
		});
		List<ShadeThrall>[] shades = new List[1];
		ctx.runAfterDelay(100, () -> {
			shades[0] = ctx.getLevel().getEntitiesOfClass(ShadeThrall.class, fires.inside());
			ctx.assertTrue(!shades[0].isEmpty() && shades[0].size() <= 2, "shades: " + shades[0].size());
			fires.dim(8.0, 400);
			fires.light(fires.stands().get(1));
		});
		ctx.runAfterDelay(145, () -> {
			ctx.assertTrue(shades[0].stream().noneMatch(ShadeThrall::isAlive), "burnt away in the light");
			end(ctx, fires, eater);
		});
	}

	/** Where there are no holy fires he can be beaten as he is. */
	@GameTest(maxTicks = 60, environment = "delversrealm-test:apart")
	public void awayFromHisHallHeCanBeHurt(GameTestHelper ctx) {
		walls(ctx);
		LightEater eater = eater(ctx, 3.5, 3.5);
		ServerPlayer player = player(ctx, 1.6, 3.5);
		ctx.assertTrue(strike(ctx, eater, player, 20.0f) > 15.0f && eater.canBeSeenAsEnemy(), "like any other");
		eater.discard();
		ctx.succeed();
	}
}
