package com.babyoil;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The bottle and the soap, in the hand and in the air. */
public abstract class Thrown extends ThrowableItemProjectile {
	protected Thrown(EntityType<? extends Thrown> type, Level level) {
		super(type, level);
	}

	protected Thrown(EntityType<? extends Thrown> type, LivingEntity owner, Level level, ItemStack stack) {
		super(type, owner, level, stack);
	}

	protected abstract void lands(ServerLevel level, Vec3 at);

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (level() instanceof ServerLevel level && isAlive()) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.08);
			// a little away from a wall, and on the floor below whom it hits
			lands(level, hit instanceof EntityHitResult entity ? entity.getEntity().position().add(0, 0.1, 0) : hit.getLocation().subtract(getDeltaMovement().normalize().scale(0.2)));
			discard();
		}
	}

	public static final class Oil extends Thrown {
		public Oil(EntityType<? extends Oil> type, Level level) {
			super(type, level);
		}

		public Oil(Level level, LivingEntity owner, ItemStack stack) {
			super(BabyOil.THROWN_OIL, owner, level, stack);
		}

		@Override
		protected Item getDefaultItem() {
			return BabyOil.OIL;
		}

		@Override
		protected void lands(ServerLevel level, Vec3 at) {
			com.babyoil.Oil.splash(level, at, 2.6, true);
		}
	}

	public static final class Soap extends Thrown {
		public static final double WIDE = 3;

		public Soap(EntityType<? extends Soap> type, Level level) {
			super(type, level);
		}

		public Soap(Level level, LivingEntity owner, ItemStack stack) {
			super(BabyOil.THROWN_SOAP, owner, level, stack);
		}

		@Override
		protected Item getDefaultItem() {
			return BabyOil.SOAP;
		}

		@Override
		protected void onHitEntity(EntityHitResult hit) {
			super.onHitEntity(hit);
			if (level() instanceof ServerLevel level && hit.getEntity() instanceof OilGolem golem) {
				golem.hurtServer(level, damageSources().thrown(this, getOwner()), OilGolem.SOAP);
			}
		}

		@Override
		protected void lands(ServerLevel level, Vec3 at) {
			com.babyoil.Oil.wash(level, at, WIDE);
		}
	}

	private interface Maker {
		Projectile of(ServerLevel level, LivingEntity owner, ItemStack stack);
	}

	private static InteractionResult hurl(Maker maker, Item item, Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
		if (level instanceof ServerLevel server) {
			Projectile.spawnProjectileFromRotation(maker::of, server, stack, player, -4, 1.1F, 0.6F);
		}
		player.awardStat(Stats.ITEM_USED.get(item));
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	/** Put down where one points at; thrown into the air, or anywhere while sneaking. */
	public static final class OilItem extends BlockItem {
		public OilItem(Block block, Item.Properties properties) {
			super(block, properties);
		}

		@Override
		public InteractionResult useOn(UseOnContext context) {
			return context.isSecondaryUseActive() ? InteractionResult.PASS : super.useOn(context);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			return hurl(Oil::new, this, level, player, hand);
		}
	}

	public static final class SoapItem extends Item {
		public SoapItem(Item.Properties properties) {
			super(properties);
		}

		@Override
		public InteractionResult use(Level level, Player player, InteractionHand hand) {
			return hurl(Soap::new, this, level, player, hand);
		}
	}
}
