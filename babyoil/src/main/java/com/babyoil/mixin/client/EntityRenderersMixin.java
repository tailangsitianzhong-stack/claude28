package com.babyoil.mixin.client;

import com.babyoil.BabyOil;
import com.babyoil.client.GolemRenderer;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderers.class)
public abstract class EntityRenderersMixin {
	@Shadow
	@Final
	private static Map<EntityType<?>, EntityRendererProvider<?>> PROVIDERS;

	@Inject(method = {"createEntityRenderers", "validateRegistrations"}, at = @At("HEAD"))
	private static void babyoil$ours(CallbackInfoReturnable<?> cir) {
		if (BabyOil.GOLEM != null) {
			PROVIDERS.put(BabyOil.GOLEM, (EntityRendererProvider<com.babyoil.OilGolem>) GolemRenderer::new);
			PROVIDERS.put(BabyOil.THROWN_OIL, (EntityRendererProvider<com.babyoil.Thrown.Oil>) c -> new ThrownItemRenderer<>(c, 1.6F, false));
			PROVIDERS.put(BabyOil.THROWN_SOAP, (EntityRendererProvider<com.babyoil.Thrown.Soap>) ThrownItemRenderer::new);
		}
	}
}
