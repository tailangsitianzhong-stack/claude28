package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import com.delversrealm.item.RealmWeapons;
import com.delversrealm.item.WeaponSwings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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

	/** Runs for every blow that hurt its target. The strength is only known here: the attack has reset it already. */
	@Inject(method = "attackVisualEffects", at = @At("TAIL"))
	private void delversrealm$weaponEffects(Entity target, boolean critical, boolean sweep, boolean fullStrength, boolean stab, float magicBoost, CallbackInfo ci) {
		if (!stab && (Object) this instanceof ServerPlayer player) {
			RealmWeapons.onHit(player, target, fullStrength);
		}
	}
}
