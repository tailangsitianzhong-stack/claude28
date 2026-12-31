package com.twist.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Most of the smoke is left out: it would hide what stands behind him. */
@Mixin(CampfireBlock.class)
public abstract class SmokeMixin {
	@Inject(method = "makeParticles", at = @At("HEAD"), cancellable = true)
	private static void twist$thin(Level level, BlockPos pos, boolean signal, boolean smoking, CallbackInfo ci) {
		if (level.getRandom().nextInt(12) != 0) {
			ci.cancel();
		}
	}
}
