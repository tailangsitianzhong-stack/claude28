package com.babyoil.mixin;

import com.babyoil.Plague;
import com.babyoil.Turned;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin implements Turned {
	@Unique
	private State babyoil$state;
	@Unique
	private int babyoil$shade;

	@Override
	public State babyoil$state() {
		if (babyoil$state == null) {
			babyoil$state = new State();
		}
		return babyoil$state;
	}

	@Override
	public int babyoil$shade() {
		return babyoil$shade;
	}

	@Override
	public void babyoil$shade(int shade) {
		babyoil$shade = shade;
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void babyoil$live(CallbackInfo ci) {
		LivingEntity one = (LivingEntity) (Object) this;
		if (one.level() instanceof ServerLevel level && one.isAlive()) {
			Plague.live(one, level);
		}
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void babyoil$write(ValueOutput output, CallbackInfo ci) {
		if (babyoil$state().turned) {
			output.putBoolean("babyoil", true);
		}
	}

	@Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
	private void babyoil$read(ValueInput input, CallbackInfo ci) {
		babyoil$state().turned = input.getBooleanOr("babyoil", false);
		babyoil$shade(babyoil$state().turned ? FULL : 0);
	}
}
