package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.companion;
import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.EquipmentTests.hold;
import static com.delversrealm.test.EquipmentTests.owner;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.companion.CompanionCommand;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionContracts;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.companion.ModEntities;
import java.util.Arrays;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Companions are knocked out instead of dying, and can be revived for a while. */
public class KnockOutTests {
	private static Mob zombie(GameTestHelper ctx) {
		Mob zombie = EntityType.ZOMBIE.create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
		BlockPos abs = ctx.absolutePos(new BlockPos(5, 1, 5));
		zombie.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
		zombie.setNoAi(true);
		zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no sunburn
		ctx.getLevel().addFreshEntity(zombie);
		return zombie;
	}

	/** A blow no companion survives, from a monster. */
	private static void strike(GameTestHelper ctx, CompanionEntity c, Mob by) {
		c.invulnerableTime = 0;
		c.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(by), 1000.0f);
	}

	@GameTest
	public void aFatalBlowOnlyKnocksOut(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		Mob zombie = zombie(ctx);
		c.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		c.addEffect(new MobEffectInstance(MobEffects.WITHER, 200));
		strike(ctx, c, zombie);
		ctx.assertTrue(c.isAlive() && c.isDowned() && c.getHealth() == 1.0f, "knocked out, not dead: " + c.getHealth());
		ctx.assertTrue(c.downedSeconds() == CompanionEntity.DOWNED_TICKS / 20, "five minutes to revive");
		ctx.assertTrue(c.hasGlowingTag() && c.getBbHeight() < 0.6f, "outlined and lying");
		ctx.assertTrue(c.getActiveEffects().isEmpty() && !c.addEffect(new MobEffectInstance(MobEffects.WITHER, 200)), "nothing lingers");
		ctx.assertTrue(!zombie.canAttack(c), "monsters leave her alone");
		strike(ctx, c, zombie);
		c.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().lava(), 1000.0f);
		ctx.assertTrue(c.isAlive() && c.getHealth() == 1.0f, "nothing hurts her now");
		c.heal(20.0f);
		ctx.assertTrue(c.getHealth() == 1.0f, "healing does not wake her");
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "she keeps what she wears");
		player.discard();
		zombie.discard();
		c.discard();
		ctx.succeed();
	}

	@GameTest
	public void theFeatherRevivesAndAnyoneMayUseIt(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		ServerPlayer friend = owner(ctx);
		Mob zombie = zombie(ctx);
		strike(ctx, c, zombie);

		hold(player, Items.COOKED_BEEF);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.isDowned() && player.getMainHandItem().getCount() == 1, "food does not help");
		hold(friend, CompanionItems.EMPTY_CONTRACT);
		c.mobInteract(friend, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.isDowned(), "a contract does not help");

		friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CompanionItems.REVIVAL_FEATHER, 2));
		c.mobInteract(friend, InteractionHand.MAIN_HAND);
		ctx.assertTrue(!c.isDowned() && c.getHealth() == c.getMaxHealth() * CompanionEntity.REVIVE_HEALTH, "back with half her health: " + c.getHealth());
		ctx.assertTrue(friend.getMainHandItem().getCount() == 1 && !c.hasGlowingTag() && c.getBbHeight() > 1.0f, "one feather used, standing again");
		c.mobInteract(friend, InteractionHand.MAIN_HAND);
		ctx.assertTrue(friend.getMainHandItem().getCount() == 1, "no feather is wasted on her once she stands");
		strike(ctx, c, zombie);
		ctx.assertTrue(!c.isDowned(), "a moment to get away");
		player.discard();
		friend.discard();
		zombie.discard();
		c.discard();
		ctx.succeed();
	}

	@GameTest(maxTicks = 40)
	public void waitingTooLongLosesHer(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		Mob zombie = zombie(ctx);
		c.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		c.getBackpack().addItem(new ItemStack(Items.GOLD_INGOT, 7));
		strike(ctx, c, zombie);
		c.setDownedTicks(3);
		zombie.discard();
		ctx.runAfterDelay(10, () -> {
			ctx.assertTrue(!c.isAlive(), "gone");
			int helmets = 0, gold = 0;
			for (ItemEntity item : ctx.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(6))) {
				helmets += item.getItem().is(Items.DIAMOND_HELMET) ? 1 : 0;
				gold += item.getItem().is(Items.GOLD_INGOT) ? item.getItem().getCount() : 0;
			}
			ctx.assertTrue(helmets == 1 && gold == 7, "her things are left: helmet=" + helmets + " gold=" + gold);
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void timeStandsStillWhileTheOwnerIsAway(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		Mob zombie = zombie(ctx);
		strike(ctx, c, zombie);
		zombie.discard();
		c.setDownedTicks(5);
		ctx.getLevel().getServer().getPlayerList().remove(player);
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(c.isAlive() && c.isDowned(), "still waiting");
			c.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void theVoidAndKillStillEnd(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		c.kill(ctx.getLevel());
		ctx.assertTrue(!c.isAlive(), "/kill");
		CompanionEntity wild = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 3));
		wild.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
		ctx.getLevel().addFreshEntity(wild);
		Mob zombie = zombie(ctx);
		strike(ctx, wild, zombie);
		ctx.assertTrue(!wild.isAlive(), "without an owner there is nobody to revive her");
		player.discard();
		zombie.discard();
		ctx.succeed();
	}

	@GameTest
	public void staysKnockedOutThroughSavingAndTakesNoOrders(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player);
		Mob zombie = zombie(ctx);
		strike(ctx, c, zombie);
		zombie.discard();
		c.setDownedTicks(1234);

		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompanionEntity copy = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), out.buildResult()));
		ctx.assertTrue(copy.isDowned() && copy.downedSeconds() == 62 && copy.getBbHeight() < 0.6f, "still knocked out after loading: " + copy.downedSeconds());

		hold(player, CompanionItems.EMPTY_CONTRACT);
		ctx.assertTrue(!CompanionContracts.seal(player, c, player.getMainHandItem()) && c.isAlive(), "cannot be sealed away");
		CompanionMode mode = c.getMode();
		CompanionCommands.execute(player, CompanionCommand.STAY, c.getId());
		ctx.assertTrue(c.getMode() == mode, "takes no orders");
		CompanionCommands.execute(player, CompanionCommand.RECALL, c.getId());
		ctx.assertTrue(c.distanceTo(player) < 0.1f && c.isDowned(), "but can be carried over");
		player.discard();
		c.discard();
		ctx.succeed();
	}

	@GameTest
	public void theFeatherIsCrafted(GameTestHelper ctx) {
		var g = Items.GOLD_INGOT;
		var input = CraftingInput.of(3, 3, Arrays.stream(new net.minecraft.world.item.Item[] {
				Items.AIR, g, Items.AIR, g, Items.FEATHER, g, Items.AIR, g, Items.AIR}).map(ItemStack::new).toList());
		ItemStack result = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
		ctx.assertTrue(result.is(CompanionItems.REVIVAL_FEATHER), "four gold and a feather: " + result);
		ctx.succeed();
	}
}
