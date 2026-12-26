package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.BellWarden;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.Bulwark;
import com.delversrealm.enemy.CogMoth;
import com.delversrealm.enemy.Leaper;
import com.delversrealm.enemy.MistOrb;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.RuinColossus;
import com.delversrealm.item.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/** The monsters of the Forgotten Ruins: where they live, what they leave, and that each of their attacks can be seen coming. */
public class WildTests {
	private static final Map<String, Set<EntityType<?>>> BIOMES = Map.of(
			"forgotten_city", Set.of(ModEnemies.MOSS_SENTINEL, ModEnemies.MOSS_ARBALIST),
			"buried_dunes", Set.of(ModEnemies.TOMB_WARRIOR, ModEnemies.SAND_ARCHER),
			"silent_mistwood", Set.of(ModEnemies.MIST_STALKER, ModEnemies.MIST_CALLER));
	/** In the Abyssal Kingdom patrols from the castle turn up everywhere. */
	private static final Map<String, Set<EntityType<?>>> ABYSS = Map.of(
			"ashen_waste", Set.of(ModEnemies.ASH_REVENANT, ModEnemies.ABYSS_SOLDIER, ModEnemies.SOULFIRE_ARCHER),
			"pale_thicket", Set.of(ModEnemies.WITHERED_WALKER, ModEnemies.ABYSS_SOLDIER, ModEnemies.SOULFIRE_ARCHER),
			"sculk_fen", Set.of(ModEnemies.MIRE_CRAWLER, ModEnemies.ABYSS_SOLDIER, ModEnemies.SOULFIRE_ARCHER));

	@GameTest
	public void everyRegionHasItsOwn(GameTestHelper ctx) {
		live(ctx, BIOMES);
		live(ctx, ABYSS);
		ctx.succeed();
	}

	private static void live(GameTestHelper ctx, Map<String, Set<EntityType<?>>> regions) {
		var biomes = ctx.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
		regions.forEach((name, own) -> {
			var spawns = biomes.getValueOrThrow(ResourceKey.create(Registries.BIOME, DelversRealm.id(name))).getMobSettings().getMobs(MobCategory.MONSTER);
			Set<EntityType<?>> there = spawns.unwrap().stream().map(w -> w.value().type()).collect(Collectors.toSet());
			ctx.assertTrue(there.size() == own.size() + 1 && there.containsAll(own) && there.contains(EntityType.ENDERMAN), name + " has " + there);
			own.forEach(type -> ctx.assertTrue(SpawnPlacements.getPlacementType(type) == SpawnPlacementTypes.ON_GROUND, type + " stands on the ground"));
		});
	}

	@GameTest
	public void theGreatOnesAlwaysLeaveShardsAndTheOthersNowAndThen(GameTestHelper ctx) {
		for (EntityType<? extends LivingEntity> type : List.of(ModEnemies.MOSS_SENTINEL, ModEnemies.MOSS_ARBALIST, ModEnemies.TOMB_WARRIOR,
				ModEnemies.SAND_ARCHER, ModEnemies.MIST_STALKER, ModEnemies.MIST_CALLER, ModEnemies.RUIN_COLOSSUS,
				ModEnemies.ABYSS_SOLDIER, ModEnemies.SOULFIRE_ARCHER, ModEnemies.ABYSS_KNIGHT, ModEnemies.ABYSS_PRIEST, ModEnemies.ABYSS_ROYAL_GUARD,
				ModEnemies.ASH_REVENANT, ModEnemies.WITHERED_WALKER, ModEnemies.MIRE_CRAWLER, ModEnemies.GEAR_FOOTMAN, ModEnemies.CLOCK_GUNNER,
				ModEnemies.WINDING_MENDER, ModEnemies.BELL_WARDEN,
				ModEnemies.PISTON_BRUTE, ModEnemies.COFFIN_GUARD, ModEnemies.RESIN_HULK)) {
			LootTable table = ctx.getLevel().getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable().orElseThrow());
			var mob = type.create(ctx.getLevel(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
			int shards = 0;
			int rolls = 200;
			for (int i = 0; i < rolls; i++) {
				var params = new LootParams.Builder(ctx.getLevel()).withParameter(LootContextParams.ORIGIN, mob.position()).withParameter(LootContextParams.THIS_ENTITY, mob)
						.withParameter(LootContextParams.DAMAGE_SOURCE, ctx.getLevel().damageSources().generic()).create(LootContextParamSets.ENTITY);
				shards += table.getRandomItems(params).stream().anyMatch(s -> s.is(ModItems.ANCIENT_SHARD) || s.is(ModItems.ABYSS_SHARD)) ? 1 : 0;
			}
			ctx.assertTrue(type == ModEnemies.RUIN_COLOSSUS || type == ModEnemies.ABYSS_ROYAL_GUARD || type == ModEnemies.BELL_WARDEN ? shards == rolls : shards > 5 && shards < 100, type + " left shards " + shards + " times");
		}
		ctx.succeed();
	}

	/** Those who walk up to one, one after the other: nothing before the blow, a hit at it, and none on who has stepped back. */
	@GameTest(maxTicks = 330)
	public void eachHitsAtItsOwnMoment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		List<EntityType<? extends Brawler>> types = List.of(ModEnemies.MOSS_SENTINEL, ModEnemies.TOMB_WARRIOR, ModEnemies.MIST_STALKER, ModEnemies.RUIN_COLOSSUS);
		int[] blows = {7, 9, 6, 13};
		double[] reach = {1.9, 2.2, 1.9, 2.8};
		for (int i = 0; i < types.size() * 2; i++) {
			int n = i / 2;
			boolean away = i % 2 == 1;
			int start = 1 + i * 38;
			Brawler[] mob = new Brawler[1];
			ctx.runAfterDelay(start, () -> {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				place(ctx, player, 3.5, 6.0);
				mob[0] = monster(ctx, types.get(n), 3.5, 6.0 - reach[n] + (away ? -0.4 : 0.2), false);
				mob[0].attack();
			});
			ctx.runAfterDelay(start + blows[n] - 2, () -> ctx.assertTrue(!hurt(player), n + ": too early"));
			ctx.runAfterDelay(start + blows[n] + 2, () -> {
				ctx.assertTrue(hurt(player) != away, n + (away ? ": hits too far" : ": no hit"));
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(315, ctx::succeed);
	}

	/** The heavy ones of the Forgotten dungeons: the fist, then what each braces for, and whom that spares. */
	@GameTest(maxTicks = 330)
	public void theHeavyOnesStrikeAndBrace(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		Bulwark[] mob = new Bulwark[1];
		record Try(EntityType<Bulwark> type, boolean brace, int blow, double ahead, double aside, boolean hits) {}
		List<Try> tries = List.of(new Try(ModEnemies.PISTON_BRUTE, false, 11, 2.3, 0.0, true), new Try(ModEnemies.PISTON_BRUTE, true, 24, 3.8, 0.0, true),
				new Try(ModEnemies.PISTON_BRUTE, true, 24, 2.6, 1.9, false), new Try(ModEnemies.COFFIN_GUARD, false, 11, 2.3, 0.0, true),
				new Try(ModEnemies.COFFIN_GUARD, true, 22, -2.6, 0.0, true), new Try(ModEnemies.RESIN_HULK, false, 12, 2.5, 0.0, true),
				new Try(ModEnemies.RESIN_HULK, true, 24, -3.2, 0.0, true), new Try(ModEnemies.RESIN_HULK, true, 24, -4.6, 0.0, false));
		for (int i = 0; i < tries.size(); i++) {
			Try one = tries.get(i);
			int n = i;
			int start = 1 + i * 38;
			ctx.runAfterDelay(start, () -> {
				player.setHealth(player.getMaxHealth());
				player.removeAllEffects();
				player.invulnerableTime = 0;
				// it looks towards +z, so that the player is so far ahead of it, or behind: both have to stay inside the room
				double z = one.ahead() > 0 ? 6.0 : 1.5;
				place(ctx, player, 3.5, z);
				player.setOnGround(true);
				mob[0] = monster(ctx, one.type(), 3.5 + one.aside(), z - one.ahead(), false);
				mob[0].setYRot(0.0f);
				mob[0].yBodyRot = 0.0f;
				if (one.brace()) {
					mob[0].brace();
				} else {
					mob[0].attack();
				}
			});
			// no client moves this player, which therefore has to be told that it stands on the floor
			ctx.runAfterDelay(start + one.blow() - 2, () -> {
				ctx.assertTrue(!hurt(player), n + ": too early");
				player.setOnGround(true);
			});
			ctx.runAfterDelay(start + one.blow() - 1, () -> player.setOnGround(true));
			ctx.runAfterDelay(start + one.blow(), () -> player.setOnGround(true));
			ctx.runAfterDelay(start + one.blow() + 2, () -> {
				ctx.assertTrue(hurt(player) == one.hits(), n + (one.hits() ? ": no hit" : ": hits where it should not") + "");
				if (one.type() == ModEnemies.RESIN_HULK && one.brace() && one.hits()) {
					ctx.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "held by the resin");
				}
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(310, ctx::succeed);
	}

	@GameTest(maxTicks = 80)
	public void theStalkerLeapsAndCutsWhereItLands(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		Leaper stalker = monster(ctx, ModEnemies.MIST_STALKER, 3.5, 1.2, false);
		double start = stalker.getZ();
		stalker.setTarget(player);
		stalker.leap();
		ctx.runAfterDelay(6, () -> ctx.assertTrue(stalker.getZ() == start, "crouches first"));
		ctx.runAfterDelay(14, () -> ctx.assertTrue(stalker.getZ() > start + 1.5 && !hurt(player), "in the air"));
		ctx.runAfterDelay(19, () -> {
			ctx.assertTrue(hurt(player), "cuts as it lands");
			ctx.assertTrue(Math.abs(player.getZ() - stalker.getZ()) > 0.7, "it stops short of its prey: " + (player.getZ() - stalker.getZ()));
			stalker.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theStalkerMissesWhoStepsAside(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.6);
		Leaper stalker = monster(ctx, ModEnemies.MIST_STALKER, 3.5, 1.2, false);
		stalker.setTarget(player);
		stalker.leap();
		ctx.runAfterDelay(10, () -> place(ctx, player, 0.6, 5.0));
		ctx.runAfterDelay(26, () -> {
			ctx.assertTrue(!hurt(player), "it lands where it aimed");
			stalker.discard();
			ctx.succeed();
		});
	}

	/** Its bolt goes where the target stood just before. */
	@GameTest(maxTicks = 80)
	public void theArbalistsBoltIsFastAndCanBeSidestepped(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 5.5, 7.0);
		ServerPlayer nimble = player(ctx, 1.5, 7.0);
		Archer one = monster(ctx, ModEnemies.MOSS_ARBALIST, 5.5, 0.8, false);
		Archer other = monster(ctx, ModEnemies.MOSS_ARBALIST, 1.5, 0.8, false);
		one.setTarget(player);
		other.setTarget(nimble);
		one.draw();
		other.draw();
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(!hurt(player) && bolts(ctx, one).isEmpty(), "still aiming");
			place(ctx, nimble, 2.9, 7.0);
		});
		ctx.runAfterDelay(29, () -> {
			ctx.assertTrue(hurt(player) && player.getMaxHealth() - player.getHealth() >= 5.0f, "a heavy bolt: " + player.getHealth());
			ctx.assertTrue(!hurt(nimble), "who steps aside at the last moment is not hit");
			one.discard();
			other.discard();
			ctx.succeed();
		});
	}

	private static List<AbstractArrow> bolts(GameTestHelper ctx, Archer from) {
		return ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, from.getBoundingBox().inflate(12.0), a -> a.getOwner() == from);
	}

	@GameTest(maxTicks = 80)
	public void theCallersMistSlowsThoseNearWhereItBursts(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		ServerPlayer beside = player(ctx, 4.7, 6.5);
		ServerPlayer behind = player(ctx, 0.5, 2.0);
		Archer caller = monster(ctx, ModEnemies.MIST_CALLER, 3.5, 0.8, false);
		caller.setTarget(player);
		caller.draw();
		ctx.runAfterDelay(16, () -> ctx.assertTrue(orbs(ctx, caller).isEmpty(), "still gathering light"));
		ctx.runAfterDelay(20, () -> ctx.assertTrue(orbs(ctx, caller).size() == 1 && !hurt(player), "a slow ball"));
		ctx.runAfterDelay(34, () -> {
			for (ServerPlayer p : List.of(player, beside)) {
				ctx.assertTrue(hurt(p) && p.hasEffect(MobEffects.SLOWNESS), "hurt and slowed");
			}
			ctx.assertTrue(!hurt(behind) && orbs(ctx, caller).isEmpty(), "and only there");
			caller.discard();
			ctx.succeed();
		});
	}

	/** Even if whoever it was thrown at stands right before the caller, behind the end of its staff. */
	@GameTest(maxTicks = 80)
	public void theCallersMistDoesNotFlyOverWhoIsClose(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 3.0);
		Archer caller = monster(ctx, ModEnemies.MIST_CALLER, 3.5, 1.8, false);
		caller.setTarget(player);
		caller.draw();
		ctx.runAfterDelay(23, () -> {
			ctx.assertTrue(hurt(player), "hit from close by");
			caller.discard();
			ctx.succeed();
		});
	}

	private static List<MistOrb> orbs(GameTestHelper ctx, Archer from) {
		return ctx.getLevel().getEntitiesOfClass(MistOrb.class, from.getBoundingBox().inflate(12.0), o -> o.getOwner() == from);
	}

	@GameTest(maxTicks = 100)
	public void theColossusCrushesACircleAndShakesTheFloorAround(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer under = player(ctx, 3.5, 3.4);
		ServerPlayer far = player(ctx, 3.5, 6.9);
		ServerPlayer jumping = player(ctx, 5.0, 6.7);
		RuinColossus colossus = monster(ctx, ModEnemies.RUIN_COLOSSUS, 3.5, 1.0, false);
		colossus.slam();
		ctx.runAfterDelay(20, () -> ctx.assertTrue(!hurt(under), "only the ring so far"));
		ctx.runAfterDelay(24, () -> {
			ctx.assertTrue(hurt(under) && !hurt(far), "crushes the circle alone");
			jumping.setOnGround(false);
		});
		for (int t = 25; t < 38; t++) {
			ctx.runAfterDelay(t, () -> jumping.setOnGround(false));
		}
		ctx.runAfterDelay(38, () -> {
			ctx.assertTrue(hurt(far) && !hurt(jumping), "the shock passes under who jumps: " + far.getHealth() + ", " + jumping.getHealth());
			ctx.assertTrue(under.getMaxHealth() - under.getHealth() > far.getMaxHealth() - far.getHealth(), "the hammer is worse than the shock");
			colossus.discard();
			ctx.succeed();
		});
	}

	/** The doors of the ruins are three blocks wide and three high. */
	@GameTest
	public void theyFitThroughTheDoors(GameTestHelper ctx) {
		AABB colossus = ModEnemies.RUIN_COLOSSUS.getDimensions().makeBoundingBox(0.0, 0.0, 0.0);
		ctx.assertTrue(colossus.getXsize() < 2.0 && colossus.getYsize() < 3.0, "the colossus");
		for (EntityType<?> type : BIOMES.values().stream().flatMap(Set::stream).toList()) {
			ctx.assertTrue(type.getWidth() < 1.0f && type.getHeight() < 2.0f, type + " walks wherever a player does");
		}
		ctx.succeed();
	}

	// ---------------------------------------------------------------- the clock tower

	@GameTest(maxTicks = 170)
	public void thoseOfTheClockTowerHitAtTheirOwnMoment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		List<EntityType<? extends Brawler>> types = List.of(ModEnemies.GEAR_FOOTMAN, ModEnemies.BELL_WARDEN);
		int[] blows = {7, 13};
		double[] reach = {1.8, 2.85};
		for (int i = 0; i < 4; i++) {
			int n = i / 2;
			boolean away = i % 2 == 1;
			int start = 1 + i * 38;
			Brawler[] mob = new Brawler[1];
			ctx.runAfterDelay(start, () -> {
				player.setHealth(player.getMaxHealth());
				player.invulnerableTime = 0;
				player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				place(ctx, player, 3.5, 6.0);
				mob[0] = monster(ctx, types.get(n), 3.5, 6.0 - reach[n] + (away ? -0.4 : 0.2), false);
				mob[0].attack();
			});
			ctx.runAfterDelay(start + blows[n] - 2, () -> ctx.assertTrue(!hurt(player), n + ": too early"));
			ctx.runAfterDelay(start + blows[n] + 2, () -> {
				ctx.assertTrue(hurt(player) != away, n + (away ? ": hits too far" : ": no hit"));
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(155, ctx::succeed);
	}

	/** The ring of sound reaches everybody on the floor and makes them slow, but passes under who is in the air. */
	@GameTest(maxTicks = 130)
	public void theBellRunsOverTheFloor(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		BellWarden warden = monster(ctx, ModEnemies.BELL_WARDEN, 3.5, 1.5, false);
		warden.toll();
		ctx.runAfterDelay(23, () -> ctx.assertTrue(!hurt(player), "not before it is struck"));
		ctx.runAfterDelay(40, () -> {
			ctx.assertTrue(hurt(player) && player.hasEffect(MobEffects.SLOWNESS), "struck by the ring: " + player.getHealth());
			player.removeAllEffects();
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			place(ctx, player, 3.5, 6.5);
			warden.toll();
		});
		for (int t = 41; t < 82; t++) {
			ctx.runAfterDelay(t, () -> player.setOnGround(false));
		}
		ctx.runAfterDelay(82, () -> {
			ctx.assertTrue(!hurt(player), "passes under who jumps");
			warden.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void theGunnerShootsWhereOneStood(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.5);
		Archer gunner = monster(ctx, ModEnemies.CLOCK_GUNNER, 3.5, 0.8, false);
		gunner.setTarget(player);
		gunner.draw();
		ctx.runAfterDelay(20, () -> ctx.assertTrue(!hurt(player), "aims first"));
		ctx.runAfterDelay(28, () -> {
			ctx.assertTrue(hurt(player), "hit by the ball");
			player.setHealth(player.getMaxHealth());
			player.invulnerableTime = 0;
			place(ctx, player, 3.5, 6.5);
		});
		ctx.runAfterDelay(34, () -> {
			gunner.setTarget(player);
			gunner.draw();
		});
		ctx.runAfterDelay(34 + 17, () -> place(ctx, player, 6.0, 6.5)); // out of the way once it has taken aim
		ctx.runAfterDelay(34 + 34, () -> {
			ctx.assertTrue(!hurt(player), "past who has stepped aside");
			gunner.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theMothDartsAndIsSoonDown(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 6.0);
		CogMoth moth = monster(ctx, ModEnemies.COG_MOTH, 3.5, 3.0, true);
		moth.snapTo(moth.position().add(0.0, 0.8, 0.0));
		moth.setTarget(player);
		moth.dive();
		ctx.runAfterDelay(5, () -> ctx.assertTrue(!hurt(player), "hovers first"));
		ctx.runAfterDelay(18, () -> {
			ctx.assertTrue(hurt(player) && player.getHealth() >= player.getMaxHealth() - 4.0f, "a light hit: " + player.getHealth());
			ctx.assertTrue(moth.isNoGravity() && moth.getY() > player.getY(), "it flies: " + moth.getY());
			ctx.assertTrue(moth.getMaxHealth() <= 10.0f, "and does not take much");
			moth.discard();
			ctx.succeed();
		});
	}
}
