package com.delversrealm.test;

import static com.delversrealm.test.EquipmentTests.floor;
import static com.delversrealm.test.MonsterTests.hurt;
import static com.delversrealm.test.MonsterTests.monster;
import static com.delversrealm.test.MonsterTests.place;
import static com.delversrealm.test.MonsterTests.player;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonLayout;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.FirePlace;
import com.delversrealm.dungeon.HolyFires;
import com.delversrealm.enemy.Boss;
import com.delversrealm.enemy.ChainLattice;
import com.delversrealm.enemy.DungeonMonster;
import com.delversrealm.enemy.DungeonMonster.Action;
import com.delversrealm.enemy.JudgmentArchbishop;
import com.delversrealm.enemy.LightEater;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.enemy.ShadowHand;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.InfusionMenu;
import com.delversrealm.storage.ModComponents;
import com.delversrealm.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/** The abyssal key and the harder dungeons it opens, and what only their masters do. What souls make of arms and armour is in {@link SunUpgradeTests}. */
public class AbyssalTests {
	private static ItemStack abyssalKey() {
		ItemStack key = new ItemStack(ModItems.ABYSS_DUNGEON_KEY);
		while (Infusion.pour(key)) {
		}
		return key;
	}

	@GameTest
	public void fiveSoulsMakeAKeyAbyssal(GameTestHelper ctx) {
		ItemStack key = new ItemStack(ModItems.ABYSS_DUNGEON_KEY);
		ctx.assertTrue(Infusion.of(key) == Infusion.ABYSS && Infusion.cost(key) == 5, "takes five souls");
		for (int i = 1; i <= 5; i++) {
			ctx.assertTrue(!InfusedKey.is(key) && Infusion.pour(key), "soul " + i);
		}
		ctx.assertTrue(InfusedKey.is(key) && key.has(ModComponents.ABYSSAL) && !key.has(ModComponents.SUNLIT) && !Infusion.pour(key) && key.getMaxStackSize() == 1, "abyssal, and one at a time");
		ctx.assertTrue(key.get(DataComponents.LORE).lines().size() == 4, "says what it is for and names the three");
		ctx.succeed();
	}

	/** Each key learns only of the dungeons it is for, and in the end the abyssal one becomes another. */
	@GameTest
	public void theThirdConquestTurnsTheKeyIntoAnother(GameTestHelper ctx) {
		ServerPlayer player = player(ctx, 3.5, 3.5);
		ItemStack sunlit = new ItemStack(ModItems.FORGOTTEN_DUNGEON_KEY);
		while (Infusion.pour(sunlit)) {
		}
		player.getInventory().setItem(3, sunlit);
		player.getInventory().setItem(4, abyssalKey());
		InfusedKey.conquer(player, DungeonTheme.GAOL);
		InfusedKey.conquer(player, DungeonTheme.GAOL);
		InfusedKey.conquer(player, DungeonTheme.PALACE);
		ctx.assertTrue(InfusedKey.conquered(player.getInventory().getItem(4)).size() == 2 && InfusedKey.conquered(player.getInventory().getItem(3)).isEmpty(), "two of them, and the other key knows nothing of it");
		InfusedKey.conquer(player, DungeonTheme.TOMB);
		ctx.assertTrue(InfusedKey.conquered(player.getInventory().getItem(3)).equals(List.of("tomb")) && InfusedKey.conquered(player.getInventory().getItem(4)).size() == 2, "nor this one of those");
		InfusedKey.conquer(player, DungeonTheme.CATHEDRAL);
		ctx.assertTrue(player.getInventory().getItem(4).is(ModItems.SEALED_KEY) && player.getInventory().countItem(ModItems.ABYSS_DUNGEON_KEY) == 0, "another key: " + player.getInventory().getItem(4));
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void theHarderDungeonsAreTheSameButHarder(GameTestHelper ctx) {
		for (DungeonTheme theme : new DungeonTheme[] {DungeonTheme.GAOL, DungeonTheme.CATHEDRAL, DungeonTheme.PALACE}) {
			DungeonLayout plain = DungeonLayout.deep(42, theme);
			DungeonLayout harder = DungeonLayout.deep(42, theme, true);
			ctx.assertTrue(harder.rooms.equals(plain.rooms) && plain.infusion == null && harder.infusion == Infusion.ABYSS, "the same rooms");
			ctx.assertTrue(Math.abs(harder.toughness() / plain.toughness() - 1.4) < 0.001 && Math.abs(harder.force() / plain.force() - 1.25) < 0.001, "harder monsters: " + harder.toughness() + ", " + harder.force());
			String chest = "chests/dungeon_reward_" + theme.id + "_abyssal";
			LootTable table = ctx.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DelversRealm.id(chest)));
			ctx.assertTrue(table != LootTable.EMPTY, "a chest of its own: " + chest);
		}
		ctx.succeed();
	}

	/** Each altar takes only what is for it. */
	@GameTest
	public void theAbyssAltarPoursSouls(GameTestHelper ctx) {
		floor(ctx);
		BlockPos at = new BlockPos(2, 1, 2);
		ctx.setBlock(at, ModBlocks.ABYSS_ALTAR);
		BlockPos abs = ctx.absolutePos(at);
		ServerPlayer player = player(ctx, 3.5, 2.5);
		InfusionMenu menu = new InfusionMenu(1, player.getInventory(), ContainerLevelAccess.create(ctx.getLevel(), abs), Infusion.ABYSS);
		InfusionMenu sun = new InfusionMenu(2, player.getInventory(), ContainerLevelAccess.create(ctx.getLevel(), abs), Infusion.SUN);
		ItemStack axe = new ItemStack(ModItems.WITHERED_KING_AXE);
		ctx.assertTrue(menu.stillValid(player) && !sun.stillValid(player), "at this altar");
		ctx.assertTrue(menu.getSlot(0).mayPlace(axe) && !menu.getSlot(0).mayPlace(new ItemStack(ModItems.MIST_LONGBOW)) && !sun.getSlot(0).mayPlace(axe), "only what is for it");
		menu.getSlot(0).set(axe);
		player.getInventory().setItem(0, new ItemStack(ModItems.SUN_SHARD, 9));
		ctx.assertTrue(!menu.clickMenuButton(player, InfusionMenu.POUR), "it does not take the sun");
		player.getInventory().setItem(1, new ItemStack(ModItems.ABYSS_SOUL, 9));
		int poured = 0;
		while (menu.clickMenuButton(player, InfusionMenu.POUR)) {
			poured++;
		}
		ctx.assertTrue(poured == 8 && menu.piece().has(ModComponents.ABYSSAL) && Infusion.ABYSS.carried(player) == 1 && Infusion.SUN.carried(player) == 9, "eight souls: " + poured);
		player.discard();
		ctx.succeed();
	}

	@GameTest
	public void theAbyssAltarIsMadeOnACraftingTable(GameTestHelper ctx) {
		List<ItemStack> grid = new ArrayList<>();
		for (char place : " S AGA A ".toCharArray()) {
			Item item = place == 'S' ? ModItems.ABYSS_SOUL : place == 'A' ? ModItems.ABYSS_SHARD : place == 'G' ? Items.CRYING_OBSIDIAN : Items.AIR;
			grid.add(new ItemStack(item));
		}
		CraftingInput input = CraftingInput.of(3, 3, grid);
		ItemStack made = ctx.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, ctx.getLevel()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
		ctx.assertTrue(made.is(ModBlocks.ABYSS_ALTAR.asItem()), "the altar: " + made);
		ctx.succeed();
	}

	// ------------------------------------------------------------------ what only their masters do

	private static Boss master(GameTestHelper ctx, EntityType<? extends Boss> type, double x, double z, boolean ai) {
		Boss boss = (Boss) monster(ctx, type, x, z, ai);
		boss.infuse(Infusion.ABYSS);
		return boss;
	}

	private static <T extends Entity> List<T> from(GameTestHelper ctx, Class<T> what, Boss boss) {
		return ctx.getLevel().getEntitiesOfClass(what, boss.getBoundingBox().inflate(16.0));
	}

	private static void walls(GameTestHelper ctx) {
		floor(ctx);
		for (int i = 0; i < 8; i++) {
			for (int y = 1; y <= 5; y++) {
				for (int[] at : new int[][] {{i, 0}, {i, 7}, {0, i}, {7, i}}) {
					ctx.setBlock(at[0], y, at[1], Blocks.STONE);
				}
			}
		}
	}

	private static void again(GameTestHelper ctx, ServerPlayer player, double x, double z) {
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.invulnerableTime = 0;
		place(ctx, player, x, z);
	}

	/** Who stands inside of a square is safe, until the lines have moved. */
	@GameTest(maxTicks = 120, environment = "delversrealm-test:abyssal_lattice")
	public void theChainsComeAlongTheLines(GameTestHelper ctx) {
		floor(ctx);
		Boss king = master(ctx, ModEnemies.GAOLER_KING, 2.5, 2.5, false);
		ServerPlayer inside = player(ctx, 4.5, 4.5);
		ServerPlayer onLine = player(ctx, 6.5, 6.5);
		king.infusedAttack();
		ctx.runAfterDelay(6, () -> ctx.assertTrue(from(ctx, ChainLattice.class, king).size() == 1 && from(ctx, ChainLattice.class, king).get(0).beside(onLine.position()) < 0.1, "marked under one of them"));
		ctx.runAfterDelay(28, () -> ctx.assertTrue(!hurt(inside) && !hurt(onLine), "only marked so far"));
		ctx.runAfterDelay(37, () -> {
			ctx.assertTrue(!hurt(inside) && hurt(onLine) && onLine.hasEffect(MobEffects.SLOWNESS), "along the lines: " + inside.getHealth() + ", " + onLine.getHealth());
			again(ctx, onLine, 6.5, 6.5);
		});
		ctx.runAfterDelay(61, () -> ctx.assertTrue(hurt(inside) && !hurt(onLine), "the other way round: " + inside.getHealth() + ", " + onLine.getHealth()));
		ctx.runAfterDelay(82, () -> {
			ctx.assertTrue(from(ctx, ChainLattice.class, king).isEmpty() && !king.busy(), "nothing left");
			king.discard();
			inside.discard();
			onLine.discard();
			ctx.succeed();
		});
	}

	/** Who stands in a ray is burnt as soon as there is one, who stands between two only when it gets there, and who goes along with it not at all. */
	@GameTest(maxTicks = 140, environment = "delversrealm-test:abyssal_cross")
	public void theCrossTurnsAllAround(GameTestHelper ctx) {
		walls(ctx);
		var bishop = (JudgmentArchbishop) master(ctx, ModEnemies.JUDGMENT_ARCHBISHOP, 3.5, 3.5, false);
		ServerPlayer before = player(ctx, 3.5, 6.0);
		ServerPlayer between = player(ctx, 5.5, 5.5);
		ServerPlayer along = player(ctx, 1.5, 1.5);
		bishop.infusedAttack();
		for (int t = 1; t < 99; t++) {
			int now = t;
			ctx.runAfterDelay(t, () -> {
				var one = bishop.cross(2, now)[1].subtract(bishop.position()).multiply(1.0, 0.0, 1.0).normalize().yRot((float) Math.toRadians(45.0)).scale(2.6);
				along.snapTo(bishop.getX() + one.x, bishop.getY(), bishop.getZ() + one.z);
			});
		}
		ctx.runAfterDelay(21, () -> ctx.assertTrue(!hurt(before), "only lines so far"));
		ctx.runAfterDelay(30, () -> ctx.assertTrue(hurt(before) && !hurt(between), "where they start: " + before.getHealth() + ", " + between.getHealth()));
		ctx.runAfterDelay(80, () -> ctx.assertTrue(hurt(between), "and then round"));
		ctx.runAfterDelay(104, () -> {
			ctx.assertTrue(!hurt(along) && !bishop.busy(), "with it: " + along.getHealth());
			bishop.discard();
			List.of(before, between, along).forEach(ServerPlayer::discard);
			ctx.succeed();
		});
	}

	/** In the last phase it stands still for a moment and turns back. */
	@GameTest
	public void theCrossTurnsBackInTheEnd(GameTestHelper ctx) {
		var bishop = (JudgmentArchbishop) master(ctx, ModEnemies.JUDGMENT_ARCHBISHOP, 3.5, 3.5, false);
		for (int phase = 1; phase <= 3; phase += 2) {
			bishop.onDungeonPhase(phase);
			bishop.infusedAttack();
			double middle = turned(bishop, 58.0);
			double end = turned(bishop, 88.0);
			ctx.assertTrue(turned(bishop, 24.0) < 0.1 && middle > 30.0 && middle < 40.0, "to one side: " + middle);
			ctx.assertTrue(phase == 1 ? end > 65.0 && end < 80.0 : end < 20.0, "phase " + phase + " ends at " + end);
		}
		bishop.discard();
		ctx.succeed();
	}

	/** How far the first ray is from straight ahead. */
	private static double turned(JudgmentArchbishop bishop, double ticks) {
		Vec3 ray = bishop.cross(0, ticks)[1].subtract(bishop.position()).multiply(1.0, 0.0, 1.0).normalize();
		return Math.toDegrees(Math.acos(Math.clamp(ray.dot(Vec3.directionFromRotation(0.0f, bishop.yBodyRot)), -1.0, 1.0)));
	}

	@GameTest(maxTicks = 120, environment = "delversrealm-test:abyssal_grasp")
	public void handsCloseWhereSomebodyStood(GameTestHelper ctx) {
		walls(ctx);
		Boss eater = master(ctx, ModEnemies.LIGHT_EATER, 1.8, 1.8, false);
		ServerPlayer stays = player(ctx, 5.0, 5.0);
		eater.infusedAttack();
		ctx.runAfterDelay(20, () -> ctx.assertTrue(from(ctx, ShadowHand.class, eater).stream().anyMatch(hand -> hand.distanceTo(stays) < 0.6f), "one below them"));
		ctx.runAfterDelay(34, () -> ctx.assertTrue(!hurt(stays), "only marked so far"));
		ctx.runAfterDelay(42, () -> ctx.assertTrue(hurt(stays), "it closes"));
		ctx.runAfterDelay(100, () -> {
			// some come up further away, outside of the walls, where nothing goes on in a test
			ctx.assertTrue(from(ctx, ShadowHand.class, eater).stream().noneMatch(hand -> hand.distanceTo(stays) < 3.0f), "they are gone");
			eater.discard();
			stays.discard();
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 100, environment = "delversrealm-test:abyssal_light")
	public void handsDoNotComeIntoTheLight(GameTestHelper ctx) {
		walls(ctx);
		HolyFires fires = LightEaterTests.fires(ctx);
		LightEater eater = (LightEater) master(ctx, ModEnemies.LIGHT_EATER, 3.5, 3.5, false);
		eater.haunts(fires);
		FirePlace stand = fires.stands().get(0);
		ServerPlayer lit = player(ctx, 3.5, 3.5);
		lit.snapTo(stand.getX(), stand.getY(), stand.getZ());
		fires.light(stand);
		eater.infusedAttack();
		ctx.onEachTick(() -> ctx.assertTrue(from(ctx, ShadowHand.class, eater).stream().noneMatch(hand -> hand.distanceTo(stand) < 0.8f && hand.tickCount > 1), "a hand in the light"));
		ctx.runAfterDelay(75, () -> {
			ctx.assertTrue(!hurt(lit), "safe in the light: " + lit.getHealth());
			lit.discard();
			LightEaterTests.end(ctx, fires, eater);
		});
	}

	/** It comes from an infused one even beside somebody who never leaves its reach, and never from any other. */
	private static void onlyInfused(GameTestHelper ctx, EntityType<? extends Boss> type, Action own) {
		walls(ctx);
		ServerPlayer player = player(ctx, 3.5, 5.5);
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1000, 4));
		Boss boss = (Boss) monster(ctx, type, 3.5, 2.5, true);
		int[] seen = new int[2];
		ctx.onEachTick(() -> {
			if (ctx.getTick() > 520) {
				return;
			}
			place(ctx, player, 3.5, 5.5);
			player.setHealth(player.getMaxHealth());
			boss.setTarget(player);
			if (ctx.getTick() == 200) {
				boss.infuse(Infusion.ABYSS);
			}
			if (boss.busy() && boss.shownAction() == own) {
				seen[ctx.getTick() > 200 ? 1 : 0]++;
			}
		});
		ctx.runAtTickTime(521, () -> {
			from(ctx, DungeonMonster.class, boss).forEach(Entity::discard);
			boss.discard();
			player.discard();
			ctx.assertTrue(seen[0] == 0 && seen[1] > 30, own + " before " + seen[0] + ", after " + seen[1]);
			ctx.succeed();
		});
	}

	@GameTest(maxTicks = 600, environment = "delversrealm-test:abyssal_king")
	public void onlyAnAbyssalKingRaisesTheLattice(GameTestHelper ctx) {
		onlyInfused(ctx, ModEnemies.GAOLER_KING, Action.LATTICE);
	}

	@GameTest(maxTicks = 600, environment = "delversrealm-test:abyssal_bishop")
	public void onlyAnAbyssalArchbishopTurnsTheCross(GameTestHelper ctx) {
		onlyInfused(ctx, ModEnemies.JUDGMENT_ARCHBISHOP, Action.CROSS);
	}

	@GameTest(maxTicks = 600, environment = "delversrealm-test:abyssal_eater")
	public void onlyAnAbyssalEaterReachesThroughTheFloor(GameTestHelper ctx) {
		onlyInfused(ctx, ModEnemies.LIGHT_EATER, Action.GRASP);
	}
}
