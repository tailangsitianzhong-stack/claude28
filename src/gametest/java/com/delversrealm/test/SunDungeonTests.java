package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.WardedBoss;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.Infusion;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/** The sunlit key, what its dungeons give, and what only their masters do. Whole dungeons are played in client/ChasmClientTest. */
public class SunDungeonTests {
	private static ItemStack sunlitKey() {
		ItemStack key = new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY);
		while (Infusion.pour(key)) {
		}
		return key;
	}

	private static int keys(ServerPlayer player) {
		return player.getInventory().countItem(ModItems.FORGOTTEN_DUNGEON_KEY);
	}

	@GameTest
	public void fiveShardsMakeAKeySunlit(GameTestHelper ctx) {
		ItemStack key = new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY);
		for (int i = 1; i <= 5; i++) {
			ctx.assertTrue(Infusion.takesShards(key) && !InfusedKey.is(key) && Infusion.pour(key), "shard " + i);
			ctx.assertTrue(Infusion.power(key) == i, "holds " + Infusion.power(key));
		}
		ctx.assertTrue(InfusedKey.is(key) && !Infusion.pour(key) && key.getMaxStackSize() == 1, "sunlit, and one at a time");
		ctx.assertTrue(key.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers().isEmpty(), "it is no weapon");
		ctx.assertTrue(key.get(DataComponents.LORE).lines().size() == 4, "says what it is for and names the three");
		ctx.assertTrue(!InfusedKey.is(new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY)), "an ordinary one is not");
		ctx.succeed();
	}

	/** It learns of each dungeon once, only one key at a time does, and with the third it is gone. */
	@GameTest
	public void aSunlitKeyRemembersWhereItWas(GameTestHelper ctx) {
		ServerPlayer player = player(ctx, 3.5, 3.5);
		player.getInventory().setItem(3, new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY, 2));
		player.getInventory().setItem(4, sunlitKey());
		InfusedKey.conquer(player, DungeonTheme.TOMB);
		InfusedKey.conquer(player, DungeonTheme.TOMB);
		ctx.assertTrue(InfusedKey.conquered(player.getInventory().getItem(4)).equals(List.of("tomb")), "once: " + InfusedKey.conquered(player.getInventory().getItem(4)));
		player.getInventory().setItem(5, sunlitKey());
		InfusedKey.conquer(player, DungeonTheme.MIST);
		ctx.assertTrue(InfusedKey.conquered(player.getInventory().getItem(4)).size() == 2 && InfusedKey.conquered(player.getInventory().getItem(5)).isEmpty(), "one key only");
		InfusedKey.conquer(player, DungeonTheme.CLOCKTOWER);
		ctx.assertTrue(player.getInventory().getItem(4).isEmpty() && keys(player) == 3, "gone with the third, and nothing else");
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void theThreeTreasuresMakeTheKeyToTheAbyss(GameTestHelper ctx) {
		ItemStack seal = new ItemStack(ModItems.ROYAL_SEAL);
		CraftingInput laid = CraftingInput.of(3, 2, List.of(seal, new ItemStack(ModItems.SUN_CROWN), seal,
				new ItemStack(ModItems.SUN_CORE), new ItemStack(ModItems.FORGOTTEN_TABLET), new ItemStack(ModItems.SUN_DISC)));
		ItemStack made = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, laid, ctx.getLevel()).map(r -> r.value().assemble(laid)).orElse(ItemStack.EMPTY);
		ctx.assertTrue(made.is(ModItems.ABYSS_KEY), "made " + made);
		ctx.succeed();
	}

	private static WardedBoss master(GameTestHelper ctx, EntityType<? extends Boss> type, double x, double z, boolean ai) {
		WardedBoss boss = (WardedBoss) monster(ctx, type, x, z, ai);
		boss.infuse(Infusion.SUN);
		return boss;
	}

	/** The hands of light pass under whoever is in the air, and end where they say. */
	@GameTest(maxTicks = 200, environment = "delversrealm-test:sun")
	public void theDialOfTheRegentIsJumped(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer stands = player(ctx, 2.0, 6.5);
		ServerPlayer jumps = player(ctx, 5.0, 6.5);
		WardedBoss regent = master(ctx, ModEnemies.CLOCKWORK_REGENT, 3.5, 2.5, false);
		regent.infusedAttack();
		ctx.runAfterDelay(23, () -> ctx.assertTrue(!hurt(stands), "only shown so far"));
		for (int t = 1; t < 80; t++) {
			ctx.runAfterDelay(t, () -> {
				stands.setOnGround(true);
				jumps.setOnGround(false);
			});
		}
		ctx.runAfterDelay(80, () -> {
			ctx.assertTrue(hurt(stands) && !hurt(jumps), "over the hands or in them: " + stands.getHealth() + ", " + jumps.getHealth());
			regent.discard();
			stands.discard();
			jumps.discard();
			ctx.succeed();
		});
	}

	/** Both times it falls where somebody stood a moment before. */
	@GameTest(maxTicks = 200, environment = "delversrealm-test:sun_two")
	public void thePillarsOfThePharaohFallTwiceWhereOneStood(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		WardedBoss pharaoh = master(ctx, ModEnemies.TRIAL_PHARAOH, 3.5, 1.5, false);
		pharaoh.infusedAttack();
		ctx.runAfterDelay(30, () -> ctx.assertTrue(!hurt(player), "only marked so far"));
		ctx.runAfterDelay(33, () -> {
			ctx.assertTrue(hurt(player), "the first");
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			place(ctx, player, 3.5, 6.5);
		});
		ctx.runAfterDelay(46, () -> ctx.assertTrue(!hurt(player), "marked again"));
		ctx.runAfterDelay(50, () -> {
			ctx.assertTrue(hurt(player), "the second");
			pharaoh.discard();
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100, environment = "delversrealm-test:sun_three")
	public void besideTheSovereignTheFlareDoesNoHarm(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer near = player(ctx, 3.5, 3.8);
		ServerPlayer far = player(ctx, 3.5, 7.4);
		WardedBoss sovereign = master(ctx, ModEnemies.MIST_SOVEREIGN, 3.5, 1.0, false);
		sovereign.infusedAttack();
		ctx.runAfterDelay(28, () -> ctx.assertTrue(!hurt(far), "held back so far"));
		ctx.runAfterDelay(33, () -> {
			ctx.assertTrue(hurt(far) && far.hasEffect(MobEffects.BLINDNESS) && !hurt(near), "beside it or away from it: " + near.getHealth() + ", " + far.getHealth());
			sovereign.discard();
			near.discard();
			far.discard();
			ctx.succeed();
		});
	}

	/** Beside him his hands are hardly ever free; it has to come all the same, and never from one that is not sunlit. */
	@GameTest(maxTicks = 700, environment = "delversrealm-test:sun_four")
	public void onlyASunlitMasterCallsTheSun(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.0);
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
		WardedBoss boss = (WardedBoss) monster(ctx, ModEnemies.CLOCKWORK_REGENT, 3.5, 2.0, true);
		int[] seen = new int[2];
		ctx.onEachTick(() -> {
			if (ctx.getTick() > 620) {
				return;
			}
			place(ctx, player, 3.5, 5.0);
			player.setHealth(player.getMaxHealth());
			boss.setTarget(player);
			if (ctx.getTick() == 300) {
				boss.infuse(Infusion.SUN);
			}
			if (boss.busy() && boss.shownAction() == Action.DIAL) {
				seen[ctx.getTick() > 300 ? 1 : 0]++;
			}
		});
		ctx.runAtTickTime(621, () -> {
			boss.discard();
			player.discard();
			ctx.assertTrue(seen[0] == 0 && seen[1] > 0, "before " + seen[0] + ", after " + seen[1]);
			ctx.succeed();
		});
	}
}
