package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.HammerWave;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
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

	/** Whoever gathers force with the great prism hammer is covered in crystal; some armour softens some blows. */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float delversrealm$soften(float amount, ServerLevel level, DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return amount * ArmorEffects.share(self, source) * (HammerWave.guards(self, source) ? HammerWave.GUARD : 1.0f);
	}
}
