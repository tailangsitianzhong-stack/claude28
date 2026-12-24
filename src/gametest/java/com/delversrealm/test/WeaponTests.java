package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionGear;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.RealmWeapons;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;

/** The three weapons made from the ores of the dimensions. */
public class WeaponTests {
	/** A survival player in the middle of the floor who holds that weapon and has wound up for a full blow. */
	private static ServerPlayer fighter(GameTestHelper ctx, Item weapon) {
		floor(ctx);
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon));
		BlockPos abs = ctx.absolutePos(new BlockPos(4, 1, 4));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		windUp(player);
		return player;
	}

	private static void windUp(ServerPlayer player) {
		for (int i = 0; i < 25; i++) {
			player.doTick();
		}
	}

	private static void strike(ServerPlayer player, LivingEntity target) {
		windUp(player);
		target.invulnerableTime = 0;
		player.attack(target);
	}

	private static ItemStack craft(GameTestHelper ctx, Item... items) {
		CraftingInput input = CraftingInput.of(3, 3, Arrays.stream(items).map(i -> i == null ? ItemStack.EMPTY : new ItemStack(i)).toList());
		return ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
	}

	private static boolean takes(GameTestHelper ctx, Item item, ResourceKey<Enchantment> enchantment) {
		return ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment).value().canEnchant(new ItemStack(item));
	}

	@GameTest
	public void recipesAndEnchantments(GameTestHelper ctx) {
		// weapon, its ore, then the three parts it is put together from
		Item[][] weapons = {{ModItems.THUNDER_SWORD, ModItems.THUNDER_CRYSTAL, ModItems.THUNDER_BLADE, ModItems.THUNDER_GUARD, ModItems.THUNDER_HILT},
				{ModItems.SUN_GREATSWORD, ModItems.SUN_IRON, ModItems.SUN_BLADE, ModItems.SUN_GUARD, ModItems.SUN_HILT},
				{ModItems.UMBRAL_SCYTHE, ModItems.UMBRAL_CRYSTAL, ModItems.UMBRAL_BLADE, ModItems.UMBRAL_JOINT, ModItems.UMBRAL_SHAFT},
				{ModItems.VERDANT_WHIP, ModItems.MOSSY_SHARD, ModItems.VERDANT_LASH, ModItems.VERDANT_CROWN, ModItems.VERDANT_GRIP},
				{ModItems.PRISM_HAMMER, ModItems.MAUSOLEUM_SHARD, ModItems.PRISM_HEAD, ModItems.PRISM_BAND, ModItems.PRISM_HANDLE},
				{ModItems.SAND_KING_TWINBLADES, ModItems.TOMB_STEEL, ModItems.SAND_BLADES, ModItems.SAND_GUARDS, ModItems.SAND_HILTS},
				{ModItems.MIST_LONGBOW, ModItems.MIST_THREAD, ModItems.MIST_STRING, ModItems.MIST_PEARL, ModItems.MIST_LIMBS},
				{ModItems.WITHERED_KING_AXE, ModItems.ASH_EMBER, ModItems.KING_AXE_HEAD, ModItems.KING_AXE_VORTEX, ModItems.KING_AXE_HAFT},
				{ModItems.SOULFIRE_STAFF, ModItems.SOUL_IRON, ModItems.SOULFIRE_CLAWS, ModItems.SOULFIRE_ORB, ModItems.SOULFIRE_HAFT}};
		for (Item[] w : weapons) {
			Item m = w[1];
			ctx.assertTrue(craft(ctx, null, w[2], null, null, w[3], null, null, w[4], null).is(w[0]), "recipe of " + w[0]);
			ctx.assertTrue(craft(ctx, m, m, m, m, ModItems.RUIN_SIGIL, m, null, Items.STICK, null).isEmpty(), "the old recipe is gone");
			boolean bow = w[0] == ModItems.MIST_LONGBOW;
			ctx.assertTrue(takes(ctx, w[0], bow ? Enchantments.POWER : Enchantments.SHARPNESS) && takes(ctx, w[0], Enchantments.UNBREAKING) && takes(ctx, w[0], bow ? Enchantments.FLAME : Enchantments.LOOTING)
					&& takes(ctx, w[0], Enchantments.MENDING), "enchantments of " + w[0]);
			ctx.assertTrue(new ItemStack(w[0]).isValidRepairItem(new ItemStack(m)), "repaired with its material");
			ctx.assertTrue(CompanionGear.isWeaponOrTool(new ItemStack(w[0])), "companions keep their own weapons");
		}
		ctx.assertTrue(takes(ctx, ModItems.THUNDER_SWORD, Enchantments.SWEEPING_EDGE) && !takes(ctx, ModItems.SUN_GREATSWORD, Enchantments.SWEEPING_EDGE), "only swords sweep");
		ctx.succeed();
	}

	@GameTest
	public void attackValues(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		values(ctx, player, 7.0, 1.8);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SUN_GREATSWORD));
		windUp(player);
		values(ctx, player, 10.0, 1.1);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.UMBRAL_SCYTHE));
		windUp(player);
		values(ctx, player, 9.0, 1.6);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SAND_KING_TWINBLADES));
		windUp(player);
		values(ctx, player, 6.0, 2.9);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MIST_LONGBOW));
		windUp(player);
		values(ctx, player, 7.0, 2.2);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WITHERED_KING_AXE));
		windUp(player);
		values(ctx, player, 18.0, 0.8);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SOULFIRE_STAFF));
		windUp(player);
		values(ctx, player, 9.0, 1.5);
		ctx.succeed();
	}

	private static void values(GameTestHelper ctx, ServerPlayer player, double damage, double speed) {
		double d = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		double s = player.getAttributeValue(Attributes.ATTACK_SPEED);
		ctx.assertTrue(Math.abs(d - damage) < 0.01 && Math.abs(s - speed) < 0.01, player.getMainHandItem() + ": attack " + d + ", speed " + s);
	}

	@GameTest
	public void lightningOnEveryFourthHit(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		Mob target = PerkTests.husk(ctx, 4, 6, 200);
		List<Mob> others = List.of(PerkTests.husk(ctx, 1, 6, 50), PerkTests.husk(ctx, 7, 6, 50), PerkTests.husk(ctx, 1, 5, 50), PerkTests.husk(ctx, 0, 3, 50));
		CompanionEntity friend = PerkTests.companion(ctx, player, CompanionJob.PRIEST, 1, 5, 7);
		for (int round = 1; round <= 2; round++) {
			others.forEach(m -> m.invulnerableTime = 0);
			for (int hit = 1; hit <= RealmWeapons.THUNDER_HITS; hit++) {
				strike(player, target);
				long struck = others.stream().filter(m -> m.getHealth() < 50).count();
				ctx.assertTrue(struck == (round == 1 && hit < RealmWeapons.THUNDER_HITS ? 0 : RealmWeapons.THUNDER_TARGETS),
						"round " + round + " hit " + hit + ": " + struck + " struck, target at " + target.getHealth());
			}
			for (int i = 0; i < 3; i++) {
				float lost = 50 - others.get(i).getHealth();
				ctx.assertTrue(lost > (round - 1) * 4.0f && lost <= round * RealmWeapons.THUNDER_DAMAGE, "lost in round " + round + ": " + lost);
			}
		}
		ctx.assertTrue(others.get(3).getHealth() == 50, "the farthest is spared");
		ctx.assertTrue(friend.getHealth() == friend.getMaxHealth(), "the companion is spared");
		ctx.succeed();
	}

	@GameTest
	public void lightningWaitsForSomebodyToJumpTo(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		for (int i = 0; i < 8; i++) { // keeps the monsters of neighbouring tests out of sight
			for (int y = 1; y < 6; y++) {
				for (int[] p : new int[][] {{0, i}, {7, i}, {i, 0}, {i, 7}}) {
					ctx.setBlock(p[0], y, p[1], Blocks.STONE);
				}
			}
		}
		Mob target = PerkTests.husk(ctx, 4, 6, 200);
		for (int hit = 0; hit < 6; hit++) {
			strike(player, target);
		}
		Mob late = PerkTests.husk(ctx, 1, 6, 50);
		strike(player, target);
		ctx.assertTrue(late.getHealth() < 50, "still charged when another one comes");
		ctx.succeed();
	}

	@GameTest
	public void weakBlowsDoNotCount(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.THUNDER_SWORD);
		Mob target = PerkTests.husk(ctx, 4, 6, 200);
		Mob beside = PerkTests.husk(ctx, 6, 5, 50);
		for (int hit = 1; hit < RealmWeapons.THUNDER_HITS; hit++) {
			strike(player, target);
		}
		target.invulnerableTime = 0;
		player.attack(target); // without winding up
		ctx.assertTrue(beside.getHealth() == 50, "a hasty blow does not count");
		strike(player, target);
		ctx.assertTrue(beside.getHealth() < 50, "a full one does");
		ctx.succeed();
	}

	@GameTest
	public void scytheHealsForKills(GameTestHelper ctx) {
		ServerPlayer player = fighter(ctx, ModItems.UMBRAL_SCYTHE);
		player.getFoodData().setFoodLevel(10); // no natural healing
		player.setHealth(10.0f);
		Mob tough = PerkTests.husk(ctx, 4, 6, 200);
		strike(player, tough);
		ctx.assertTrue(player.getHealth() == 10.0f, "nothing for a hit: " + player.getHealth());
		tough.discard();
		Mob weak = PerkTests.husk(ctx, 4, 6, 5);
		strike(player, weak);
		ctx.assertTrue(!weak.isAlive() && player.getHealth() == 10.0f + RealmWeapons.REAP_HEALING, "for a kill: " + player.getHealth());
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(4, 1, 6));
		cow.setHealth(1.0f);
		strike(player, cow);
		ctx.assertTrue(!cow.isAlive() && player.getHealth() == 10.0f + 2 * RealmWeapons.REAP_HEALING, "whoever it was: " + player.getHealth());
		ctx.succeed();
	}

	@GameTest
	public void blocksBreakInCreativeMode(GameTestHelper ctx) {
		for (Item weapon : List.of(ModItems.THUNDER_SWORD, ModItems.SUN_GREATSWORD, ModItems.UMBRAL_SCYTHE, ModItems.POSEIDON_TRIDENT, ModItems.VERDANT_WHIP, ModItems.PRISM_HAMMER, ModItems.SAND_KING_TWINBLADES, ModItems.MIST_LONGBOW, ModItems.WITHERED_KING_AXE, ModItems.SOULFIRE_STAFF)) {
			ServerPlayer player = fighter(ctx, weapon);
			player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			ctx.setBlock(4, 2, 6, Blocks.STONE);
			ctx.assertTrue(player.gameMode.destroyBlock(ctx.absolutePos(new BlockPos(4, 2, 6))) && ctx.getBlockState(new BlockPos(4, 2, 6)).isAir(), weapon + " breaks stone");
		}
		ctx.succeed();
	}

	@GameTest
	public void theOtherHandIsBusyWithHeavyWeapons(GameTestHelper ctx) {
		for (Item weapon : List.of(ModItems.THUNDER_SWORD, ModItems.SUN_GREATSWORD, ModItems.UMBRAL_SCYTHE, ModItems.POSEIDON_TRIDENT, ModItems.VERDANT_WHIP, ModItems.PRISM_HAMMER, ModItems.SAND_KING_TWINBLADES, ModItems.MIST_LONGBOW, ModItems.WITHERED_KING_AXE, ModItems.SOULFIRE_STAFF)) {
			ServerPlayer player = fighter(ctx, weapon);
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
			player.gameMode.useItem(player, ctx.getLevel(), player.getOffhandItem(), InteractionHand.OFF_HAND);
			ctx.assertTrue(player.isUsingItem() == (weapon == ModItems.THUNDER_SWORD || weapon == ModItems.VERDANT_WHIP), weapon + " with a shield: " + player.isUsingItem());
		}
		ctx.succeed();
	}
}
