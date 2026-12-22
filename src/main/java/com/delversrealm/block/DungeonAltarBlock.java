package com.delversrealm.block;

import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.item.ModItems;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Takes a Dungeon Key and opens the way into a new dungeon. Lit while its dungeon is open. */
public class DungeonAltarBlock extends Block {
	public static final MapCodec<DungeonAltarBlock> CODEC = simpleCodec(DungeonAltarBlock::new);
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public DungeonAltarBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
	}

	@Override
	public MapCodec<DungeonAltarBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.DUNGEON_KEY)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level instanceof ServerLevel serverLevel) {
			Optional<String> problem = Dungeons.open(serverLevel, pos);
			tell(player, problem.orElse("opening"));
			if (problem.isPresent()) {
				return InteractionResult.FAIL;
			}
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide()) {
			tell(player, state.getValue(LIT) ? "already_open" : "needs_key");
		}
		return InteractionResult.SUCCESS;
	}

	private static void tell(Player player, String key) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(Component.translatable("block.delversrealm.dungeon_altar." + key), true);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		// A thin column of light, so that the altar can be spotted from afar.
		level.addParticle(state.getValue(LIT) ? ParticleTypes.FLAME : ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 1.1,
				pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3, 0.0, 0.08 + random.nextDouble() * 0.12, 0.0);
	}
}
