package com.babyoil.mixin;

import com.babyoil.Turned;
import com.babyoil.Village;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** What it sold before stays where it is, and is there again when it is cured. */
@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {
	@Shadow
	protected MerchantOffers offers;

	@Inject(method = "getOffers", at = @At("HEAD"), cancellable = true)
	private void babyoil$sells(CallbackInfoReturnable<MerchantOffers> cir) {
		Turned.State state = ((Turned) this).babyoil$state();
		if (state.turned) {
			if (state.sells == null) {
				state.sells = Village.sells();
			}
			cir.setReturnValue(state.sells);
		}
	}

	@WrapOperation(method = "addAdditionalSaveData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/npc/villager/AbstractVillager;getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;"))
	private MerchantOffers babyoil$keeps(AbstractVillager villager, Operation<MerchantOffers> original) {
		if (!((Turned) this).babyoil$state().turned) {
			return original.call(villager);
		}
		return offers == null ? new MerchantOffers() : offers;
	}
}
