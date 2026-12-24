package com.delversrealm.test;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.Immunity;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.RealmWeapons;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** The monsters of a dungeon are proof against its traps, and against what its theme is about. */
public class ImmunityTests {
	/** Which immunity the monsters of a theme have, or null. */
	private static Immunity of(DungeonTheme theme) {
		return switch (theme) {
			case RUINS -> Immunity.BINDING;
			case EMBER -> Immunity.BURNING;
			case CRYSTAL -> Immunity.LAUNCH;
			case OCEAN -> Immunity.WATER;
			case STORM -> Immunity.LIGHTNING;
			default -> null;
		};
	}

	@GameTest
	public void everyMonsterAndBossHasTheImmunityOfItsDungeon(GameTestHelper ctx) {
		for (DungeonTheme theme : DungeonTheme.ORDINARY) {
			for (EnemyRole role : EnemyRole.values()) {
				for (var type : BuiltInRegistries.ENTITY_TYPE.get(role.tag(theme)).orElseThrow()) {
					var monster = type.value().create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
					for (Immunity immunity : Immunity.values()) {
						ctx.assertTrue(immunity.covers(monster) == (immunity == of(theme)), immunity + " of " + type.value().getDescriptionId());
					}
				}
			}
		}
		ctx.succeed();
	}

	private static <T extends Mob> T still(GameTestHelper ctx, EntityType<T> type, int x, int z) {
		T mob = ctx.spawn(type, new BlockPos(x, 1, z));
		mob.setNoAi(true);
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		mob.setHealth(200);
		return mob;
	}

	@GameTest(maxTicks = 80)
	public void themesCannotBeTurnedAgainstTheirOwn(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerLevel level = ctx.getLevel();
		DungeonMonster ruins = still(ctx, ModEnemies.RUIN_SOLDIER, 1, 1);
		DungeonMonster ember = still(ctx, ModEnemies.EMBER_SOLDIER, 1, 5);
		DungeonMonster crystal = still(ctx, ModEnemies.CRYSTAL_SOLDIER, 3, 3);
		DungeonMonster ocean = still(ctx, ModEnemies.OCEAN_SOLDIER, 5, 1);
		DungeonMonster storm = still(ctx, ModEnemies.STORM_SOLDIER, 5, 5);
		DungeonMonster blood = still(ctx, ModEnemies.BLOOD_SOLDIER, 6, 3);

		var slow = new MobEffectInstance(MobEffects.SLOWNESS, 60, 3);
		ctx.assertTrue(!ruins.addEffect(slow) && !ruins.hasEffect(MobEffects.SLOWNESS), "the ruins cannot be slowed");
		ctx.assertTrue(blood.addEffect(new MobEffectInstance(slow)), "others can");

		ctx.assertTrue(ember.fireImmune() && !ruins.fireImmune(), "no fire for the fortress");
		ctx.assertTrue(!ember.hurtServer(level, level.damageSources().lava(), 4.0f), "nor lava");
		ember.igniteForSeconds(5.0f);

		for (DungeonMonster m : new DungeonMonster[] {crystal, blood}) {
			m.setOnGround(true);
			m.setDeltaMovement(0.0, 0.0, 0.0);
			m.knockback(1.0, 1.0, 0.0);
		}
		ctx.assertTrue(crystal.getDeltaMovement().lengthSqr() == 0 && blood.getDeltaMovement().lengthSqr() > 0, "nothing knocks the mausoleum about");

		ctx.assertTrue(ocean.canBreatheUnderwater() && !ocean.isPushedByFluid(), "at home in the water");
		ctx.assertTrue(blood.isPushedByFluid(), "others are carried off");

		ctx.assertTrue(!storm.hurtServer(level, level.damageSources().lightningBolt(), 4.0f), "no lightning for the storm");
		LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		storm.thunderHit(level, bolt);
		ctx.assertTrue(storm.getHealth() == storm.getMaxHealth() && !storm.isOnFire(), "not from the sky either");
		storm.invulnerableTime = 0;
		ctx.assertTrue(storm.hurtServer(level, level.damageSources().generic(), 2.0f), "a plain blow still counts");

		ctx.runAfterDelay(5, () -> {
			ctx.assertTrue(!ember.isOnFire() && ember.getHealth() == ember.getMaxHealth(), "does not burn");
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void theThunderSwordsLightningPassesOverTheStormsOwn(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		ServerPlayer player = PerkTests.owner(ctx);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.THUNDER_SWORD));
		Mob struck = PerkTests.husk(ctx, 3, 3, 200);
		Mob husk = PerkTests.husk(ctx, 4, 3, 200);
		Mob storm = still(ctx, ModEnemies.STORM_SOLDIER, 3, 4);
		ctx.runAfterDelay(2, () -> {
			for (int i = 0; i < RealmWeapons.THUNDER_HITS; i++) {
				RealmWeapons.onHit(player, struck, true);
			}
			ctx.assertTrue(husk.getHealth() < husk.getMaxHealth(), "it jumps to others");
			ctx.assertTrue(storm.getHealth() == storm.getMaxHealth(), "but not to those of the storm");
			player.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void trapsLeaveTheMonstersOfADungeonAlone(GameTestHelper ctx) {
		EquipmentTests.floor(ctx);
		DungeonMonster monster = still(ctx, ModEnemies.RUIN_SOLDIER, 2, 2);
		Mob hired = PerkTests.husk(ctx, 5, 2, 200); // any mob that a fight has raised
		hired.addTag(DungeonFight.TAG);
		Mob stray = PerkTests.husk(ctx, 2, 5, 200);
		DungeonMonster sprayed = still(ctx, ModEnemies.RUIN_SOLDIER, 5, 5);
		for (BlockPos at : new BlockPos[] {new BlockPos(2, 0, 2), new BlockPos(5, 0, 2), new BlockPos(2, 0, 5)}) { // about to come out
			ctx.setBlock(at, ModBlocks.SPIKE_TRAP.defaultBlockState().setValue(DungeonTrapBlock.ARMED, true).setValue(DungeonTrapBlock.PHASE, 1));
			ctx.getLevel().scheduleTick(ctx.absolutePos(at), ModBlocks.SPIKE_TRAP, 2);
		}
		ctx.setBlock(new BlockPos(5, 0, 5), ModBlocks.FLAME_VENT);
		ctx.runAfterDelay(6, () -> {
			ctx.assertTrue(stray.getHealth() < stray.getMaxHealth(), "others are hurt");
			ctx.assertTrue(monster.getHealth() == monster.getMaxHealth(), "not the monster");
			ctx.assertTrue(hired.getHealth() == hired.getMaxHealth(), "nor who fights for the dungeon");
		});
		ctx.runAfterDelay(DungeonTrapBlock.Vent.CYCLE * 2, () -> {
			ctx.assertTrue(sprayed.getHealth() == sprayed.getMaxHealth() && !sprayed.isOnFire(), "no flames either: " + sprayed.getHealth());
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void dartsFlyPastTheMonsters(GameTestHelper ctx) {
		BlockPos plate = new BlockPos(4, 1, 4);
		for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 7, 1, 7)) {
			ctx.setBlock(pos, Blocks.STONE);
		}
		ctx.setBlock(plate, ModBlocks.RUNE_PLATE);
		ctx.setBlock(plate.above(2).west(3), ModBlocks.DART_TRAP.defaultBlockState().setValue(DungeonTrapBlock.Darts.FACING, Direction.EAST));
		DungeonMonster monster = ctx.spawn(ModEnemies.RUIN_SOLDIER, new BlockPos(3, 2, 4));
		monster.setNoAi(true);
		monster.getAttribute(Attributes.SCALE).setBaseValue(1.5); // tall enough to be in the way
		Mob behind = ctx.spawn(EntityType.HUSK, new BlockPos(6, 2, 4));
		behind.setNoAi(true);
		ctx.runAfterDelay(2, () -> {
			ServerPlayer player = ctx.makeMockServerPlayerInLevel();
			BlockPos abs = ctx.absolutePos(plate);
			var state = ctx.getLevel().getBlockState(abs);
			state.getBlock().stepOn(ctx.getLevel(), abs, state, player);
			player.discard();
		});
		ctx.runAfterDelay(30, () -> {
			ctx.assertTrue(monster.getHealth() == monster.getMaxHealth(), "the monster is let be");
			ctx.assertTrue(behind.getHealth() < behind.getMaxHealth(), "whoever is behind it is hit: " + behind.getHealth());
			ctx.succeed();
		});
	}
}
