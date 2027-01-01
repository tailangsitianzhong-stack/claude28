package com.babyoil.mixin.client;

import com.babyoil.client.Shade;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements Shade {
	@Unique
	private float babyoil$shade;

	@Override
	public float babyoil$shade() {
		return babyoil$shade;
	}

	@Override
	public void babyoil$shade(float shade) {
		babyoil$shade = shade;
	}
}
