package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.companion;
import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.EquipmentTests.owner;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionExperience;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionPerk;
import com.delversrealm.companion.ModEntities;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/** Companion levels: how strong they are at each, how far they go and where experience comes from. */
public class LevelTests {
	@GameTest
	public void statsGrowFromFirstToLastLevel(GameTestHelper ctx) {
		CompanionJob w = CompanionJob.WARRIOR;
		CompanionJob m = CompanionJob.MINER;
		CompanionJob p = CompanionJob.PRIEST;
		ctx.assertTrue(w.health(1) == 24 && w.health(20) == 44 && w.attack(1) == 6 && w.attack(20) == 11
				&& w.armor(1) == 0 && w.armor(20) == 6, "warrior");
		ctx.assertTrue(m.health(1) == 20 && m.health(20) == 34 && m.attack(1) == 2 && m.attack(20) == 6
				&& m.miningSpeed(1) == 0.6f && m.miningSpeed(20) == 2.0f, "miner");
		ctx.assertTrue(p.health(1) == 18 && p.health(20) == 32 && p.healAmount(1) == 2 && p.healAmount(20) == 6
				&& p.healInterval(1) == 100 && p.healInterval(20) == 60, "priest");
		for (CompanionJob job : CompanionJob.values()) {
			for (int level = 1; level < CompanionJob.MAX_LEVEL; level++) {
				ctx.assertTrue(job.health(level + 1) >= job.health(level) && job.attack(level + 1) >= job.attack(level),
						"never weaker after a level: " + job + " " + level);
			}
			ctx.assertTrue(CompanionPerk.of(job).stream().map(perk -> perk.level).toList().equals(List.of(5, 10, 15, 20)),
					"an effect every five levels: " + job);
		}
		ctx.succeed();
	}

	@GameTest
	public void levelTwentyIsTheLast(GameTestHelper ctx) {
		floor(ctx);
		CompanionEntity c = companion(ctx, owner(ctx));
		c.gainXp(1_000_000);
		ctx.assertTrue(c.getCompanionLevel() == CompanionJob.MAX_LEVEL && c.getXp() == 0, "Lv." + c.getCompanionLevel() + " xp " + c.getXp());
		ctx.assertTrue(c.getMaxHealth() == (float) c.getJob().health(20)
				&& c.getAttributeValue(Attributes.ATTACK_DAMAGE) == c.getJob().attack(20), "level 20 stats");

		// companions from before there was a last level are brought down to it
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		tag.putInt("CompanionLevel", 57);
		tag.putInt("CompanionXp", 30);
		tag.putFloat("Health", 200.0f);
		CompanionEntity old = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.LOAD);
		old.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), tag));
		ctx.assertTrue(old.getCompanionLevel() == 20 && old.getXp() == 0 && old.getHealth() <= old.getMaxHealth(),
				"Lv." + old.getCompanionLevel() + " health " + old.getHealth() + "/" + old.getMaxHealth());
		ctx.succeed();
	}

	@GameTest
	public void everyoneNearLearnsFromAKill(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = owner(ctx);
		CompanionEntity near = companion(ctx, player);
		CompanionEntity down = companion(ctx, player);
		down.setDownedTicks(200);
		Husk husk = ctx.spawn(EntityType.HUSK, new BlockPos(5, 1, 5));
		husk.setNoAi(true);
		husk.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().playerAttack(player), 1000.0f);
		ctx.assertTrue(near.getXp() == CompanionExperience.MONSTER, "a monster: " + near.getXp());
		ctx.assertTrue(down.getXp() == 0, "not while knocked out");

		Husk unfought = ctx.spawn(EntityType.HUSK, new BlockPos(6, 1, 5));
		unfought.setNoAi(true);
		unfought.hurtServer(ctx.getLevel(), ctx.getLevel().damageSources().lava(), 1000.0f);
		ctx.assertTrue(near.getXp() == CompanionExperience.MONSTER, "nothing for what nobody fought");

		CompanionExperience.dungeonCleared(ctx.getLevel(), List.of(player));
		ctx.assertTrue(near.getCompanionLevel() > 1, "a cleared dungeon is worth levels early on");
		ctx.succeed();
	}
}
