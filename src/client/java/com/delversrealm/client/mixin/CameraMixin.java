package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.WeaponMotions;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;
	@Shadow
	private Vec3 position;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void delversrealm$rushAfterBlink(float partialTick, CallbackInfo ci) {
		Vec3 offset = WeaponMotions.cameraOffset(entity, partialTick);
		if (offset != Vec3.ZERO) {
			setPosition(position.add(offset));
		}
	}
}
