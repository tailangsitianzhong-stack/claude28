package com.delversrealm.mixin;

import com.delversrealm.dungeon.DungeonRun;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Falling in a dungeon costs the loot instead of dropping the whole inventory. */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
	private void delversrealm$loseOnlyLoot(ServerLevel level, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && DungeonRun.fall(player)) {
			ci.cancel();
		}
	}
}
