package com.babyoil.mixin;

import com.babyoil.Stalker;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.JumpControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Mob.class)
public abstract class MobMixin {
	@Shadow
	protected LookControl lookControl;
	@Shadow
	protected MoveControl moveControl;
	@Shadow
	protected JumpControl jumpControl;
	@Shadow
	protected PathNavigation navigation;

	@WrapMethod(method = "serverAiStep")
	private void babyoil$does(Operation<Void> original) {
		switch (Stalker.does((Mob) (Object) this, (ServerLevel) ((Mob) (Object) this).level())) {
			case OWN -> original.call();
			case GOES -> {
				navigation.tick();
				moveControl.tick();
				lookControl.tick();
				jumpControl.tick();
			}
			case NOTHING -> {
			}
		}
	}
}
