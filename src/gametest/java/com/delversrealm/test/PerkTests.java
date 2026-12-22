package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMineGoal;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.companion.CompanionPerks;
import com.delversrealm.companion.ModEntities;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** The effects companions learn at levels 5, 10, 15 and 20. */
public class PerkTests {
	/** The test framework's own mock player always counts as creative: nothing hurts or hunts it. */
	private static ServerPlayer owner(GameTestHelper ctx) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "perk-test-player"), false);
		ServerPlayer player = new ServerPlayer(ctx.getLevel().getServer(), ctx.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		ctx.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.setGameMode(GameType.SURVIVAL);
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player;
	}

	/** A companion of that job and level who stands where she is put. */
	private static CompanionEntity companion(GameTestHelper ctx, ServerPlayer owner, CompanionJob job, int level, int x, int z) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(new BlockPos(x, 1, z));
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner, job);
		while (c.getCompanionLevel() < level) {
			c.gainXp(CompanionEntity.xpToNextLevel(c.getCompanionLevel()));
		}
		c.setNoAi(true);
		ctx.getLevel().addFreshEntity(c);
		return c;
	}

	private static Mob husk(GameTestHelper ctx, int x, int z, double health) {
		Mob husk = ctx.spawn(EntityType.HUSK, new BlockPos(x, 1, z));
		husk.setNoAi(true);
		husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		husk.setHealth((float) health);
		return husk;
	}

	private static void blow(GameTestHelper ctx, LivingEntity to, Mob by, float amount) {
		to.invulnerableTime = 0;
		to.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().mobAttack(by), amount);
	}

	// ---- warrior ----

	@GameTest(maxTicks = 200)
	public void tauntDrawsMonstersButNotBosses(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 5, 3, 3);
		Mob husk = husk(ctx, 5, 5, 20);
		Mob boss = husk(ctx, 5, 3, 80);
		husk.setTarget(player);
		boss.setTarget(player);
		ctx.runAfterDelay(CompanionPerks.TAUNT_INTERVAL + 5, () -> {
			ctx.assertTrue(husk.getTarget() == warrior, "the husk turns to her: " + husk.getTarget());
			ctx.assertTrue(boss.getTarget() == player, "a boss does not listen: " + boss.getTarget());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void noTauntBeforeLevelFive(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		companion(ctx, player, CompanionJob.WARRIOR, 4, 3, 3);
		Mob husk = husk(ctx, 5, 5, 20);
		husk.setTarget(player);
		ctx.runAfterDelay(CompanionPerks.TAUNT_INTERVAL + 5, () -> {
			ctx.assertTrue(husk.getTarget() == player, "not learned yet: " + husk.getTarget());
			ctx.succeed();
		});
	}

	@GameTest
	public void sweepHitsTheMonstersAround(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity young = companion(ctx, player, CompanionJob.WARRIOR, 9, 2, 3);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 10, 3, 3);
		Mob target = husk(ctx, 4, 3, 50);
		Mob beside = husk(ctx, 4, 4, 50);
		Mob cow = ctx.spawn(EntityType.COW, new BlockPos(5, 1, 3));
		cow.setNoAi(true);
		young.doHurtTarget(ctx.getLevel(), target);
		ctx.assertTrue(target.getHealth() < 50 && beside.getHealth() == 50, "level 9 hits only one");
		target.invulnerableTime = 0;
		warrior.doHurtTarget(ctx.getLevel(), target);
		ctx.assertTrue(beside.getHealth() < 50, "level 10 hits the one beside it too");
		ctx.assertTrue(cow.getHealth() == cow.getMaxHealth() && young.getHealth() == young.getMaxHealth()
				&& player.getHealth() == player.getMaxHealth(), "nobody else is hit");
		ctx.succeed();
	}

	@GameTest
	public void unyieldingHalvesDamageWhenLow(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		for (int level : new int[] {14, 15}) {
			CompanionEntity w = companion(ctx, player, CompanionJob.WARRIOR, level, 3, 3);
			var source = ctx.getLevel().damageSources().generic(); // armour does not count
			w.hurtServer(ctx.getLevel(), source, 4.0f);
			ctx.assertTrue(w.getHealth() == w.getMaxHealth() - 4.0f, "full damage while well: " + w.getHealth());
			w.setHealth(10.0f);
			w.invulnerableTime = 0;
			w.hurtServer(ctx.getLevel(), source, 4.0f);
			ctx.assertTrue(w.getHealth() == (level == 15 ? 8.0f : 6.0f), "level " + level + " left with " + w.getHealth());
		}
		ctx.succeed();
	}

	@GameTest
	public void sacrificeSavesTheOwnerOnce(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 20, 3, 3);
		Mob husk = husk(ctx, 5, 5, 20);
		blow(ctx, player, husk, 1000.0f);
		ctx.assertTrue(player.isAlive() && player.getHealth() == player.getMaxHealth() * CompanionPerks.SACRIFICE_HEALTH,
				"the owner lives: " + player.getHealth());
		ctx.assertTrue(warrior.getHealth() == 1.0f && warrior.perkRestSeconds() == CompanionPerks.REST / 20, "she took it and has to rest");
		float before = player.getHealth();
		blow(ctx, player, husk, 1000.0f);
		ctx.assertTrue(player.getHealth() == before, "a moment to get away");

		// the rest is kept when she is stored
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		warrior.saveWithoutId(out);
		CompanionEntity copy = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), out.buildResult()));
		ctx.assertTrue(copy.perkRestSeconds() == CompanionPerks.REST / 20, "rest saved: " + copy.perkRestSeconds());

		player.removeAllEffects();
		blow(ctx, player, husk, 1000.0f);
		ctx.assertTrue(player.isDeadOrDying(), "not twice in a row");
		ctx.succeed();
	}

	@GameTest
	public void sacrificeLeavesTotemsAndTheVoidAlone(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity warrior = companion(ctx, player, CompanionJob.WARRIOR, 20, 3, 3);
		Mob husk = husk(ctx, 5, 5, 20);
		EquipmentTests.hold(player, Items.TOTEM_OF_UNDYING);
		blow(ctx, player, husk, 1000.0f);
		ctx.assertTrue(player.isAlive() && player.getMainHandItem().isEmpty() && warrior.perkRestSeconds() == 0, "the totem goes first");
		player.removeAllEffects();
		player.invulnerableTime = 0;
		player.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().fellOutOfWorld(), 1000.0f);
		ctx.assertTrue(player.isDeadOrDying() && warrior.perkRestSeconds() == 0, "nobody can save her from the void");
		ctx.succeed();
	}

	// ---- miner ----

	@GameTest(maxTicks = 400)
	public void aVeinComesDownAtOnceSmelted(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity miner = companion(ctx, player, CompanionJob.MINER, 20, 3, 3);
		for (int i = 0; i < 4; i++) {
			ctx.setBlock(3 + i, 1, 5, Blocks.IRON_ORE);
		}
		miner.setNoAi(false);
		miner.setMode(CompanionMode.MINE);
		ctx.succeedWhen(() -> {
			int left = 0;
			for (int i = 0; i < 4; i++) {
				left += ctx.getBlockState(new BlockPos(3 + i, 1, 5)).is(Blocks.IRON_ORE) ? 1 : 0;
			}
			if (left > 0 && left < 4) {
				ctx.fail("only part of the vein came down: " + left);
			}
			ctx.assertTrue(left == 0, "still mining");
			ctx.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) >= 4 && player.getInventory().countItem(Items.RAW_IRON) == 0,
					"ingots: " + player.getInventory().countItem(Items.IRON_INGOT));
		});
	}

	@GameTest
	public void minerToolsAndSmeltingFollowTheLevel(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		var fortune = ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
		CompanionEntity nine = companion(ctx, player, CompanionJob.MINER, 9, 3, 3);
		CompanionEntity ten = companion(ctx, player, CompanionJob.MINER, 10, 4, 3);
		CompanionEntity twenty = companion(ctx, player, CompanionJob.MINER, 20, 5, 3);
		ctx.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(fortune, CompanionPerks.harvestTool(nine, ctx.getLevel())) == 0
				&& EnchantmentHelper.getItemEnchantmentLevel(fortune, CompanionPerks.harvestTool(ten, ctx.getLevel())) == 1, "fortune from level 10");
		ItemStack raw = new ItemStack(Items.RAW_GOLD, 3);
		ctx.assertTrue(CompanionPerks.smelt(ten, ctx.getLevel(), raw).getFirst().is(Items.RAW_GOLD), "raw before level 20");
		ItemStack done = CompanionPerks.smelt(twenty, ctx.getLevel(), raw).getFirst();
		ctx.assertTrue(done.is(Items.GOLD_INGOT) && done.getCount() == 3, "smelted: " + done);
		ctx.assertTrue(CompanionPerks.smelt(twenty, ctx.getLevel(), new ItemStack(Items.DIAMOND, 2)).getFirst().getCount() == 2, "diamonds stay diamonds");
		ctx.succeed();
	}

	@GameTest
	public void dowsingFindsWhatOthersMiss(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		BlockPos ore = new BlockPos(3, 7, 3); // six above her: out of the usual reach
		ctx.setBlock(ore, Blocks.COAL_ORE);
		CompanionEntity ten = companion(ctx, player, CompanionJob.MINER, 14, 3, 3);
		CompanionEntity fifteen = companion(ctx, player, CompanionJob.MINER, 15, 3, 3);
		ctx.assertTrue(!ctx.absolutePos(ore).equals(new CompanionMineGoal(ten).findOre()), "level 14 does not see it");
		BlockPos found = new CompanionMineGoal(fifteen).findOre();
		ctx.assertTrue(found != null && found.distSqr(fifteen.blockPosition()) <= 36, "level 15 does: " + found);
		ctx.succeed();
	}

	// ---- priest ----

	@GameTest(maxTicks = 200)
	public void aLearnedPriestHelpsEverybody(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		companion(ctx, player, CompanionJob.PRIEST, 15, 3, 3);
		CompanionEntity other = companion(ctx, player, CompanionJob.MINER, 1, 4, 3);
		player.setHealth(4.0f);
		other.setHealth(10.0f);
		other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 2000));
		ctx.succeedWhen(() -> {
			ctx.assertTrue(player.getHealth() > 4.0f, "the most hurt is healed");
			ctx.assertTrue(other.getHealth() > 10.0f && other.getHealth() - 10.0f < player.getHealth() - 4.0f, "the other a little less: " + other.getHealth());
			ctx.assertTrue(!other.hasEffect(MobEffects.WEAKNESS), "cured");
			ctx.assertTrue(player.getAbsorptionAmount() == 4.0f && other.getAbsorptionAmount() == 4.0f, "blessed");
		});
	}

	@GameTest(maxTicks = 200)
	public void aNewPriestHealsOnlyOne(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		companion(ctx, player, CompanionJob.PRIEST, 4, 3, 3);
		CompanionEntity other = companion(ctx, player, CompanionJob.MINER, 1, 4, 3);
		player.setHealth(4.0f);
		other.setHealth(10.0f);
		other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 2000));
		ctx.succeedWhen(() -> {
			ctx.assertTrue(player.getHealth() >= 6.0f, "the most hurt is healed: " + player.getHealth());
			ctx.assertTrue(other.getHealth() == 10.0f && other.hasEffect(MobEffects.WEAKNESS) && player.getAbsorptionAmount() == 0.0f, "nothing else yet");
		});
	}

	@GameTest(maxTicks = 100)
	public void aMasterPriestRevivesOneAndRests(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity priest = companion(ctx, player, CompanionJob.PRIEST, 20, 3, 3);
		CompanionEntity one = companion(ctx, player, CompanionJob.MINER, 1, 4, 3);
		CompanionEntity two = companion(ctx, player, CompanionJob.WARRIOR, 1, 5, 3);
		one.setDownedTicks(5000);
		two.setDownedTicks(5000);
		ctx.runAfterDelay(60, () -> {
			ctx.assertTrue(one.isDowned() != two.isDowned(), "exactly one is back up");
			ctx.assertTrue(priest.perkRestSeconds() > CompanionPerks.REST / 20 - 10, "and she rests: " + priest.perkRestSeconds());
			ctx.succeed();
		});
	}
}
