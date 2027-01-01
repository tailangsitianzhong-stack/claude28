package com.babyoil.mixin;

import com.babyoil.Stage;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Player.class)
public abstract class PlayerMixin implements Stage {
	@Unique
	private int babyoil$stage;

	@Override
	public int babyoil$stage() {
		return babyoil$stage;
	}

	@Override
	public void babyoil$stage(int stage) {
		babyoil$stage = stage;
	}
}
