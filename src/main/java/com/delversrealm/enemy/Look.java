package com.delversrealm.enemy;

import net.minecraft.sounds.SoundEvent;

/**
 * How a monster sounds, at what height it gives off smoke (0: none), and how thirsty it is: a blow that hurts somebody
 * mends it by this many times its damage (0: not at all). Those of a {@code family} share the sounds that they have none of their own for;
 * {@code hurt} and {@code death} are for those who have neither.
 */
public record Look(SoundEvent hurt, SoundEvent death, double smoke, float thirst, String family) {
	public Look(SoundEvent hurt, SoundEvent death, double smoke, float thirst) {
		this(hurt, death, smoke, thirst, null);
	}

	public Look(SoundEvent hurt, SoundEvent death) {
		this(hurt, death, 0.0, 0.0f);
	}

	public Look(SoundEvent hurt, SoundEvent death, double smoke) {
		this(hurt, death, smoke, 0.0f);
	}

	public Look of(String family) {
		return new Look(hurt, death, smoke, thirst, family);
	}

	static Look thirsty(SoundEvent hurt, SoundEvent death, float thirst) {
		return new Look(hurt, death, 0.0, thirst);
	}
}
