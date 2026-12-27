package com.delversrealm.test;

import com.delversrealm.DelversRealm;
import com.delversrealm.dungeon.Bestiary;
import com.delversrealm.dungeon.DungeonRecord;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.ModEnemies;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** What the guide book says about the bosses is true, and it says so only about those a player has met or beaten. */
public class BestiaryTests {
	@GameTest
	public void theBookListsWhatTheyReallyLeave(GameTestHelper ctx) {
		for (Bestiary.Entry entry : Bestiary.Entry.values()) {
			LivingEntity mob = entry.type().create(ctx.getLevel(), EntitySpawnReason.LOAD);
			List<ItemStack> loot = new ArrayList<>();
			var tables = ctx.getLevel().getServer().reloadableRegistries();
			LootParams.Builder params = new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO);
			LootTable table;
			LootParams given;
			if (entry.theme == null) { // what the hidden boss leaves is handed out, not found
				ctx.assertTrue(Math.abs(DefaultAttributes.getSupplier(entry.type()).getBaseValue(Attributes.MAX_HEALTH) - entry.health) < 0.01, "health of " + entry);
				continue;
			}
			if (entry.boss) {
				String chest = entry.theme == DungeonTheme.ABYSS ? "chests/abyss_reward" : "chests/dungeon_reward_" + entry.theme.id;
				table = tables.getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id(chest)));
				given = params.create(LootContextParamSets.CHEST);
			} else {
				table = tables.getLootTable(mob.getLootTable().orElseThrow());
				given = params.withParameter(LootContextParams.THIS_ENTITY, mob)
						.withParameter(LootContextParams.DAMAGE_SOURCE, ctx.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
			}
			for (int i = 0; i < 100; i++) {
				loot.addAll(table.getRandomItems(given, i + 1L));
			}
			for (ItemStack drop : entry.drops()) {
				ctx.assertTrue(loot.stream().anyMatch(s -> s.is(drop.getItem()) && s.getCount() >= drop.getCount()), entry + " leaves " + drop);
			}
			ctx.assertTrue(Math.abs(DefaultAttributes.getSupplier(entry.type()).getBaseValue(Attributes.MAX_HEALTH) * entry.theme.toughness() - entry.health) < 0.01, "health of " + entry);
		}
		ctx.succeed();
	}

	@GameTest(maxTicks = 60)
	public void seeingOneAndBeatingItAreNoted(GameTestHelper ctx) {
		ServerPlayer near = EquipmentTests.owner(ctx);
		ServerPlayer other = EquipmentTests.owner(ctx);
		other.snapTo(near.getX() + 200.0, near.getY(), near.getZ(), 0.0f, 0.0f);
		DungeonMonster seraph = ModEnemies.RUIN_SERAPH.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		seraph.snapTo(near.getX() + 3.0, near.getY(), near.getZ() + 3.0, 0.0f, 0.0f);
		seraph.setNoAi(true);
		ctx.getLevel().addFreshEntity(seraph);
		ctx.assertTrue(!Bestiary.has(near, Bestiary.Entry.RUIN_SERAPH), "not met yet");
		ctx.runAtTickTime(30, () -> {
			ctx.assertTrue(Bestiary.has(near, Bestiary.Entry.RUIN_SERAPH) && !Bestiary.hasBeaten(near, Bestiary.Entry.RUIN_SERAPH), "met");
			seraph.kill(ctx.getLevel());
			ctx.assertTrue(Bestiary.hasBeaten(near, Bestiary.Entry.RUIN_SERAPH), "beaten");
			ctx.assertTrue(!Bestiary.has(near, Bestiary.Entry.RUIN_KNIGHT_LORD), "and nobody else");
			ctx.assertTrue(!Bestiary.has(other, Bestiary.Entry.RUIN_SERAPH), "nor by somebody far away");
			near.discard();
			other.discard();
			ctx.succeed();
		});
	}

	@GameTest
	public void dungeonsConqueredBeforeCount(GameTestHelper ctx) {
		ServerPlayer player = EquipmentTests.owner(ctx);
		DungeonRecord.win(player, DungeonTheme.EMBER);
		Bestiary.remember(player);
		for (Bestiary.Entry entry : Bestiary.Entry.values()) {
			ctx.assertTrue(Bestiary.hasBeaten(player, entry) == (entry.theme == DungeonTheme.EMBER), "known: " + entry);
		}
		player.discard();
		ctx.succeed();
	}
}
