package com.delversrealm.block;

import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.item.DungeonKeyItem;
import com.delversrealm.item.InfusedKey;
import com.delversrealm.item.Infusion;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.SealedKey;
import com.delversrealm.world.ModDimensions;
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

/**
 * Takes a Dungeon Key and opens the way into a new dungeon; the ones in the castles of the Abyssal Kingdom take three
 * sigils of the abyss instead, and the ones beside the great ruins a key of their own. Lit while its dungeon is open.
 */
public class DungeonAltarBlock extends Block {
	public static final MapCodec<DungeonAltarBlock> CODEC = simpleCodec(DungeonAltarBlock::new);
	/** Sigils of the abyss that open a castle. */
	public static final int SIGILS = 3;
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
		boolean abyss = level.dimension() == ModDimensions.ABYSSAL_KINGDOM;
		// Only the server knows which altars are those of castles; the client takes both for right.
		boolean castle = abyss && (level instanceof ServerLevel server ? Dungeons.isCastle(server, pos) : stack.is(ModItems.ABYSS_SIGIL) || SealedKey.is(stack));
		boolean sealed = castle && SealedKey.is(stack);
		int price = castle && !sealed ? SIGILS : 1;
		boolean fits = castle ? sealed || stack.is(ModItems.ABYSS_SIGIL) : abyss ? stack.is(ModItems.ABYSS_DUNGEON_KEY) : level.dimension() == ModDimensions.FORGOTTEN_RUINS ? stack.is(ModItems.FORGOTTEN_DUNGEON_KEY) : stack.getItem() instanceof DungeonKeyItem;
		if (!fits || stack.getCount() < price) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level instanceof ServerLevel serverLevel) {
			boolean infused = InfusedKey.is(stack);
			Optional<String> problem = sealed ? Dungeons.openSealed(serverLevel, pos, stack) : infused ? Dungeons.openInfused(serverLevel, pos, stack) : Dungeons.open(serverLevel, pos, stack.getItem() instanceof DungeonKeyItem key ? key.theme : null);
			tell(player, problem.orElse(sealed ? "opening_sealed" : castle ? "opening_castle" : infused ? "opening_" + Infusion.of(stack).id : "opening"));
			if (problem.isPresent()) {
				return InteractionResult.FAIL;
			}
			if (!infused && !sealed) { // those are used up only when they have been everywhere
				stack.consume(price, player);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			tell(player, state.getValue(LIT) ? "already_open" : level.dimension() == ModDimensions.ABYSSAL_KINGDOM ? Dungeons.isCastle(server, pos) ? "needs_sigils" : "needs_abyss_key"
					: level.dimension() == ModDimensions.FORGOTTEN_RUINS ? "needs_forgotten_key" : "needs_key");
		}
		return InteractionResult.SUCCESS;
	}

	private static void tell(Player player, String key) {
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.sendSystemMessage(Component.translatable("block.delversrealm.dungeon_altar." + key, SIGILS), true);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		// A thin column of light, so that the altar can be spotted from afar.
		level.addParticle(state.getValue(LIT) ? ParticleTypes.FLAME : ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 1.1,
				pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.3, 0.0, 0.08 + random.nextDouble() * 0.12, 0.0);
	}
}
