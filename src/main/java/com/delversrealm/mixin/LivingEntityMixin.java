package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.HammerWave;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every kind of healing (potions, golden apples, priests) draws from the same limited supply in dungeons; the great hammer shields whoever raises it. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float delversrealm$limitHealing(float amount) {
		return (Object) this instanceof ServerPlayer player && player.isAlive() ? DungeonRun.limitHealing(player, amount) : amount;
	}

	/** Some armour keeps poison or withering off. */
	@ModifyReturnValue(method = "canBeAffected", at = @At("RETURN"))
	private boolean delversrealm$proof(boolean can, MobEffectInstance effect) {
		return can && !ArmorEffects.proof((LivingEntity) (Object) this, effect.getEffect());
	}

	/** Whoever gathers force with the great prism hammer is covered in crystal; some armour softens some blows. */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float delversrealm$soften(float amount, ServerLevel level, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return ArmorEffects.soften(self, source, HammerWave.guards(self, source) ? amount * HammerWave.GUARD : amount);
	}

	/** Some armour makes something of the damage that has really been done. Other players have a method of their own, and are left out. */
	@WrapMethod(method = "actuallyHurt")
	private void delversrealm$dealt(ServerLevel level, DamageSource source, float amount, Operation<Void> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		float before = self.getHealth() + self.getAbsorptionAmount();
		original.call(level, source, amount);
		ArmorEffects.dealt(self, source, before - self.getHealth() - self.getAbsorptionAmount());
	}
}
