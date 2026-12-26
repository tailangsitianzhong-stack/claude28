package com.delversrealm.test;

import com.delversrealm.companion.CompanionItems;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

import java.util.List;

public class ContractTests {
	private static final BlockPos GROUND = new BlockPos(4, 0, 4);

	private static void floor(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	private static ServerPlayer player(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player;
	}

	/** Uses the stack in the player's main hand on the ground block. */
	private static void useOnGround(GameTestHelper ctx, ServerPlayer player, ItemStack stack) {
		nextSlot(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ctx.absolutePos(GROUND)), Direction.UP, ctx.absolutePos(GROUND), false);
		stack.useOn(new UseOnContext(ctx.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
	}

	/** Moves to a fresh hotbar slot so that items handed back by earlier steps are not overwritten. */
	private static void nextSlot(ServerPlayer player) {
		player.getInventory().setSelectedSlot((player.getInventory().getSelectedSlot() + 1) % 9);
	}

	private static List<CompanionEntity> companions(GameTestHelper ctx) {
		// Only this test's own 8 x 8 area: the neighbouring tests have companions too.
		return ctx.getLevel().getEntitiesOfClass(CompanionEntity.class, AABB.encapsulatingFullBlocks(ctx.absolutePos(new BlockPos(0, 0, 0)), ctx.absolutePos(new BlockPos(7, 7, 7))).deflate(0.5));
	}

	private static int count(ServerPlayer player, Item item) {
		int n = 0;
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(item)) {
				n += s.getCount();
			}
		}
		return n;
	}

	private static ItemStack find(ServerPlayer player, Item item) {
		for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
			if (s.is(item)) {
				return s;
			}
		}
		return ItemStack.EMPTY;
	}

	// ---- recruiting ----

	@GameTest
	public void recruitContractSpawnsCompanionAndLeavesEmptyContract(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		useOnGround(ctx, player, new ItemStack(CompanionItems.COMPANION_CONTRACT, 2));
		List<CompanionEntity> found = companions(ctx);
		ctx.assertTrue(found.size() == 1 && found.get(0).isOwnedBy(player), "exactly one companion owned by the player, found " + found.size());
		ctx.assertTrue(player.getMainHandItem().getCount() == 1, "one contract is consumed");
		ctx.assertTrue(count(player, CompanionItems.EMPTY_CONTRACT) == 1, "an empty contract is left behind");
		ctx.succeed();
	}

	@GameTest
	public void jobContractsFixTheJob(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		com.delversrealm.companion.PartyLimit.setExtra(player, 1); // three companions need one Party Charter
		useOnGround(ctx, player, new ItemStack(CompanionItems.CONTRACT_PRIEST));
		useOnGround(ctx, player, new ItemStack(CompanionItems.CONTRACT_MINER));
		useOnGround(ctx, player, new ItemStack(CompanionItems.CONTRACT_WARRIOR));
		List<CompanionEntity> found = companions(ctx);
		ctx.assertTrue(found.size() == 3, "three companions expected, found " + found.size());
		for (CompanionJob job : CompanionJob.values()) {
			ctx.assertTrue(found.stream().filter(c -> c.getJob() == job).count() == 1, "exactly one " + job);
		}
		ctx.assertTrue(count(player, CompanionItems.EMPTY_CONTRACT) == 3, "three empty contracts");
		ctx.succeed();
	}

	// ---- sealing ----

	@GameTest
	public void emptyContractSealsOwnCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		useOnGround(ctx, player, new ItemStack(CompanionItems.CONTRACT_WARRIOR));
		CompanionEntity c = companions(ctx).get(0);
		nextSlot(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CompanionItems.EMPTY_CONTRACT));
		InteractionResult result = c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(result == InteractionResult.SUCCESS, "sealing succeeds");
		ctx.assertTrue(!c.isAlive(), "the companion leaves the world");
		ctx.assertTrue(count(player, CompanionItems.SEALED_CONTRACT) == 1, "a sealed contract is created");
		ctx.assertTrue(count(player, CompanionItems.EMPTY_CONTRACT) == 1, "the empty contract in hand was used up, only the one left from recruiting remains");
		ItemStack sealed = find(player, CompanionItems.SEALED_CONTRACT);
		ctx.assertTrue(sealed.get(DataComponents.CUSTOM_NAME) != null && sealed.get(DataComponents.LORE) != null, "the sealed contract describes its companion");
		ctx.succeed();
	}

	@GameTest
	public void strangersCannotSealYourCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer owner = player(ctx);
		ServerPlayer stranger = player(ctx);
		useOnGround(ctx, owner, new ItemStack(CompanionItems.COMPANION_CONTRACT));
		CompanionEntity c = companions(ctx).get(0);
		stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CompanionItems.EMPTY_CONTRACT));
		InteractionResult result = c.mobInteract(stranger, InteractionHand.MAIN_HAND);
		ctx.assertTrue(result == InteractionResult.PASS && c.isAlive(), "a stranger cannot seal it");
		ctx.assertTrue(stranger.getMainHandItem().is(CompanionItems.EMPTY_CONTRACT), "the stranger keeps the empty contract");
		ctx.succeed();
	}

	@GameTest
	public void contractsAreNeverEquipped(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		useOnGround(ctx, player, new ItemStack(CompanionItems.COMPANION_CONTRACT));
		CompanionEntity c = companions(ctx).get(0);
		for (Item item : new Item[] {CompanionItems.COMPANION_CONTRACT, CompanionItems.CONTRACT_MINER, CompanionItems.SEALED_CONTRACT}) {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
			c.mobInteract(player, InteractionHand.MAIN_HAND);
			ctx.assertTrue(c.getMainHandItem().isEmpty(), item + " must not be equipped by a companion");
		}
		ctx.succeed();
	}

	// ---- releasing: everything is kept ----

	@GameTest
	public void sealAndReleaseKeepsEverything(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		useOnGround(ctx, player, new ItemStack(CompanionItems.CONTRACT_MINER));
		CompanionEntity original = companions(ctx).get(0);
		original.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		original.setMode(CompanionMode.MINE);
		original.gainXp(CompanionEntity.xpToNextLevel(1) + 4);
		original.setHealth(original.getMaxHealth() - 5.0f);
		String name = original.getCustomName().getString();
		int skin = original.getSkin();
		int level = original.getCompanionLevel();
		int xp = original.getXp();
		float health = original.getHealth();

		nextSlot(player);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CompanionItems.EMPTY_CONTRACT));
		original.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(companions(ctx).stream().noneMatch(CompanionEntity::isAlive), "nobody left in the world while sealed");

		ItemStack sealed = find(player, CompanionItems.SEALED_CONTRACT);
		ctx.assertTrue(!sealed.isEmpty(), "have the sealed contract");
		useOnGround(ctx, player, sealed);

		List<CompanionEntity> after = companions(ctx);
		ctx.assertTrue(after.size() == 1, "exactly one companion after release, found " + after.size());
		CompanionEntity c = after.get(0);
		ctx.assertTrue(c.getJob() == CompanionJob.MINER, "job kept");
		ctx.assertTrue(c.getCompanionLevel() == level && c.getXp() == xp, "level and xp kept: Lv." + c.getCompanionLevel() + " xp " + c.getXp());
		ctx.assertTrue(c.getMode() == CompanionMode.MINE, "mode kept");
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET), "worn item kept");
		ctx.assertTrue(c.getCustomName().getString().equals(name), "name kept: " + c.getCustomName().getString());
		ctx.assertTrue(c.getSkin() == skin, "skin kept");
		ctx.assertTrue(Math.abs(c.getHealth() - health) < 0.01f, "health kept: " + c.getHealth() + " vs " + health);
		ctx.assertTrue(c.isOwnedBy(player), "owned by the user");
		ctx.assertTrue(count(player, CompanionItems.SEALED_CONTRACT) == 0 && count(player, CompanionItems.EMPTY_CONTRACT) == 2, "the sealed contract turns into an empty one (plus the one left from recruiting)");
		ctx.succeed();
	}

	@GameTest
	public void releasedCompanionBelongsToWhoeverUsesTheContract(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer giver = player(ctx);
		ServerPlayer receiver = player(ctx);
		useOnGround(ctx, giver, new ItemStack(CompanionItems.COMPANION_CONTRACT));
		CompanionEntity c = companions(ctx).get(0);
		giver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CompanionItems.EMPTY_CONTRACT));
		c.mobInteract(giver, InteractionHand.MAIN_HAND);

		ItemStack sealed = find(giver, CompanionItems.SEALED_CONTRACT).copy(); // handed over to the other player
		useOnGround(ctx, receiver, sealed);
		CompanionEntity released = companions(ctx).stream().filter(CompanionEntity::isAlive).findFirst().orElse(null);
		ctx.assertTrue(released != null && released.isOwnedBy(receiver) && !released.isOwnedBy(giver), "the new user owns the companion");
		ctx.succeed();
	}

	@GameTest
	public void damagedContractDoesNothing(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx);
		useOnGround(ctx, player, new ItemStack(CompanionItems.SEALED_CONTRACT)); // no data inside
		ctx.assertTrue(companions(ctx).isEmpty(), "an empty sealed contract summons nothing");
		ctx.assertTrue(count(player, CompanionItems.EMPTY_CONTRACT) == 0 && player.getMainHandItem().is(CompanionItems.SEALED_CONTRACT), "and is not consumed");
		ctx.succeed();
	}
}
