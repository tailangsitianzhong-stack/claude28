package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.MistBow;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.Technique;
import com.delversrealm.item.Techniques;
import com.delversrealm.item.WeaponSwings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

/** The mist longbow: drawn and shot, its swipes, and its three techniques. */
public class MistBowTests {
	private static final int RAIN = WeaponSwings.SKILL;
	private static final int BACKSTEP = WeaponSwings.SECOND;
	private static final int MIST = WeaponSwings.THIRD;
	private static final float DAMAGE = 7.0f;

	/** A player with the bow in a walled room, who looks along +z from near one end of it, and whose waits pass. */
	private static ServerPlayer archer(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MIST_LONGBOW));
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 5.0f);
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
		ctx.onEachTick(player::doTick);
		return player;
	}

	private static Mob husk(GameTestHelper ctx, int x, int z) {
		Mob husk = PerkTests.husk(ctx, x, z, 500);
		husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		return husk;
	}

	private static float lost(Mob mob) {
		return mob.getMaxHealth() - mob.getHealth();
	}

	private static void about(GameTestHelper ctx, float value, float expected, String what) {
		ctx.assertTrue(Math.abs(value - expected) < 0.1f + expected * 0.02f, what + ": " + value + " instead of " + expected);
	}

	private static void draw(GameTestHelper ctx, ServerPlayer player) {
		var used = player.gameMode.useItem(player, ctx.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
		ctx.assertTrue(used.consumesAction() && player.isUsingItem(), "drawn: " + used);
	}

	private static Holder<Enchantment> enchantment(GameTestHelper ctx, ResourceKey<Enchantment> key) {
		return ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	@GameTest(maxTicks = 100)
	public void theLongerItIsDrawnTheHarderItHits(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob enemy = husk(ctx, 3, 5);
		ctx.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) == DAMAGE, "attack " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		ctx.assertTrue(MistBow.power(MistBow.NOCKED) == 0.0f && MistBow.power(MistBow.FULL) == 1.0f && MistBow.power(11) == 0.5f, "from nothing to all of it");
		draw(ctx, player);
		ctx.runAfterDelay(2, () -> {
			player.releaseUsingItem();
			ctx.assertTrue(!player.isUsingItem(), "let go before the arrow is there");
		});
		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(lost(enemy) == 0.0f && player.getMainHandItem().getDamageValue() == 0, "nothing happens");
			draw(ctx, player); // and there is nothing to wait for
		});
		ctx.runAfterDelay(5 + MistBow.NOCKED + 1, () -> player.releaseUsingItem());
		ctx.runAfterDelay(15, () -> {
			ctx.assertTrue(lost(enemy) > DAMAGE * MistBow.FORCE - 0.1f && lost(enemy) < DAMAGE * 0.85f, "a weak one: " + lost(enemy));
			ctx.assertTrue(player.getMainHandItem().getDamageValue() == 1, "wears by one for each shot");
			ctx.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "takes a moment to be drawn again");
			enemy.setHealth(enemy.getMaxHealth());
		});
		ctx.runAfterDelay(30, () -> draw(ctx, player));
		ctx.runAfterDelay(30 + MistBow.FULL + 4, () -> player.releaseUsingItem());
		ctx.runAfterDelay(30 + MistBow.FULL + 9, () -> {
			about(ctx, lost(enemy), DAMAGE * MistBow.FULL_FORCE, "all of it, and no arrow in the bag");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void anArrowStopsAtTheFirstInItsWay(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob near = husk(ctx, 3, 3);
		Mob far = husk(ctx, 3, 5);
		draw(ctx, player);
		ctx.runAfterDelay(MistBow.FULL + 1, () -> player.releaseUsingItem());
		ctx.runAfterDelay(MistBow.FULL + 6, () -> {
			ctx.assertTrue(lost(near) > 0.0f && lost(far) == 0.0f, "only the first: " + lost(near) + ", " + lost(far));
			near.discard();
			for (int y = 1; y < 4; y++) {
				ctx.setBlock(3, y, 4, Blocks.STONE);
			}
		});
		ctx.runAfterDelay(MistBow.FULL + 14, () -> draw(ctx, player));
		ctx.runAfterDelay(2 * MistBow.FULL + 16, () -> player.releaseUsingItem());
		ctx.runAfterDelay(2 * MistBow.FULL + 22, () -> {
			ctx.assertTrue(lost(far) == 0.0f, "nor through a wall: " + lost(far));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void swipesKeepEnemiesOff(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob front = husk(ctx, 3, 3);
		ctx.assertTrue(WeaponSwings.swing(player, 0, front.getId()), "one way");
		ctx.runAfterDelay(WeaponSwings.Style.BOW.pace, () -> ctx.assertTrue(WeaponSwings.swing(player, 1, front.getId()), "and the other"));
		ctx.runAfterDelay(2 * WeaponSwings.Style.BOW.pace, () -> {
			about(ctx, lost(front), 2 * 0.7f * DAMAGE, "with less than its attack");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 330)
	public void arrowsRainWhereThePlayerLooks(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob aimed = husk(ctx, 3, 5);
		Mob beside = husk(ctx, 5, 5);
		ctx.assertTrue(Techniques.press(player, RAIN), "starts");
		ctx.assertTrue(!Techniques.press(player, MIST) && !WeaponSwings.swing(player, 0, -1), "one thing at a time");
		ctx.runAfterDelay(MistBow.RAIN_SHOT + 3, () -> ctx.assertTrue(lost(aimed) == 0.0f, "the arrow has only just gone up"));
		ctx.runAfterDelay(MistBow.RAIN_SHOT + 6 + MistBow.RAIN_LASTS, () -> {
			about(ctx, lost(aimed), 7 * 0.45f * DAMAGE, "seven times");
			about(ctx, lost(beside), lost(aimed), "all around");
			ctx.assertTrue(player.getHealth() == player.getMaxHealth(), "not the player");
			ctx.assertTrue(!Techniques.press(player, RAIN) && Techniques.press(player, BACKSTEP), "each has a wait of its own");
		});
		ctx.runAfterDelay(Technique.ARROW_RAIN.cooldown + 3, () -> {
			ctx.assertTrue(Technique.ARROW_RAIN.ready(player), "twelve seconds");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void aShotInTheMiddleOfTheLeap(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob enemy = husk(ctx, 3, 4);
		ctx.assertTrue(Techniques.press(player, BACKSTEP), "starts");
		ctx.runAfterDelay(MistBow.LEAP_SHOT - 2, () -> ctx.assertTrue(lost(enemy) == 0.0f, "not yet"));
		ctx.runAfterDelay(MistBow.BACKSTEP_TICKS + 2, () -> {
			about(ctx, lost(enemy), DAMAGE * MistBow.BACKSTEP_FORCE, "a strong one");
			ctx.assertTrue(!Techniques.isBusy(player) && !Technique.BACKSTEP.ready(player), "over, and not again right away");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 260)
	public void theMistSlowsEverybodyInIt(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		Mob enemy = husk(ctx, 3, 5);
		Mob other = husk(ctx, 5, 4);
		for (Mob mob : new Mob[] {enemy, other}) {
			mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0); // or they would count as big
		}
		Mob big = ctx.spawn(ModEnemies.RUIN_COLOSSUS, new BlockPos(2, 1, 5));
		big.setNoAi(true);
		ctx.assertTrue(Techniques.press(player, MIST), "starts");
		ctx.runAfterDelay(MistBow.MIST_SHOT + 10, () -> {
			for (Mob mob : new Mob[] {enemy, other}) {
				ctx.assertTrue(mob.hasEffect(MobEffects.SLOWNESS) && mob.getEffect(MobEffects.SLOWNESS).getAmplifier() == 3, "hardly gets on");
			}
			ctx.assertTrue(big.hasEffect(MobEffects.SLOWNESS) && big.getEffect(MobEffects.SLOWNESS).getAmplifier() == 1, "big ones do a little better");
			ctx.assertTrue(!player.hasEffect(MobEffects.SLOWNESS), "not the player");
			ctx.assertTrue(lost(other) == 0.0f, "it does not hurt");
		});
		ctx.runAfterDelay(MistBow.MIST_SHOT + 125, () -> ctx.assertTrue(enemy.hasEffect(MobEffects.SLOWNESS), "for more than six seconds"));
		ctx.runAfterDelay(MistBow.MIST_SHOT + MistBow.MIST_LASTS + 12, () -> {
			ctx.assertTrue(!enemy.hasEffect(MobEffects.SLOWNESS), "then it is gone");
			big.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void takesTheEnchantmentsOfBows(GameTestHelper ctx) {
		ServerPlayer player = archer(ctx);
		ItemStack bow = player.getMainHandItem();
		for (ResourceKey<Enchantment> key : java.util.List.of(Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.UNBREAKING, Enchantments.MENDING)) {
			ctx.assertTrue(bow.canBeEnchantedWith(enchantment(ctx, key), EnchantingContext.ACCEPTABLE), "takes " + key);
		}
		ctx.assertTrue(!bow.canBeEnchantedWith(enchantment(ctx, Enchantments.INFINITY), EnchantingContext.ACCEPTABLE), "Infinity would be wasted");
		ctx.assertTrue(new ItemStack(net.minecraft.world.item.Items.BOW).canBeEnchantedWith(enchantment(ctx, Enchantments.INFINITY), EnchantingContext.ACCEPTABLE), "other bows still take it");
		bow.enchant(enchantment(ctx, Enchantments.POWER), 5);
		bow.enchant(enchantment(ctx, Enchantments.FLAME), 1);
		Mob enemy = husk(ctx, 3, 5);
		draw(ctx, player);
		ctx.runAfterDelay(MistBow.FULL + 3, () -> player.releaseUsingItem());
		ctx.runAfterDelay(MistBow.FULL + 8, () -> {
			ctx.assertTrue(enemy.isOnFire(), "burns");
			float expected = DAMAGE * MistBow.FULL_FORCE * 1.48f;
			ctx.assertTrue(lost(enemy) > expected - 0.1f && lost(enemy) < expected + 1.5f, "half as much again: " + lost(enemy) + " instead of " + expected);
			ctx.succeed();
		});
	}
}
