package com.babyoil.mixin;

import com.babyoil.BabyOil;
import com.babyoil.News;
import com.babyoil.OilGolem;
import com.babyoil.Turned;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Oil is too thin to stand on, so the game would ask the floor below how slippery it is. Who is turned walks on it as on stone. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "startSeenByPlayer", at = @At("HEAD"))
	private void babyoil$seen(ServerPlayer player, CallbackInfo ci) {
		News.seen((Entity) (Object) this, player);
	}

	@Inject(method = "getBlockPosBelowThatAffectsMyMovement", at = @At("HEAD"), cancellable = true)
	private void babyoil$slides(CallbackInfoReturnable<BlockPos> cir) {
		if ((Object) this instanceof LivingEntity one && !(one instanceof OilGolem) && one.level().getBlockState(one.blockPosition()).is(BabyOil.PUDDLE)
				&& (one instanceof net.minecraft.world.entity.player.Player || Turned.of(one).babyoil$shade() < Turned.FULL)) {
			cir.setReturnValue(one.blockPosition());
		}
	}
}
