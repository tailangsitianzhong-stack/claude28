package com.delversrealm.test;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.ModEntities;
import java.util.Arrays;
import java.util.Locale;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

public class AppearanceTests {
	private static ServerPlayer owner(GameTestHelper ctx) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static CompanionEntity recruit(GameTestHelper ctx, ServerPlayer owner, CompanionJob job) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner, job);
		ctx.getLevel().addFreshEntity(c);
		return c;
	}

	private static String baseName(CompanionEntity c) {
		String name = c.getCustomName().getString();
		int space = name.indexOf(' ');
		return space < 0 ? name : name.substring(0, space);
	}

	@GameTest
	public void everyJobHasAllItsSkinTextures(GameTestHelper ctx) {
		for (CompanionJob job : CompanionJob.values()) {
			for (int i = 0; i < CompanionEntity.SKIN_COUNT; i++) {
				String path = "/assets/delversrealm/textures/entity/companion/" + job.name().toLowerCase(Locale.ROOT) + "_" + i + ".png";
				ctx.assertTrue(AppearanceTests.class.getResource(path) != null, "missing skin " + path);
			}
		}
		ctx.succeed();
	}

	@GameTest
	public void chibiModelsShipWithTheMod(GameTestHelper ctx) {
		ctx.assertTrue(AppearanceTests.class.getResource("/assets/delversrealm/companion_models/warrior.json") != null, "warrior model");
		ctx.succeed();
	}

	@GameTest
	public void companionsAreSmallerThanPlayers(GameTestHelper ctx) {
		CompanionEntity c = recruit(ctx, owner(ctx), CompanionJob.WARRIOR);
		ctx.assertTrue(Math.abs(c.getBbWidth() - 0.5f) < 1e-4 && Math.abs(c.getBbHeight() - 1.5f) < 1e-4,
				"hitbox should be 0.5 x 1.5, was " + c.getBbWidth() + " x " + c.getBbHeight());
		ctx.assertTrue(c.getEyeHeight() < c.getBbHeight() && c.getEyeHeight() > 1.2f, "eyes near the top of the head");
		ctx.succeed();
	}

	@GameTest
	public void recruitsGetGirlsNamesAndAValidLook(GameTestHelper ctx) {
		ServerPlayer owner = owner(ctx);
		for (int i = 0; i < 30; i++) {
			CompanionEntity c = recruit(ctx, owner, CompanionJob.values()[i % 3]);
			ctx.assertTrue(Arrays.asList(CompanionEntity.NAMES).contains(baseName(c)), "unexpected name " + c.getCustomName().getString());
			ctx.assertTrue(c.getSkin() >= 0 && c.getSkin() < CompanionEntity.SKIN_COUNT, "skin out of range: " + c.getSkin());
			c.discard();
		}
		ctx.succeed();
	}

	@GameTest
	public void oldBoysNamesAreRenamedOnLoad(GameTestHelper ctx) {
		CompanionEntity c = recruit(ctx, owner(ctx), CompanionJob.MINER);
		c.setCustomName(Component.literal("ガルド [鉱夫]"));
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompanionEntity copy = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), out.buildResult()));
		ctx.assertTrue(Arrays.asList(CompanionEntity.NAMES).contains(baseName(copy)), "renamed, got " + copy.getCustomName().getString());
		ctx.assertTrue(copy.getCustomName().getString().contains("鉱夫") || copy.getCustomName().getString().contains("Miner")
				|| copy.getCustomName().getString().contains("miner"), "job tag kept: " + copy.getCustomName().getString());

		// a name the player chose themselves is left alone
		c.setCustomName(Component.literal("ガルドちゃん"));
		TagValueOutput out2 = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out2);
		CompanionEntity copy2 = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		copy2.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), out2.buildResult()));
		ctx.assertTrue(copy2.getCustomName().getString().equals("ガルドちゃん"), "custom name kept: " + copy2.getCustomName().getString());
		ctx.succeed();
	}
}
