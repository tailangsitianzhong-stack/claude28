package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.enemy.Acolyte;
import com.delversrealm.enemy.Archer;
import com.delversrealm.enemy.Brawler;
import com.delversrealm.enemy.Bulwark;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.GlassShard;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.Overseer;
import com.delversrealm.sound.ModSounds;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/** The fifteen of the three dungeons of the abyss. */
public class AbyssDungeonFoesTests {
	private static void heal(ServerPlayer player) {
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.clearFire();
		player.setDeltaMovement(0.0, 0.0, 0.0);
	}

	@GameTest
	public void theThreeDungeonsAreHeldByTheirOwn(GameTestHelper ctx) {
		EntityType<?>[][] expected = {
				{ModEnemies.GAOL_WARDER, ModEnemies.GAOL_ARBALIST, ModEnemies.GAOL_BRUTE, ModEnemies.GAOL_CHAPLAIN, ModEnemies.GAOL_CAPTAIN, ModEnemies.GAOLER_KING},
				{ModEnemies.GLASS_TEMPLAR, ModEnemies.PRISM_CANTOR, ModEnemies.ROSE_COLOSSUS, ModEnemies.CANDLE_DEACON, ModEnemies.CENSER_CANON, ModEnemies.JUDGMENT_ARCHBISHOP},
				{ModEnemies.MASKED_DUELIST, ModEnemies.SILHOUETTE_ARCHER, ModEnemies.FALLEN_CHANDELIER, ModEnemies.DIRGE_FIDDLER, ModEnemies.MIRROR_MARCHIONESS, ModEnemies.LIGHT_EATER}};
		DungeonTheme[] themes = {DungeonTheme.GAOL, DungeonTheme.CATHEDRAL, DungeonTheme.PALACE};
		EnemyRole[] roles = {EnemyRole.FRONT, EnemyRole.RANGED, EnemyRole.HEAVY, EnemyRole.SUPPORT, EnemyRole.GUARDIAN, EnemyRole.BOSS};
		for (int t = 0; t < themes.length; t++) {
			for (int i = 0; i < roles.length; i++) {
				for (int n = 0; n < 8; n++) {
					EntityType<?> picked = roles[i].pick(themes[t], ctx.getLevel().getRandom());
					ctx.assertTrue(picked == expected[t][i], themes[t] + " " + roles[i] + " is " + picked);
				}
			}
		}
		ctx.succeed();
	}

	/** None of them, and none of the three masters, is left with the sounds of the game. */
	@GameTest
	public void allOfThemHaveSoundsOfTheirOwn(GameTestHelper ctx) {
		List<String> cues = new java.util.ArrayList<>();
		for (String family : List.of("iron", "iron_big", "glass", "glass_big", "shade", "shade_big")) {
			for (String what : List.of("idle", "hurt", "death", "attack.tell", "attack.blow")) {
				cues.add(family + "." + what);
			}
		}
		for (String archer : List.of("gaol_arbalist", "prism_cantor", "silhouette_archer")) {
			cues.add(archer + ".shoot.tell");
			cues.add(archer + ".shoot.blow");
		}
		for (String healer : List.of("gaol_chaplain", "candle_deacon", "dirge_fiddler")) {
			cues.add(healer + ".heal.tell");
			cues.add(healer + ".heal.blow");
		}
		for (String heavy : List.of("gaol_brute", "rose_colossus", "fallen_chandelier")) {
			cues.add(heavy + ".slam.tell");
			cues.add(heavy + ".slam.blow");
		}
		for (String guardian : List.of("gaol_captain.chain", "censer_canon.incense", "mirror_marchioness.reflect")) {
			String who = guardian.substring(0, guardian.indexOf('.'));
			cues.addAll(List.of(who + ".swing.tell", who + ".swing.blow", guardian + ".tell", guardian + ".blow"));
		}
		for (String boss : List.of("gaoler_king", "judgment_archbishop", "light_eater")) {
			cues.addAll(List.of(boss + ".idle", boss + ".hurt", boss + ".death", boss + ".attack.tell", boss + ".attack.blow", boss + ".slam.blow"));
		}
		cues.addAll(List.of("gaoler_hand.slam.tell", "gaoler_hand.grab.tell", "gaoler_hand.sweep.tell", "gaoler_hand.death",
				"gaol_eye.charge.tell", "gaol_eye.fire.blow", "glass_shard.hit"));
		for (String cue : cues) {
			ctx.assertTrue(ModSounds.find("monster." + cue) != null, "no sound " + cue);
		}
		for (EntityType<?> hand : List.of(ModEnemies.GAOLER_HAND_RIGHT, ModEnemies.GAOLER_HAND_LEFT)) {
			ctx.assertTrue(BuiltInRegistries.ENTITY_TYPE.getKey(hand).getPath().startsWith("gaoler_hand_"), "a hand");
		}
		ctx.succeed();
	}

	/** The three swords and the three great ones, one after the other: nothing before the blow, a hit at it. */
	@GameTest(maxTicks = 200)
	public void theyHitAtTheirOwnMoment(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		List<EntityType<? extends Brawler>> types = List.of(ModEnemies.GAOL_WARDER, ModEnemies.GLASS_TEMPLAR, ModEnemies.MASKED_DUELIST,
				ModEnemies.GAOL_BRUTE, ModEnemies.ROSE_COLOSSUS, ModEnemies.FALLEN_CHANDELIER);
		int[] blows = {8, 8, 8, 12, 12, 12};
		for (int i = 0; i < types.size(); i++) {
			int n = i;
			int start = 1 + i * 30;
			Brawler[] mob = new Brawler[1];
			ctx.runAfterDelay(start, () -> {
				heal(player);
				place(ctx, player, 3.5, 4.0);
				mob[0] = monster(ctx, types.get(n), 3.5, n < 3 ? 2.8 : 2.0, false);
				mob[0].attack();
			});
			ctx.runAfterDelay(start + blows[i] - 2, () -> ctx.assertTrue(!hurt(player), n + ": too early"));
			ctx.runAfterDelay(start + blows[i] + 2, () -> {
				ctx.assertTrue(hurt(player), n + ": no hit");
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(190, ctx::succeed);
	}

	/** Their great blows to the floor hit whoever stands on it and spare whoever is in the air. */
	@GameTest(maxTicks = 220)
	public void theGreatOnesBlowsCanBeJumped(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.5);
		List<EntityType<Bulwark>> types = List.of(ModEnemies.GAOL_BRUTE, ModEnemies.ROSE_COLOSSUS, ModEnemies.FALLEN_CHANDELIER);
		for (int i = 0; i < types.size(); i++) {
			for (int jumps = 0; jumps < 2; jumps++) {
				int n = i;
				boolean up = jumps == 1;
				int start = 1 + (i * 2 + jumps) * 34;
				Bulwark[] mob = new Bulwark[1];
				ctx.runAfterDelay(start, () -> {
					heal(player);
					place(ctx, player, 3.5, 4.5);
					mob[0] = monster(ctx, types.get(n), 3.5, 2.0, false);
					mob[0].brace();
				});
				ctx.runAfterDelay(start + 22, () -> {
					ctx.assertTrue(!hurt(player), n + ": too early");
					player.setOnGround(!up);
				});
				ctx.runAfterDelay(start + 27, () -> {
					ctx.assertTrue(hurt(player) != up, n + (up ? ": hit in the air" : ": missed"));
					mob[0].discard();
				});
			}
		}
		ctx.runAfterDelay(210, ctx::succeed);
	}

	@GameTest(maxTicks = 100)
	public void theCrossbowAndTheShadowBowShootArrows(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		List<EntityType<Archer>> types = List.of(ModEnemies.GAOL_ARBALIST, ModEnemies.SILHOUETTE_ARCHER);
		for (int i = 0; i < types.size(); i++) {
			int n = i;
			int start = 1 + i * 45;
			Archer[] mob = new Archer[1];
			ctx.runAfterDelay(start, () -> {
				heal(player);
				mob[0] = monster(ctx, types.get(n), 3.5, 0.5, false);
				mob[0].setTarget(player);
				mob[0].draw();
			});
			ctx.runAfterDelay(start + 18, () -> ctx.assertTrue(arrows(ctx, mob[0]).isEmpty(), n + ": still drawing"));
			ctx.runAfterDelay(start + 35, () -> {
				ctx.assertTrue(hurt(player) || !arrows(ctx, mob[0]).isEmpty(), n + ": no arrow");
				arrows(ctx, mob[0]).forEach(AbstractArrow::discard);
				mob[0].discard();
			});
		}
		ctx.runAfterDelay(92, ctx::succeed);
	}

	private static List<AbstractArrow> arrows(GameTestHelper ctx, Archer archer) {
		return ctx.getLevel().getEntitiesOfClass(AbstractArrow.class, archer.getBoundingBox().inflate(10.0), a -> a.getOwner() == archer);
	}

	@GameTest(maxTicks = 60)
	public void theCantorsSplinterFliesToItsMark(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		Archer cantor = monster(ctx, ModEnemies.PRISM_CANTOR, 3.5, 0.5, false);
		cantor.setTarget(player);
		cantor.draw();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(player), "still singing"));
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(hurt(player), "the splinter");
			cantor.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theCaptainsChainDragsToHim(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		Overseer captain = monster(ctx, ModEnemies.GAOL_CAPTAIN, 3.5, 0.5, false);
		captain.unleash();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(player) && captain.chain() == null, "still whirling"));
		ctx.runAfterDelay(23, () -> {
			ctx.assertTrue(hurt(player), "caught");
			ctx.assertTrue(captain.chain() != null, "the chain is out");
			ctx.assertTrue(player.getDeltaMovement().z < -0.2, "dragged towards him");
		});
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(captain.chain() == null, "the chain is in again");
			captain.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theCanonsCenserScattersFire(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 4.0);
		Overseer canon = monster(ctx, ModEnemies.CENSER_CANON, 3.5, 0.5, false);
		canon.unleash();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(player), "still swinging it"));
		ctx.runAfterDelay(23, () -> {
			ctx.assertTrue(hurt(player) && player.isOnFire(), "burned");
			canon.discard();
			player.clearFire();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 60)
	public void theMarchionessesMirrorThrowsItsPieces(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 7.0);
		Overseer lady = monster(ctx, ModEnemies.MIRROR_MARCHIONESS, 3.5, 0.5, false);
		lady.setTarget(player);
		lady.unleash();
		ctx.runAfterDelay(18, () -> ctx.assertTrue(!hurt(player), "still holding it up"));
		ctx.runAfterDelay(22, () -> {
			int flying = ctx.getLevel().getEntitiesOfClass(GlassShard.class, lady.getBoundingBox().inflate(9.0), s -> s.getOwner() == lady).size();
			ctx.assertTrue(flying >= 4, "pieces in the air: " + flying);
		});
		ctx.runAfterDelay(34, () -> {
			ctx.assertTrue(hurt(player), "hit by one");
			lady.discard();
			ctx.succeed();
		});
	}

	/** Whoever stands behind the marchioness is cut as she turns; the captain only cuts ahead. */
	@GameTest(maxTicks = 80)
	public void onlyTheMarchionessCutsBehindHer(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, 3.5, 1.5);
		Overseer[] mob = new Overseer[1];
		ctx.runAfterDelay(1, () -> {
			mob[0] = monster(ctx, ModEnemies.GAOL_CAPTAIN, 3.5, 4.0, false);
			mob[0].cut();
		});
		ctx.runAfterDelay(20, () -> {
			ctx.assertTrue(!hurt(player), "behind the captain");
			mob[0].discard();
		});
		ctx.runAfterDelay(30, () -> {
			mob[0] = monster(ctx, ModEnemies.MIRROR_MARCHIONESS, 3.5, 4.0, false);
			mob[0].cut();
		});
		ctx.runAfterDelay(49, () -> {
			ctx.assertTrue(hurt(player), "behind the marchioness");
			mob[0].discard();
			ctx.succeed();
		});
	}

	/** The dungeon makes a healer swing when it heals: each of the three shows it. */
	@GameTest
	public void theirHealersShowThatTheyHeal(GameTestHelper ctx) {
		floor(ctx);
		for (EntityType<Acolyte> type : List.of(ModEnemies.GAOL_CHAPLAIN, ModEnemies.CANDLE_DEACON, ModEnemies.DIRGE_FIDDLER)) {
			Acolyte healer = monster(ctx, type, 3.5, 3.5, false);
			healer.swing(InteractionHand.MAIN_HAND);
			ctx.assertTrue(healer.shownAction() == Action.HEAL, "heal: " + healer.shownAction());
			healer.discard();
		}
		ctx.succeed();
	}
}
