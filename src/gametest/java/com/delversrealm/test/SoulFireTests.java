package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SoulFire;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.WeaponSwings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

/** The soulfire staff: its balls of fire and its four techniques. */
public class SoulFireTests {
	private static final int HEAL = WeaponSwings.SKILL;
	private static final int EMPOWER = WeaponSwings.SECOND;
	private static final int RING = WeaponSwings.THIRD;
	private static final float DAMAGE = 9.0f;

	/** A player with the staff in a walled room, who looks along +z, and whose waits pass. */
	private static ServerPlayer wielder(GameTestHelper ctx, int z) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SOULFIRE_STAFF));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, z));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		for (int i = 0; i < 30; i++) {
			player.doTick();
		}
		ctx.onEachTick(player::doTick);
		return player;
	}

	/** One that does not burn, so that only what strikes it counts, and that stays where it is. */
	private static Mob husk(GameTestHelper ctx, int x, int z) {
		Mob husk = PerkTests.husk(ctx, x, z, 900);
		husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		husk.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 2000));
		return husk;
	}

	private static float lost(LivingEntity entity) {
		return entity.getMaxHealth() - entity.getHealth();
	}

	private static void about(GameTestHelper ctx, float value, float expected, String what) {
		ctx.assertTrue(Math.abs(value - expected) < 0.1f + expected * 0.02f, what + ": " + value + " instead of " + expected);
	}

	private static void pillar(GameTestHelper ctx, ServerPlayer player) {
		var used = player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		ctx.assertTrue(used.consumesAction() && Techniques.isBusy(player), "the use key starts it: " + used);
	}

	@GameTest(maxTicks = 60)
	public void theBallsFlyAndBurn(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		Mob first = husk(ctx, 3, 5);
		Mob second = husk(ctx, 3, 6);
		ctx.assertTrue(WeaponSwings.swing(player, 0, -1), "one");
		ctx.runAfterDelay(4, () -> ctx.assertTrue(lost(first) == 0.0f, "it is on its way"));
		ctx.runAfterDelay(12, () -> {
			about(ctx, lost(first), DAMAGE, "it strikes the first in its way");
			ctx.assertTrue(first.isOnFire() && lost(second) == 0.0f, "who burns, and nobody else is hurt");
			WeaponSwings.swing(player, 1, -1);
		});
		ctx.runAfterDelay(35, () -> {
			about(ctx, lost(first), 2 * DAMAGE, "the second ball");
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 2, "wears by one each: " + player.getMainHandItem().getDamageValue());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aBallBendsALittle(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		// 11 degrees beside the crosshair, where a straight one would pass
		Mob beside = husk(ctx, 4, 6);
		Mob aside = husk(ctx, 6, 3);
		player.setYRot(0.0f);
		WeaponSwings.swing(player, 0, -1);
		ctx.runAfterDelay(16, () -> {
			about(ctx, lost(beside), DAMAGE, "it finds the one beside the crosshair");
			ctx.assertTrue(lost(aside) == 0.0f, "not one far to the side");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void aBallEndsAtAWall(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		Mob hidden = husk(ctx, 3, 5);
		for (int x = 1; x < 7; x++) {
			for (int y = 1; y < 4; y++) {
				ctx.setBlock(x, y, 3, Blocks.STONE);
			}
		}
		WeaponSwings.swing(player, 0, hidden.getId());
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(lost(hidden) == 0.0f, "behind a wall: " + lost(hidden));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theBallsTakeWhatSwordsAreEnchantedWith(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		var sharpness = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
		ItemStack staff = player.getMainHandItem();
		ctx.assertTrue(sharpness.value().canEnchant(staff), "it can be enchanted with sharpness");
		staff.enchant(sharpness, 5);
		Mob enemy = husk(ctx, 3, 4);
		WeaponSwings.swing(player, 0, -1);
		ctx.runAfterDelay(14, () -> {
			about(ctx, lost(enemy), DAMAGE + 3.0f, "sharpness V adds 3");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 140)
	public void aPillarComesOutOfTheGroundAndBurnsOn(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		Mob aimed = husk(ctx, 3, 5);
		Mob beside = husk(ctx, 6, 5);
		pillar(ctx, player);
		ctx.runAfterDelay(SoulFire.PILLAR_ERUPTS - 1, () -> ctx.assertTrue(lost(aimed) == 0.0f, "only a mark on the ground"));
		ctx.runAfterDelay(SoulFire.PILLAR_ERUPTS + 3, () -> about(ctx, lost(aimed), SoulFire.PILLAR_FORCE * DAMAGE, "it comes out"));
		ctx.runAfterDelay(SoulFire.PILLAR_ERUPTS + SoulFire.PILLAR_BURNS + 5, () -> {
			about(ctx, lost(aimed), (SoulFire.PILLAR_FORCE + 6 * SoulFire.FLAME_FORCE) * DAMAGE, "and burns on");
			ctx.assertTrue(lost(beside) == 0.0f, "not beside it");
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1, "wears by one");
			ctx.assertTrue(!Technique.PILLAR.ready(player), "takes a rest");
		});
		ctx.runAfterDelay(Technique.PILLAR.cooldown + 3, () -> {
			ctx.assertTrue(Technique.PILLAR.ready(player), "ready again");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void thoseOfTheFortressOnlyFeelThePillarOnce(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 1);
		Mob soldier = ctx.spawn(ModEnemies.EMBER_SOLDIER, new BlockPos(3, 1, 5));
		soldier.setNoAi(true);
		soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
		soldier.setHealth(900.0f);
		pillar(ctx, player);
		float[] first = new float[1];
		ctx.runAfterDelay(SoulFire.PILLAR_ERUPTS + 3, () -> {
			first[0] = lost(soldier);
			ctx.assertTrue(first[0] > 1.0f, "the blow of it hurts: " + first[0]);
		});
		ctx.runAfterDelay(SoulFire.PILLAR_ERUPTS + 50, () -> {
			ctx.assertTrue(lost(soldier) <= first[0] && !soldier.isOnFire(), "its flames do not: " + lost(soldier));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80, environment = "delversrealm-test:apart")
	public void theRingHealsThoseOnThePlayersSide(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 2);
		CompanionEntity near = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 3, 4);
		CompanionEntity far = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 6, 6);
		CompanionEntity down = PerkTests.companion(ctx, player, CompanionJob.MINER, 1, 2, 3);
		Mob enemy = husk(ctx, 4, 3);
		enemy.setHealth(100.0f);
		player.getFoodData().setFoodLevel(10); // no healing by itself
		player.setHealth(5.0f);
		near.setHealth(3.0f);
		far.setHealth(3.0f);
		down.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().generic(), 1000.0f);
		ctx.assertTrue(down.isDowned(), "knocked out");
		ctx.assertTrue(Techniques.press(player, HEAL), "it starts");
		ctx.runAfterDelay(SoulFire.HEAL_BLOW - 1, () -> ctx.assertTrue(player.getHealth() == 5.0f, "not before the butt is on the ground"));
		ctx.runAfterDelay(SoulFire.HEAL_BLOW + 4, () -> {
			about(ctx, player.getHealth(), 5.0f + SoulFire.HEALS, "the player first");
			ctx.assertTrue(near.getHealth() == 3.0f, "the ring is not there yet");
		});
		ctx.runAfterDelay(SoulFire.HEAL_BLOW + 24, () -> {
			about(ctx, player.getHealth(), 5.0f + SoulFire.HEALS, "once only");
			about(ctx, near.getHealth(), 3.0f + Math.max(SoulFire.HEALS, near.getMaxHealth() * SoulFire.HEALS_PART), "the companion in the ring");
			ctx.assertTrue(far.getHealth() < 5.0f, "not the one out of it: " + far.getHealth());
			ctx.assertTrue(down.isDowned() && enemy.getHealth() == 100.0f, "neither who is knocked out nor enemies");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 300, environment = "delversrealm-test:apart")
	public void theFlameMakesThemStrongerForAWhile(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 2);
		CompanionEntity warrior = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 5, 5);
		Mob enemy = husk(ctx, 4, 4);
		double before = warrior.getAttributeValue(Attributes.ATTACK_DAMAGE);
		double enemys = enemy.getAttributeValue(Attributes.ATTACK_DAMAGE);
		ctx.assertTrue(Techniques.press(player, EMPOWER), "it starts");
		ctx.runAfterDelay(SoulFire.MIGHT_GIVEN + 2, () -> {
			about(ctx, (float) warrior.getAttributeValue(Attributes.ATTACK_DAMAGE), (float) (before * (1.0 + SoulFire.MIGHT)), "the companion");
			about(ctx, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE), (float) (DAMAGE * (1.0 + SoulFire.MIGHT)), "and the player");
			ctx.assertTrue(enemy.getAttributeValue(Attributes.ATTACK_DAMAGE) == enemys, "not the enemy");
		});
		ctx.runAfterDelay(SoulFire.MIGHT_GIVEN + SoulFire.MIGHT_LASTS - 4, () -> ctx.assertTrue(warrior.getAttributeValue(Attributes.ATTACK_DAMAGE) > before, "still"));
		ctx.runAfterDelay(SoulFire.MIGHT_GIVEN + SoulFire.MIGHT_LASTS + 4, () -> {
			ctx.assertTrue(warrior.getAttributeValue(Attributes.ATTACK_DAMAGE) == before && player.getAttributeValue(Attributes.ATTACK_DAMAGE) == DAMAGE, "over");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theRingOfFireSpreadsAllAround(GameTestHelper ctx) {
		ServerPlayer player = wielder(ctx, 3);
		Mob ahead = husk(ctx, 3, 5);
		Mob behind = husk(ctx, 3, 1);
		Mob far = husk(ctx, 6, 6);
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.WARRIOR, 1, 5, 3);
		ctx.assertTrue(Techniques.press(player, RING), "it starts");
		ctx.runAfterDelay(SoulFire.RING_BURSTS - 1, () -> ctx.assertTrue(lost(ahead) == 0.0f, "not while it is drawn"));
		ctx.runAfterDelay(SoulFire.RING_BURSTS + 4, () -> ctx.assertTrue(lost(ahead) > 0.0f && lost(far) == 0.0f, "it spreads: " + lost(ahead) + ", " + lost(far)));
		ctx.runAfterDelay(SoulFire.RING_BURSTS + 20, () -> {
			for (Mob mob : new Mob[] {ahead, behind, far}) {
				about(ctx, lost(mob), SoulFire.RING_FORCE * DAMAGE, "everybody once");
				ctx.assertTrue(mob.isOnFire(), "and they burn");
			}
			ctx.assertTrue(lost(friend) == 0.0f, "but no companion");
			ctx.succeed();
		});
	}
}
