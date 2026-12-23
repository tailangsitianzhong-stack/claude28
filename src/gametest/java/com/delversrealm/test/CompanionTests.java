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
import net.minecraft.world.entity.EquipmentSlot;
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
		player.getInventory().clearContent(); // without the guide book of a new player, the hand is empty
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
	public void thingsGivenGoIntoTheBagAndComeBack(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COBBLESTONE, 20));
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(c.getBackpack().countItem(Items.COBBLESTONE) == 20, "carried in the bag");
		ctx.assertTrue(c.getMainHandItem().isEmpty() && player.getMainHandItem().isEmpty(), "nothing in either hand");

		player.setShiftKeyDown(true);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(player.containerMenu instanceof com.delversrealm.companion.CompanionMenu, "sneak + empty hand opens the companion menu");
		player.containerMenu.quickMoveStack(player, com.delversrealm.companion.CompanionMenu.BACKPACK_START);
		ctx.assertTrue(c.getBackpack().isEmpty() && count(player, Items.COBBLESTONE) == 20, "and taken back");
		ctx.succeed();
	}

	@GameTest
	public void noJobTakesAnotherWeaponOrTool(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		for (CompanionJob job : CompanionJob.values()) {
			CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3), job);
			for (Item item : new Item[] {Items.DIAMOND_SWORD, Items.IRON_AXE, Items.NETHERITE_PICKAXE, Items.IRON_SHOVEL, Items.BOW,
					Items.TRIDENT, Items.MACE, Items.IRON_SPEAR, com.delversrealm.item.ModItems.DRILL_PICK_MK2}) {
				hold(player, item);
				c.mobInteract(player, InteractionHand.MAIN_HAND);
				ctx.assertTrue(player.getMainHandItem().is(item), job + " must refuse " + item);
				ctx.assertTrue(!c.canWear(EquipmentSlot.MAINHAND, new ItemStack(item)) && !c.canWear(EquipmentSlot.OFFHAND, new ItemStack(item)), "nor in a slot: " + item);
			}
			ctx.assertTrue(c.getMainHandItem().isEmpty() && c.getBackpack().isEmpty(), job + " kept nothing");
			c.discard();
		}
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
	public void weaponsAreBuiltIn(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.WARRIOR);
		CompanionEntity miner = companion(ctx, player, new BlockPos(3, 1, 3), CompanionJob.MINER);
		CompanionEntity priest = companion(ctx, player, new BlockPos(4, 1, 4), CompanionJob.PRIEST);
		double w = warrior.getAttributeValue(Attributes.ATTACK_DAMAGE);
		double m = miner.getAttributeValue(Attributes.ATTACK_DAMAGE);
		double p = priest.getAttributeValue(Attributes.ATTACK_DAMAGE);
		ctx.assertTrue(w == 6.0, "a level 1 warrior hits like an iron sword: " + w);
		ctx.assertTrue(m == 2.0, "the miner is no fighter: " + m);
		ctx.assertTrue(p == 1.0, "the staff adds nothing: " + p);
		ctx.assertTrue(miner.tool().is(Items.IRON_PICKAXE) && warrior.tool().isEmpty() && priest.tool().isEmpty(), "only the miner can mine");
		ctx.succeed();
	}

	@GameTest(maxTicks = 400)
	public void armedCompanionKillsMonster(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.WARRIOR);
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
	public void minerMinesExposedOreForOwner(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(5, 1, 5, Blocks.DIAMOND_ORE); // needs a good pickaxe
		ServerPlayer player = owner(ctx);
		CompanionEntity c = companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.MINER);
		c.setMode(CompanionMode.MINE);
		ctx.succeedWhen(() -> {
			ctx.assertBlockNotPresent(Blocks.DIAMOND_ORE, new BlockPos(5, 1, 5));
			ctx.assertTrue(count(player, Items.DIAMOND) >= 1, "owner should receive a diamond");
		});
	}

	@GameTest
	public void onlyTheMinerCanBeSetToMine(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.WARRIOR);
		CompanionEntity priest = companion(ctx, player, new BlockPos(3, 1, 3), CompanionJob.PRIEST);
		warrior.setMode(CompanionMode.MINE);
		ctx.assertTrue(warrior.getMode() == CompanionMode.FOLLOW, "a warrior cannot mine");
		priest.setMode(CompanionMode.STAY);
		int n = CompanionCommands.execute(player, CompanionCommand.MINE, CompanionCommands.ALL);
		ctx.assertTrue(n == 0 && priest.getMode() == CompanionMode.STAY, "the order leaves the others as they were");
		ctx.succeed();
	}

	@GameTest(maxTicks = 120)
	public void followModeDoesNotMine(GameTestHelper ctx) {
		floor(ctx);
		ctx.setBlock(5, 1, 5, Blocks.IRON_ORE);
		ServerPlayer player = owner(ctx);
		companion(ctx, player, new BlockPos(2, 1, 2), CompanionJob.MINER);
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
		CompanionEntity c = companion(ctx, player, new BlockPos(3, 1, 3), CompanionJob.MINER);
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
		ctx.assertTrue(copy.isOwnedBy(player), "owner should persist");
		ctx.assertTrue(copy.getCustomName() != null && copy.getCustomName().getString().equals(c.getCustomName().getString()), "name should persist");
		ctx.succeed();
	}

	// ---- command wheel (server side) ----

	@GameTest
	public void commandAppliesToAllCompanions(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity a = companion(ctx, player, new BlockPos(3, 1, 3), CompanionJob.MINER);
		CompanionEntity b = companion(ctx, player, new BlockPos(4, 1, 3), CompanionJob.MINER);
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
		hold(player, Items.DIAMOND_HELMET);
		c.mobInteract(player, InteractionHand.MAIN_HAND);
		CompanionCommands.execute(player, CompanionCommand.RETURN_ITEM, CompanionCommands.ALL);
		ctx.assertTrue(c.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "helmet taken off");
		ctx.assertTrue(count(player, Items.DIAMOND_HELMET) == 1, "helmet should be back with the owner");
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
		ctx.assertTrue(warrior.getMaxHealth() > miner.getMaxHealth() && miner.getMaxHealth() > priest.getMaxHealth(),
				"warrior has the most health: " + warrior.getMaxHealth() + "/" + miner.getMaxHealth() + "/" + priest.getMaxHealth());
		ctx.assertTrue(warrior.getHealth() == warrior.getMaxHealth(), "a recruited warrior starts at full health");
		ctx.assertTrue(warrior.getAttributeValue(Attributes.ARMOR) == 0.0 && CompanionJob.WARRIOR.armor(10) > 0.0
				&& CompanionJob.PRIEST.armor(20) == 0.0, "only warriors grow armour of their own");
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

	@GameTest
	public void jobSpeedsAreOrdered(GameTestHelper ctx) {
		ctx.assertTrue(CompanionJob.MINER.miningSpeed(1) > CompanionJob.WARRIOR.miningSpeed(1), "miners dig faster");
		ctx.assertTrue(CompanionJob.MINER.miningSpeed(10) > CompanionJob.MINER.miningSpeed(1), "miners improve with level");
		ctx.assertTrue(CompanionJob.PRIEST.healAmount(5) > CompanionJob.PRIEST.healAmount(1), "priests heal more with level");
		ctx.succeed();
	}
}
