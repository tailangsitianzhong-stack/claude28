package com.delversrealm.enemy;

import net.minecraft.sounds.SoundEvent;

/** How a monster sounds, and at what height it gives off smoke (0: none). */
public record Look(SoundEvent hurt, SoundEvent death, double smoke) {
	public Look(SoundEvent hurt, SoundEvent death) {
		this(hurt, death, 0.0);
	}
}
