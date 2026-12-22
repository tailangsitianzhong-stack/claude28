package com.delversrealm.block;

import com.delversrealm.world.RealmGate;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The surface inside a chiseled tuff frame. Leads between the Crystal Caverns and the Forgotten Ruins. */
public class ForgottenGateBlock extends CrystalGateBlock {
	public static final MapCodec<ForgottenGateBlock> CODEC = simpleCodec(ForgottenGateBlock::new);

	public ForgottenGateBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public MapCodec<ForgottenGateBlock> codec() {
		return CODEC;
	}

	@Override
	protected RealmGate gate() {
		return RealmGate.FORGOTTEN;
	}
}
