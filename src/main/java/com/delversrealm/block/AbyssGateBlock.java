package com.delversrealm.block;

import com.delversrealm.world.RealmGate;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The surface inside a chiseled deepslate frame. Leads between the Forgotten Ruins and the Abyssal Kingdom. */
public class AbyssGateBlock extends CrystalGateBlock {
	public static final MapCodec<AbyssGateBlock> CODEC = simpleCodec(AbyssGateBlock::new);

	public AbyssGateBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	public MapCodec<AbyssGateBlock> codec() {
		return CODEC;
	}

	@Override
	protected RealmGate gate() {
		return RealmGate.ABYSS;
	}
}
