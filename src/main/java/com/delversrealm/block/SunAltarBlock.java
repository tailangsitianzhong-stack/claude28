package com.delversrealm.block;

import com.delversrealm.item.SunAltarMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The table on which sun shards are poured into arms and armour ({@link SunAltarMenu}). */
public class SunAltarBlock extends Block {
	public static final MapCodec<SunAltarBlock> CODEC = simpleCodec(SunAltarBlock::new);
	private static final VoxelShape SHAPE = Shapes.or(Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0), Block.box(4.0, 3.0, 4.0, 12.0, 10.0, 12.0),
			Block.box(1.0, 10.0, 1.0, 15.0, 13.0, 15.0));

	public SunAltarBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<SunAltarBlock> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SunAltarMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
					Component.translatable("block.delversrealm.sun_altar")));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.WAX_ON, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.9,
					pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, 0.3, 0.0);
		}
	}
}
