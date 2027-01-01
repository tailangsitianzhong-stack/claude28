package com.babyoil.mixin;

import com.babyoil.BabyOil;
import java.util.Collection;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeTab.class)
public abstract class CreativeModeTabMixin {
	@Shadow
	private Collection<ItemStack> displayItems;

	@Shadow
	private Set<ItemStack> displayItemsSearchTab;

	@Inject(method = "buildContents", at = @At("TAIL"))
	private void babyoil$tools(CallbackInfo ci) {
		if ("tools_and_utilities".equals(BuiltInRegistries.CREATIVE_MODE_TAB.getKey((CreativeModeTab) (Object) this).getPath())) {
			displayItems.addAll(BabyOil.shown());
			displayItemsSearchTab.addAll(BabyOil.shown());
		}
	}
}
