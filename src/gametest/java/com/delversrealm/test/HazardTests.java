package com.delversrealm.test;

import com.delversrealm.block.DungeonTrapBlock;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.dungeon.DungeonFight;
import com.delversrealm.dungeon.DungeonTheme;
import com.delversrealm.dungeon.EnemyRole;
import com.delversrealm.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Phase 3-3: traps, what is lost when falling, and the lists of enemies. Healing is tested in the real dimension. */
public class HazardTests {
	private static final BlockPos TRAP = new BlockPos(4, 1, 4);

	private static void step(GameTestHelper ctx, BlockPos pos, boolean sneaking) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setShiftKeyDown(sneaking);
		BlockPos abs = ctx.absolutePos(pos);
		BlockState state = ctx.getLevel().getBlockState(abs);
		state.getBlock().stepOn(ctx.getLevel(), abs, state, player);
		player.discard();
	}

	private static Mob victim(GameTestHelper ctx, BlockPos on) {
		Mob mob = EntityType.ZOMBIE.create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
		BlockPos abs = ctx.absolutePos(on);
		mob.snapTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
		mob.setNoAi(true);
		mob.setSilent(true);
		mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no sunburn
		ctx.getLevel().addFreshEntity(mob);
		return mob;
	}

	private static int phase(GameTestHelper ctx) {
		return ctx.getBlockState(TRAP).getValue(DungeonTrapBlock.PHASE);
	}

	@GameTest(maxTicks = 100)
	public void spikesWarnThenHurtAndGoBack(GameTestHelper ctx) {
		ctx.setBlock(TRAP, ModBlocks.SPIKE_TRAP);
		Mob victim = victim(ctx, TRAP);
		float full = victim.getHealth();
		step(ctx, TRAP, true);
		ctx.assertTrue(phase(ctx) == 0, "sneaking does not set it off");
		step(ctx, TRAP, false);
		ctx.assertTrue(phase(ctx) == 1 && victim.getHealth() == full, "a warning first");
		ctx.runAfterDelay(DungeonTrapBlock.Spikes.WARNING + 2, () -> ctx.assertTrue(phase(ctx) == 2 && victim.getHealth() < full, "spikes hurt: " + victim.getHealth()));
		ctx.runAfterDelay(60, () -> {
			ctx.assertTrue(phase(ctx) == 0, "ready again");
			ctx.succeed();
		});
	}

	@GameTest
	public void disarmedTrapsDoNothing(GameTestHelper ctx) {
		ctx.setBlock(TRAP, ModBlocks.SPIKE_TRAP);
		ctx.assertTrue(DungeonTrapBlock.disarm(ctx.getLevel(), ctx.absolutePos(TRAP)), "disarmed");
		ctx.assertTrue(!DungeonTrapBlock.disarm(ctx.getLevel(), ctx.absolutePos(TRAP)), "only once");
		step(ctx, TRAP, false);
		ctx.assertTrue(phase(ctx) == 0 && ctx.getBlockState(TRAP).is(ModBlocks.SPIKE_TRAP), "harmless, still a floor");
		ctx.succeed();
	}

	@GameTest
	public void thePlateFiresOnlyArmedDartsFacingIt(GameTestHelper ctx) {
		ctx.setBlock(TRAP, ModBlocks.RUNE_PLATE);
		BlockState dart = ModBlocks.DART_TRAP.defaultBlockState();
		ctx.setBlock(TRAP.above(2).west(3), dart.setValue(DungeonTrapBlock.Darts.FACING, Direction.EAST));
		ctx.setBlock(TRAP.above(2).east(3), dart.setValue(DungeonTrapBlock.Darts.FACING, Direction.EAST)); // looks away
		ctx.setBlock(TRAP.above(2).north(3), dart.setValue(DungeonTrapBlock.Darts.FACING, Direction.SOUTH).setValue(DungeonTrapBlock.ARMED, false));
		step(ctx, TRAP, false);
		step(ctx, TRAP, false);
		int arrows = ctx.getLevel().getEntitiesOfClass(Arrow.class, new AABB(ctx.absolutePos(TRAP)).inflate(3.5)).size();
		ctx.assertTrue(arrows == 1, "one dart, and none during the cooldown; got " + arrows);
		ctx.succeed();
	}

	@GameTest(maxTicks = 200)
	public void ventsBurnInARhythm(GameTestHelper ctx) {
		ctx.setBlock(TRAP, ModBlocks.FLAME_VENT);
		Mob victim = victim(ctx, TRAP);
		float full = victim.getHealth();
		boolean[] quiet = {false};
		ctx.onEachTick(() -> quiet[0] |= phase(ctx) == 0);
		ctx.runAfterDelay(DungeonTrapBlock.Vent.CYCLE + 20, () -> ctx.succeedWhen(() ->
				ctx.assertTrue(quiet[0] && victim.getHealth() < full, "pauses and burns; health " + victim.getHealth())));
	}

	// ---------------------------------------------------------------- falling

	private static ItemStack enchanted(GameTestHelper ctx, Item item) {
		ItemStack stack = new ItemStack(item);
		stack.enchant(ctx.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 2);
		return stack;
	}

	@GameTest
	public void fallingKeepsWhatWasBrought(GameTestHelper ctx) {
		ItemStack mySword = enchanted(ctx, Items.DIAMOND_SWORD);
		ItemStack storage = new ItemStack(ModItems.PORTABLE_STORAGE);
		List<ItemStack> brought = new ArrayList<>(List.of(mySword.copy(), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.ARROW, 20),
				new ItemStack(Items.COOKED_BEEF, 10), storage.copy()));

		mySword.setDamageValue(300); // used in the dungeon
		storage.set(DataComponents.CUSTOM_NAME, Component.literal("changed inside"));
		SimpleContainer bag = new SimpleContainer(12);
		bag.setItem(0, new ItemStack(Items.DIAMOND_SWORD)); // found: must not be mistaken for the own sword
		bag.setItem(1, mySword);
		bag.setItem(2, new ItemStack(Items.ARROW, 64)); // 20 brought, some more found
		bag.setItem(3, new ItemStack(Items.ARROW, 5));
		bag.setItem(4, new ItemStack(Items.COOKED_BEEF, 4)); // some eaten
		bag.setItem(5, new ItemStack(Items.DIAMOND, 7));
		bag.setItem(6, storage);
		bag.setItem(7, new ItemStack(ModItems.SEALED_CONTRACT)); // a companion sealed inside the dungeon
		int lost = DungeonRun.removeLoot(bag, brought);
		ctx.assertTrue(bag.getItem(0).isEmpty(), "the found sword is lost");
		ctx.assertTrue(bag.getItem(1).getDamageValue() == 300, "the own sword stays, as worn as it is");
		ctx.assertTrue(bag.countItem(Items.ARROW) == 20 && bag.countItem(Items.COOKED_BEEF) == 4, "never more than was brought");
		ctx.assertTrue(bag.getItem(5).isEmpty() && !bag.getItem(6).isEmpty(), "diamonds go, the storage stays");
		ctx.assertTrue(!bag.getItem(7).isEmpty(), "a companion is never lost as loot");
		ctx.assertTrue(lost == 1 + 49 + 7, "lost " + lost);
		ctx.assertTrue(brought.get(2).getCount() == 20, "the note of what was brought is not changed");
		ctx.succeed();
	}

	// ---------------------------------------------------------------- enemies

	@GameTest
	public void dungeonMonstersDoNotHurtEachOther(GameTestHelper ctx) {
		Mob boss = victim(ctx, TRAP);
		Mob archer = victim(ctx, TRAP.east(2));
		boss.addTag(DungeonFight.TAG);
		var source = ctx.getLevel().damageSources().mobAttack(archer);
		ctx.assertTrue(boss.hurtServer(ctx.getLevel(), source, 2.0f), "a monster from elsewhere can hurt it");
		boss.invulnerableTime = 0;
		float before = boss.getHealth();
		archer.addTag(DungeonFight.TAG);
		ctx.assertTrue(!boss.hurtServer(ctx.getLevel(), source, 2.0f) && boss.getHealth() == before, "one of its own cannot");
		boss.discard();
		archer.discard();
		ctx.succeed();
	}

	@GameTest
	public void everyRoleHasMonsters(GameTestHelper ctx) {
		for (DungeonTheme theme : DungeonTheme.values()) {
			for (EnemyRole role : EnemyRole.values()) {
				var members = BuiltInRegistries.ENTITY_TYPE.get(role.tag(theme));
				ctx.assertTrue(members.isPresent() && members.get().size() > 0, "monsters in " + role.tag(theme).location());
				members.get().forEach(type -> {
					var entity = type.value().create(ctx.getLevel(), EntitySpawnReason.TRIGGERED);
					ctx.assertTrue(entity instanceof Mob, type.getRegisteredName() + " in " + role.tag(theme).location() + " is a mob");
					entity.discard();
				});
			}
		}
		ctx.succeed();
	}
}
