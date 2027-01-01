package com.babyoil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What a village does with it: nothing else is sold, and there is no house without it. */
public final class Village {
	private static final int HOLDS = 110, FULL = 34;

	private Village() {
	}

	public static MerchantOffers sells() {
		MerchantOffers all = new MerchantOffers();
		offer(all, Items.EMERALD, 1, BabyOil.OIL, 8);
		offer(all, Items.WHEAT, 10, BabyOil.OIL, 4);
		offer(all, Items.BREAD, 1, BabyOil.OIL, 2);
		offer(all, Items.IRON_INGOT, 1, BabyOil.OIL, 6);
		offer(all, Items.DIAMOND, 1, BabyOil.OIL, 64);
		offer(all, BabyOil.OIL, 32, Items.EMERALD, 1);
		return all;
	}

	private static void offer(MerchantOffers all, ItemLike cost, int many, ItemLike gets, int count) {
		all.add(new MerchantOffer(new ItemCost(cost, many), new ItemStack(gets, count), 9999, 0, 0));
	}

	static void live(Mob mob, ServerLevel level, PlagueData data, Turned.State state) {
		if (mob instanceof IronGolem golem) {
			gives(golem, level, state);
		} else if (mob instanceof Villager villager && data.stage >= 2 && (level.getGameTime() + mob.getId() * 7L) % (long) Math.max(5, 60 / Math.max(0.1, data.speed)) == 0) {
			GlobalPos home = villager.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
			boolean inside = home != null && home.dimension() == level.dimension() && level.isLoaded(home.pos()) && level.getBlockState(home.pos()).getBlock() instanceof BedBlock && mob.getRandom().nextInt(5) > 0;
			if (inside) {
				puts(level, home.pos(), 4, FULL, true, mob.getRandom());
			} else {
				puts(level, mob.blockPosition(), 3, 3, false, mob.getRandom());
			}
		}
	}

	static void hurls(Mob from, Mob at, ServerLevel level) {
		ItemStack stack = new ItemStack(BabyOil.OIL);
		Thrown.Oil bottle = new Thrown.Oil(level, from, stack);
		throwTo(bottle, at.getX(), at.getY() + 0.3, at.getZ(), 0.8F, 1, level, stack);
		from.getLookControl().setLookAt(at, 90, 90);
		level.playSound(null, from.getX(), from.getY(), from.getZ(), SoundEvents.WITCH_THROW, SoundSource.NEUTRAL, 1, 0.8F);
	}

	/** So that it comes down there. */
	static void throwTo(Thrown.Oil bottle, double x, double y, double z, float fast, float aside, ServerLevel level, ItemStack stack) {
		double dx = x - bottle.getX(), dz = z - bottle.getZ(), flies = Math.hypot(dx, dz) / fast;
		Projectile.spawnProjectile(bottle, level, stack, b -> b.shoot(dx, y - bottle.getY() + 0.5 * 0.03 * flies * flies, dz, fast, aside));
	}

	/** One more bottle there, if there are not too many. */
	static boolean puts(ServerLevel level, BlockPos middle, int wide, int most, boolean roof, RandomSource random) {
		int there = 0;
		for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-wide, -1, -wide), middle.offset(wide, 2, wide))) {
			if (level.getBlockState(pos).is(BabyOil.BOTTLE) && ++there >= most) {
				return false;
			}
		}
		BlockState bottle = BabyOil.BOTTLE.defaultBlockState();
		for (int i = 0; i < 12; i++) {
			BlockPos pos = middle.offset(random.nextInt(2 * wide + 1) - wide, random.nextInt(3) - 1, random.nextInt(2 * wide + 1) - wide);
			BlockState below = level.getBlockState(pos.below());
			if (!level.getBlockState(pos).isAir() || level.canSeeSky(pos) == roof || !bottle.canSurvive(level, pos) || below.is(BabyOil.BOTTLE) && level.getBlockState(pos.below(2)).is(BabyOil.BOTTLE) || below.getBlock() instanceof DoorBlock
					|| !level.getEntities(null, new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
				continue;
			}
			level.setBlock(pos, bottle.setValue(BottleBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)), Block.UPDATE_ALL);
			level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.4F, 1.2F);
			return true;
		}
		return false;
	}

	/** It used to have a flower for somebody. */
	private static void gives(IronGolem golem, ServerLevel level, Turned.State state) {
		if (state.offers > 0) {
			if (--state.offers == 0) {
				golem.offerFlower(false);
				Vec3 front = Vec3.directionFromRotation(0, golem.yBodyRot);
				ItemEntity item = new ItemEntity(level, golem.getX() + front.x * 1.3, golem.getY() + 1.6, golem.getZ() + front.z * 1.3, new ItemStack(BabyOil.OIL), front.x * 0.16, 0.12, front.z * 0.16);
				item.setDefaultPickUpDelay();
				level.addFreshEntity(item);
			}
			return;
		}
		if (!level.isDarkOutside() && golem.getTarget() == null && golem.getRandom().nextInt(500) == 0 && level.getNearestPlayer(golem, 7) instanceof ServerPlayer player && !player.isSpectator()) {
			holdsOut(golem, state);
		}
	}

	public static void holdsOut(IronGolem golem, Turned.State state) {
		state.offers = HOLDS;
		golem.offerFlower(true);
	}
}
