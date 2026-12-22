package com.delversrealm.test;

import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionGear;
import com.delversrealm.companion.CompanionMode;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.companion.PartyLimit;
import com.delversrealm.item.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Phase 2-7: the party size limit and the companions' automatic use of their backpack. */
public class PartyAndGearTests {
	private static final BlockPos GROUND = new BlockPos(4, 0, 4);

	private static void floor(GameTestHelper ctx) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				ctx.setBlock(x, 0, z, Blocks.STONE);
			}
		}
	}

	private static ServerPlayer player(GameTestHelper ctx, GameType mode) {
		ServerPlayer player = ctx.makeMockServerPlayerInLevel();
		player.setGameMode(mode);
		BlockPos abs = ctx.absolutePos(new BlockPos(1, 1, 1));
		player.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		return player;
	}

	private static void useOnGround(GameTestHelper ctx, ServerPlayer player, ItemStack stack) {
		player.getInventory().setSelectedSlot((player.getInventory().getSelectedSlot() + 1) % 9);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ctx.absolutePos(GROUND)), Direction.UP, ctx.absolutePos(GROUND), false);
		stack.useOn(new UseOnContext(ctx.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
	}

	private static void useInAir(ServerPlayer player, ItemStack stack) {
		player.getInventory().setSelectedSlot((player.getInventory().getSelectedSlot() + 1) % 9);
		player.setItemInHand(InteractionHand.MAIN_HAND, stack);
		stack.use(player.level(), player, InteractionHand.MAIN_HAND);
	}

	private static List<CompanionEntity> companions(GameTestHelper ctx) {
		// Only this test's own 8 x 8 area: the neighbouring tests have companions too.
		return ctx.getLevel().getEntitiesOfClass(CompanionEntity.class, AABB.encapsulatingFullBlocks(ctx.absolutePos(new BlockPos(0, 0, 0)), ctx.absolutePos(new BlockPos(7, 7, 7))).deflate(0.5));
	}

	private static CompanionEntity companion(GameTestHelper ctx, ServerPlayer owner) {
		CompanionEntity c = ModEntities.COMPANION.create(ctx.getLevel(), EntitySpawnReason.MOB_SUMMONED);
		BlockPos abs = ctx.absolutePos(new BlockPos(3, 1, 3));
		c.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0.0f, 0.0f);
		c.recruit(owner);
		ctx.getLevel().addFreshEntity(c);
		return c;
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

	// ---------------------------------------------------------------- party limit

	@GameTest
	public void partyStartsAtTwoAndBlocksFurtherContracts(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		ctx.assertTrue(PartyLimit.limit(player) == 2, "starts at two");
		ItemStack third = new ItemStack(ModItems.COMPANION_CONTRACT, 3);
		useOnGround(ctx, player, third);
		useOnGround(ctx, player, third);
		ctx.assertTrue(companions(ctx).size() == 2 && third.getCount() == 1, "two recruited, one contract left");
		useOnGround(ctx, player, third);
		ctx.assertTrue(companions(ctx).size() == 2, "no third companion");
		ctx.assertTrue(third.getCount() == 1, "the contract is not used up when the party is full");
		ctx.succeed();
	}

	@GameTest
	public void charterRaisesTheLimitUpToSix(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		ItemStack charters = new ItemStack(ModItems.PARTY_CHARTER, 5);
		for (int i = 0; i < 4; i++) {
			useInAir(player, charters);
		}
		ctx.assertTrue(PartyLimit.limit(player) == 6 && charters.getCount() == 1, "four charters give six places, count=" + charters.getCount());
		useInAir(player, charters);
		ctx.assertTrue(PartyLimit.limit(player) == 6 && charters.getCount() == 1, "a fifth charter is refused and kept");
		ItemStack contracts = new ItemStack(ModItems.COMPANION_CONTRACT, 8);
		for (int i = 0; i < 8; i++) {
			useOnGround(ctx, player, contracts);
		}
		ctx.assertTrue(companions(ctx).size() == 6, "six companions, found " + companions(ctx).size());
		ctx.succeed();
	}

	@GameTest
	public void sealedCompanionsFreeAPlaceAndCreativeHasNoLimit(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		useOnGround(ctx, player, new ItemStack(ModItems.COMPANION_CONTRACT));
		useOnGround(ctx, player, new ItemStack(ModItems.COMPANION_CONTRACT));
		// a neighbouring test's companion may have wandered into this one's area
		CompanionEntity first = companions(ctx).stream().filter(c -> c.isOwnedBy(player)).findFirst().orElseThrow();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.EMPTY_CONTRACT));
		first.mobInteract(player, InteractionHand.MAIN_HAND);
		ctx.assertTrue(PartyLimit.count(player) == 1, "a sealed companion no longer counts");
		useOnGround(ctx, player, new ItemStack(ModItems.COMPANION_CONTRACT));
		ctx.assertTrue(PartyLimit.count(player) == 2, "its place can be used again");

		ServerPlayer creative = player(ctx, GameType.CREATIVE);
		for (int i = 0; i < 4; i++) {
			useOnGround(ctx, creative, new ItemStack(ModItems.COMPANION_CONTRACT));
		}
		ctx.assertTrue(PartyLimit.count(creative) == 4, "creative players ignore the limit");
		ctx.succeed();
	}

	// ---------------------------------------------------------------- automatic gear

	@GameTest
	public void heldWeaponsFromOlderVersionsGoBackToTheOwner(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		CompanionEntity c = companion(ctx, player);
		c.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
		c.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_PICKAXE));
		CompanionGear.tick(c);
		ctx.assertTrue(c.getMainHandItem().isEmpty() && c.getOffhandItem().isEmpty(), "hands emptied");
		ctx.assertTrue(player.getInventory().contains(s -> s.is(Items.DIAMOND_SWORD)) && player.getInventory().contains(s -> s.is(Items.IRON_PICKAXE)), "the owner has them");
		ctx.succeed();
	}

	@GameTest
	public void aBagThatWasLargerLosesNothing(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		CompanionEntity c = companion(ctx, player);
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(out);
		CompoundTag tag = out.buildResult();
		ListTag old = new ListTag();
		for (int i = 0; i < 12; i++) { // twelve different stacks, as an 18-slot bag could hold
			ItemStack stack = new ItemStack(Items.IRON_SWORD);
			old.add(ItemStack.CODEC.encodeStart(ctx.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow());
		}
		tag.put("CompanionBackpack", old);
		c.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), tag));
		ctx.assertTrue(c.getBackpack().countItem(Items.IRON_SWORD) == CompanionEntity.BACKPACK_SIZE, "nine stay");

		// what is still owed survives saving, then goes to the owner
		TagValueOutput again = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess());
		c.saveWithoutId(again);
		c.load(TagValueInput.create(ProblemReporter.DISCARDING, ctx.getLevel().registryAccess(), again.buildResult()));
		CompanionGear.tick(c);
		int returned = player.getInventory().countItem(Items.IRON_SWORD);
		ctx.assertTrue(returned == 3, "the other three go back to the owner, got " + returned);
		ctx.succeed();
	}

	@GameTest
	public void hurtCompanionEatsCheapFoodButNotGoldenApples(GameTestHelper ctx) {
		floor(ctx);
		ServerPlayer player = player(ctx, GameType.SURVIVAL);
		CompanionEntity c = companion(ctx, player);
		c.getBackpack().addItem(new ItemStack(Items.GOLDEN_APPLE));
		c.getBackpack().addItem(new ItemStack(Items.COOKED_BEEF, 2));
		c.getBackpack().addItem(new ItemStack(Items.APPLE, 2));
		c.setHealth(c.getMaxHealth() * 0.3f);
		float before = c.getHealth();
		ctx.assertTrue(CompanionGear.eatIfHurt(c), "eats when hurt");
		ctx.assertTrue(c.getHealth() > before, "and heals");
		ctx.assertTrue(c.getBackpack().countItem(Items.APPLE) == 1 && c.getBackpack().countItem(Items.COOKED_BEEF) == 2, "the cheapest food goes first: apple=" + c.getBackpack().countItem(Items.APPLE) + " beef=" + c.getBackpack().countItem(Items.COOKED_BEEF) + " gold=" + c.getBackpack().countItem(Items.GOLDEN_APPLE));
		ctx.assertTrue(c.getBackpack().countItem(Items.GOLDEN_APPLE) == 1, "golden apples are kept");
		c.setHealth(c.getMaxHealth());
		ctx.assertTrue(!CompanionGear.eatIfHurt(c), "no eating at full health");
		ctx.succeed();
	}
}
