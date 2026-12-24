package com.delversrealm.client.mixin;

import com.delversrealm.client.weapon.WeaponMotions;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some techniques slow the player down, or leave no room for steps at all. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Inject(method = "tick", at = @At("TAIL"))
	private void delversrealm$slowed(CallbackInfo ci) {
		float pace = WeaponMotions.pace();
		if (pace < 1.0f) {
			moveVector = moveVector.scale(pace);
			keyPresses = pace <= 0.0f ? new Input(false, false, false, false, false, keyPresses.shift(), false)
					: new Input(keyPresses.forward(), keyPresses.backward(), keyPresses.left(), keyPresses.right(), keyPresses.jump(), keyPresses.shift(), false);
		}
	}
}
