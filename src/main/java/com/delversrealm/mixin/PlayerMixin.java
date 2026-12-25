package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.item.ArmorEffects;
import com.delversrealm.item.RealmWeapons;
import com.delversrealm.item.WeaponSwings;
import com.delversrealm.sound.ModSounds;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Falling in a dungeon costs the loot instead of dropping the whole inventory; the weapons of the realms do more than hurt. */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
	private void delversrealm$loseOnlyLoot(ServerLevel level, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && DungeonRun.fall(player)) {
			ci.cancel();
		}
	}

	/** The weapons of the realms strike all in front on their own, with other rules about who is spared. */
	@Inject(method = "isSweepAttack", at = @At("HEAD"), cancellable = true)
	private void delversrealm$ownSweep(boolean fullStrength, boolean critical, boolean knockback, CallbackInfoReturnable<Boolean> cir) {
		if (WeaponSwings.Style.of(((Player) (Object) this).getMainHandItem()) != null) {
			cir.setReturnValue(false);
		}
	}

	/** What the weapons of the realms strike sounds like them. */
	@ModifyVariable(method = "playServerSideSound", at = @At("HEAD"), argsOnly = true)
	private SoundEvent delversrealm$ownHit(SoundEvent sound) {
		if (sound != SoundEvents.PLAYER_ATTACK_STRONG && sound != SoundEvents.PLAYER_ATTACK_WEAK) {
			return sound;
		}
		ModSounds.Entry own = WeaponSwings.own(((Player) (Object) this).getMainHandItem(), "hit");
		return own == null ? sound : own.event();
	}

	/** Known to both sides: the client moves its own player. */
	@ModifyReturnValue(method = "isPushedByFluid", at = @At("RETURN"))
	private boolean delversrealm$standInStreams(boolean pushed) {
		return pushed && ArmorEffects.drift((Player) (Object) this) == 1.0;
	}

	/** Runs for every blow that hurt its target. The strength is only known here: the attack has reset it already. */
	@Inject(method = "attackVisualEffects", at = @At("TAIL"))
	private void delversrealm$weaponEffects(Entity target, boolean critical, boolean sweep, boolean fullStrength, boolean stab, float magicBoost, CallbackInfo ci) {
		if (!stab && (Object) this instanceof ServerPlayer player) {
			RealmWeapons.onHit(player, target, fullStrength);
		}
	}
}
