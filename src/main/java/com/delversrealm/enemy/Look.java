package com.delversrealm.enemy;

import net.minecraft.sounds.SoundEvent;

/**
 * How a monster sounds, at what height it gives off smoke (0: none), and how thirsty it is: a blow that hurts somebody
 * mends it by this many times its damage (0: not at all).
 */
public record Look(SoundEvent hurt, SoundEvent death, double smoke, float thirst) {
	public Look(SoundEvent hurt, SoundEvent death) {
		this(hurt, death, 0.0, 0.0f);
	}

	public Look(SoundEvent hurt, SoundEvent death, double smoke) {
		this(hurt, death, smoke, 0.0f);
	}

	static Look thirsty(SoundEvent hurt, SoundEvent death, float thirst) {
		return new Look(hurt, death, 0.0, thirst);
	}
}
