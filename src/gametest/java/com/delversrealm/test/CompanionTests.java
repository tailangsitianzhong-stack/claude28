package com.delversrealm.test;

import com.delversrealm.companion.CompanionCommand;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.companion.ModEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

public class CompanionTests {
	// ---- helpers ----

	private static void floor(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	private static ServerPlayer owner(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player;
	}

	private static CompanionEntity companion(GameTestHelper ctx, ServerPlayer owner, BlockPos rel) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(rel);
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner);
		ctx.getLevel().addFreshEntity(c);
		return c;
	}

	private static CompanionEntity companion(GameTestHelper ctx, ServerPlayer owner, BlockPos rel, CompanionJob job) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(rel);
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner, job);
		ctx.getLevel().addFreshEntity(c);
		return c;
	}

	private static void hold(ServerPlayer player, Item item) {
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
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

	// ---- interaction ----

	@GameTest
	public void giveAndTakeBackItem(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		hold(player, Items.DIAMOND_SWORD);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getMainHandItem().is(Items.DIAMOND_SWORD), "companion should hold the sword");
		ctx.assertTrue(player.getMainHandItem().isEmpty(), "player hand should be empty after giving");

		player.setShiftKeyDown(true);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.containerMenu instanceof com.delversrealm.companion.CompanionMenu, "sneak + empty hand opens the companion menu");
		player.containerMenu.quickMoveStack(player, 4); // shift-click the main-hand slot
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "companion hand should be empty after taking back");
		ctx.assertTrue(count(player, Items.DIAMOND_SWORD) == 1, "player should get the sword back");
		ctx.succeed();
	}

	@GameTest
	public void givingSwapsAndReturnsPreviousItem(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		hold(player, Items.IRON_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		hold(player, Items.DIAMOND_SWORD);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getMainHandItem().is(Items.DIAMOND_SWORD), "companion should now hold the sword");
		ctx.assertTrue(count(player, Items.IRON_PICKAXE) == 1, "the pickaxe should come back to the player");
		ctx.succeed();
	}

	@GameTest(maxTicks = 80)
	public void emptyHandPetsHerAndLeavesTheModeAlone(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		c.setMode(CompanionMode.STAY);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.isBeingPetted(), "petted");
		ctx.assertTrue(c.getMode() == CompanionMode.STAY, "petting does not change the mode");
		ctx.runAtTickTime(30, () -> {
			ctx.assertTrue(!c.isBeingPetted(), "petting ends when the clicks stop");
			ctx.assertTrue(c.getMode() == CompanionMode.STAY && c.isInSittingPose(), "she goes back to waiting");
			ctx.succeed();
		});
	}

	@GameTest
	public void pettingIsRefusedInAFightAndForStrangers(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		c.mobInteract(owner(ctx), InteractionHand.MAIN_HAND);
		ctx.assertTrue(!c.isBeingPetted(), "a stranger cannot pet her");
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		c.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().generic(), 1.0f);
		ctx.assertTrue(!c.isBeingPetted(), "being hurt ends petting");
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(!c.isBeingPetted(), "just hurt: not now");
		ctx.succeed();
	}

	@GameTest
	public void foodHealsCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		c.setHealth(10.0f);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 3));
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getHealth() > 10.0f, "bread should heal, health " + c.getHealth());
		ctx.assertTrue(player.getMainHandItem().getCount() == 2, "one bread should be eaten");
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "food is eaten, not equipped");
		ctx.succeed();
	}

	@GameTest
	public void strangersCannotCommand(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		ServerPlayer stranger = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		hold(stranger, Items.DIAMOND_SWORD);
		InteractionResult result = c.mobInteract(stranger, InteractionHand.MAIN_HAND);
		ctx.assertTrue(result == InteractionResult.PASS, "non-owner interaction must pass");
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "non-owner cannot equip the companion");
		ctx.succeed();
	}

	// ---- combat ----

	@GameTest
	public void weaponRaisesAttackDamage(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		double bare = c.getAttributeValue(Attributes.ATTACK_DAMAGE);
		hold(player, Items.NETHERITE_SWORD);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.runAfterDelay(3, () -> {
			double armed = c.getAttributeValue(Attributes.ATTACK_DAMAGE);
			ctx.assertTrue(armed >= bare + 7.0, "netherite sword should add its damage: bare " + bare + ", armed " + armed);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void armedCompanionKillsMonster(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2));
		hold(player, Items.DIAMOND_SWORD);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		Husk husk = ctx.spawn(EntityType.HUSK, new BlockPos(6, 1, 6)); // husks do not burn in daylight
		ctx.succeedWhen(() -> ctx.assertTrue(!husk.isAlive(), "husk still alive, health " + husk.getHealth()));
	}

	@GameTest
	public void ownerCannotHurtCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		float before = c.getHealth();
		boolean hurt = c.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 10.0f);
		ctx.assertTrue(!hurt && c.getHealth() == before, "owner attacks must not hurt the companion");
		ctx.succeed();
	}

	// ---- mining ----

	@GameTest(maxTicks = 400)
	public void companionMinesExposedOreForOwner(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(5, 1, 5, Blocks.IRON_ORE);
		ServerPlayer player = owner(ctx);
		// A warrior: miners have a chance to save durability, which would make the damage check random.
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.WARRIOR);
		hold(player, Items.IRON_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		c.setMode(CompanionMode.MINE);
		ctx.succeedWhen(() -> {
			ctx.assertBlockNotPresent(Blocks.IRON_ORE, new BlockPos(5, 1, 5));
			ctx.assertTrue(count(player, Items.RAW_IRON) >= 1, "owner should receive raw iron, has " + count(player, Items.RAW_IRON));
			ctx.assertTrue(c.getMainHandItem().getDamageValue() >= 1, "the pickaxe should take durability damage");
		});
	}

	@GameTest(maxTicks = 120)
	public void companionWillNotMineWithWrongTool(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(5, 1, 5, Blocks.DIAMOND_ORE);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2));
		hold(player, Items.WOODEN_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		c.setMode(CompanionMode.MINE);
		ctx.runAfterDelay(100, () -> {
			ctx.assertBlockPresent(Blocks.DIAMOND_ORE, new BlockPos(5, 1, 5));
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 120)
	public void followModeDoesNotMine(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(5, 1, 5, Blocks.IRON_ORE);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2));
		hold(player, Items.IRON_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.runAfterDelay(100, () -> {
			ctx.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(5, 1, 5));
			ctx.succeed();
		});
	}

	// ---- growth & persistence ----

	@GameTest
	public void levelUpRaisesStats(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		c.gainXp(CompanionEntity.xpToNextLevel(1));
		ctx.assertTrue(c.getCompanionLevel() == 2, "should reach Lv.2, is " + c.getCompanionLevel());
		ctx.assertTrue(c.getMaxHealth() == (float) CompanionEntity.maxHealthFor(c.getJob(), 2), "max health should grow, is " + c.getMaxHealth());
		ctx.succeed();
	}

	@GameTest
	public void companionSurvivesSaveAndLoad(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		hold(player, Items.DIAMOND_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		c.setMode(CompanionMode.MINE);
		c.gainXp(CompanionEntity.xpToNextLevel(1) + 3);

		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompoundTag tag = out.buildResult();

		CompanionEntity copy = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), tag));
		ctx.assertTrue(copy.getMode() == CompanionMode.MINE, "mode should persist");
		ctx.assertTrue(copy.getCompanionLevel() == 2 && copy.getXp() == 3, "level/xp should persist: Lv." + copy.getCompanionLevel() + " xp " + copy.getXp());
		ctx.assertTrue(copy.getSkin() == c.getSkin(), "skin should persist");
		ctx.assertTrue(copy.getJob() == c.getJob(), "job should persist");
		ctx.assertTrue(copy.getMainHandItem().is(Items.DIAMOND_PICKAXE), "held item should persist");
		ctx.assertTrue(copy.isOwnedBy(player), "owner should persist");
		ctx.assertTrue(copy.getCustomName() != null && copy.getCustomName().getString().equals(c.getCustomName().getString()), "name should persist");
		ctx.succeed();
	}

	// ---- command wheel (server side) ----

	@GameTest
	public void commandAppliesToAllCompanions(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity a = companion(ctx, player, new BlockPos(3, 1, 3));
		CompanionEntity b = companion(ctx, player, new BlockPos(4, 1, 3));
		int n = CompanionCommands.execute(player, CompanionCommand.STAY, CompanionCommands.ALL);
		ctx.assertTrue(n == 2, "both companions should obey, " + n + " did");
		ctx.assertTrue(a.getMode() == CompanionMode.STAY && b.getMode() == CompanionMode.STAY, "both should be staying");
		CompanionCommands.execute(player, CompanionCommand.MINE, CompanionCommands.ALL);
		ctx.assertTrue(a.getMode() == CompanionMode.MINE && b.getMode() == CompanionMode.MINE, "both should be mining");
		ctx.succeed();
	}

	@GameTest
	public void commandCanTargetOneCompanion(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity a = companion(ctx, player, new BlockPos(3, 1, 3));
		CompanionEntity b = companion(ctx, player, new BlockPos(4, 1, 3));
		int n = CompanionCommands.execute(player, CompanionCommand.STAY, a.getId());
		ctx.assertTrue(n == 1, "only the targeted companion obeys");
		ctx.assertTrue(a.getMode() == CompanionMode.STAY && b.getMode() == CompanionMode.FOLLOW, "only A should stay");
		ctx.succeed();
	}

	@GameTest
	public void commandIgnoresOthersCompanions(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		ServerPlayer other = owner(ctx);
		CompanionEntity mine = companion(ctx, player, new BlockPos(3, 1, 3));
		CompanionEntity theirs = companion(ctx, other, new BlockPos(4, 1, 3));
		int n = CompanionCommands.execute(player, CompanionCommand.STAY, theirs.getId());
		ctx.assertTrue(n == 0 && theirs.getMode() == CompanionMode.FOLLOW, "cannot command someone else's companion by id");
		n = CompanionCommands.execute(player, CompanionCommand.STAY, CompanionCommands.ALL);
		ctx.assertTrue(mine.getMode() == CompanionMode.STAY && theirs.getMode() == CompanionMode.FOLLOW, "ALL only affects own companions");
		ctx.succeed();
	}

	@GameTest
	public void commandRecallTeleportsNextToOwner(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(7, 1, 7));
		CompanionCommands.execute(player, CompanionCommand.RECALL, CompanionCommands.ALL);
		ctx.assertTrue(c.distanceToSqr(player) < 1.0, "companion should be at the owner, distance^2 " + c.distanceToSqr(player));
		ctx.succeed();
	}

	@GameTest
	public void commandReturnItemGivesGearBack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		hold(player, Items.DIAMOND_PICKAXE);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		CompanionCommands.execute(player, CompanionCommand.RETURN_ITEM, CompanionCommands.ALL);
		ctx.assertTrue(c.getMainHandItem().isEmpty(), "companion hand should be empty");
		ctx.assertTrue(count(player, Items.DIAMOND_PICKAXE) == 1, "pickaxe should be back with the owner");
		ctx.succeed();
	}

	@GameTest
	public void commandIgnoresDistantCompanions(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		BlockPos far = ctx.absolutePos(new BlockPos(3, 1, 3)).offset(0, 0, (int) CompanionCommands.RANGE + 20);
		c.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
		int n = CompanionCommands.execute(player, CompanionCommand.STAY, CompanionCommands.ALL);
		ctx.assertTrue(n == 0 && c.getMode() == CompanionMode.FOLLOW, "companions beyond range do not hear the order");
		ctx.succeed();
	}

	// ---- jobs ----

	@GameTest
	public void warriorIsTougherThanPriest(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, new BlockPos(3, 1, 3), CompanionJob.WARRIOR);
		CompanionEntity priest = companion(ctx, player, new BlockPos(4, 1, 3), CompanionJob.PRIEST);
		CompanionEntity miner = companion(ctx, player, new BlockPos(5, 1, 3), CompanionJob.MINER);
		ctx.assertTrue(warrior.getMaxHealth() > miner.getMaxHealth() && miner.getMaxHealth() == priest.getMaxHealth(),
				"warrior has the most health: " + warrior.getMaxHealth() + "/" + miner.getMaxHealth() + "/" + priest.getMaxHealth());
		ctx.assertTrue(warrior.getHealth() == warrior.getMaxHealth(), "a recruited warrior starts at full health");
		ctx.assertTrue(warrior.getAttributeValue(Attributes.ARMOR) >= 4.0 && priest.getAttributeValue(Attributes.ARMOR) == 0.0, "only warriors have armour");
		ctx.assertTrue(warrior.getAttributeValue(Attributes.ATTACK_DAMAGE) > miner.getAttributeValue(Attributes.ATTACK_DAMAGE)
				&& miner.getAttributeValue(Attributes.ATTACK_DAMAGE) > priest.getAttributeValue(Attributes.ATTACK_DAMAGE), "attack: warrior > miner > priest");
		ctx.assertTrue(warrior.getCustomName().getString().contains("["), "the name shows the job: " + warrior.getCustomName().getString());
		ctx.succeed();
	}

	@GameTest
	public void recruitAssignsSomeJob(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		boolean[] seen = new boolean[CompanionJob.values().length];
		for (int i = 0; i < 60; i++) {
			CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
			c.recruit(player);
			seen[c.getJob().ordinal()] = true;
		}
		for (CompanionJob job : CompanionJob.values()) {
			ctx.assertTrue(seen[job.ordinal()], "random recruiting should eventually produce " + job);
		}
		ctx.succeed();
	}

	@GameTest(maxTicks = 300)
	public void priestHealsHurtOwner(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		player.getFoodData().setFoodLevel(10); // below the natural-regeneration threshold
		companion(ctx, player, new BlockPos(2, 1, 1), CompanionJob.PRIEST);
		player.setHealth(10.0f);
		ctx.succeedWhen(() -> ctx.assertTrue(player.getHealth() > 10.0f, "owner should be healed, health " + player.getHealth()));
	}

	@GameTest(maxTicks = 300)
	public void priestHealsHurtPartyMember(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		player.getFoodData().setFoodLevel(10);
		companion(ctx, player, new BlockPos(2, 1, 1), CompanionJob.PRIEST);
		CompanionEntity warrior = companion(ctx, player, new BlockPos(3, 1, 1), CompanionJob.WARRIOR);
		warrior.setHealth(5.0f);
		ctx.succeedWhen(() -> ctx.assertTrue(warrior.getHealth() > 5.0f, "party member should be healed, health " + warrior.getHealth()));
	}

	@GameTest(maxTicks = 200)
	public void nonPriestDoesNotHeal(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		player.getFoodData().setFoodLevel(10);
		companion(ctx, player, new BlockPos(2, 1, 1), CompanionJob.WARRIOR);
		player.setHealth(10.0f);
		ctx.runAfterDelay(160, () -> {
			ctx.assertTrue(player.getHealth() == 10.0f, "a warrior must not heal, health " + player.getHealth());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 400)
	public void minerMinesFasterThanWarrior(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(2, 1, 1, Blocks.IRON_ORE); // next to the miner
		ctx.setBlock(6, 1, 6, Blocks.IRON_ORE); // next to the warrior
		ServerPlayer player = owner(ctx);
		CompanionEntity miner = companion(ctx, player, new BlockPos(1, 1, 2), CompanionJob.MINER);
		CompanionEntity warrior = companion(ctx, player, new BlockPos(6, 1, 5), CompanionJob.WARRIOR);
		for (CompanionEntity c : new CompanionEntity[] {miner, warrior}) {
			c.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
			c.setMode(CompanionMode.MINE);
		}
		ctx.succeedWhen(() -> {
			ctx.assertBlockNotPresent(Blocks.IRON_ORE, new BlockPos(2, 1, 1)); // waits until the miner is done...
			ctx.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(6, 1, 6));    // ...and the warrior is still at it
		});
	}

	@GameTest
	public void jobSpeedsAreOrdered(GameTestHelper ctx) {
		ctx.assertTrue(CompanionJob.MINER.miningSpeed(1) > CompanionJob.WARRIOR.miningSpeed(1), "miners dig faster");
		ctx.assertTrue(CompanionJob.MINER.miningSpeed(10) > CompanionJob.MINER.miningSpeed(1), "miners improve with level");
		ctx.assertTrue(CompanionJob.healAmount(5) > CompanionJob.healAmount(1), "priests heal more with level");
		ctx.succeed();
	}
}
