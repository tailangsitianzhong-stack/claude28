package com.delversrealm.companion;

/** A companion's specialty, fixed when recruited. Numbers scale a little with the companion's level. */
public enum CompanionJob {
	WARRIOR(10.0, 1.5, 4.0, 0.3, 0.6f, 8, 0.0f),
	MINER(0.0, 0.0, 0.0, 0.0, 2.0f, 12, 0.5f),
	PRIEST(0.0, -1.0, 0.0, 0.0, 0.6f, 8, 0.0f);

	public final double bonusHealth;
	public final double bonusAttack;
	public final double armor;
	public final double knockbackResistance;
	/** Multiplier on mining progress per tick. */
	public final float miningSpeed;
	/** Radius in which the companion looks for ore. */
	public final int mineRadius;
	/** Chance that mining does not cost tool durability. */
	public final float durabilitySave;

	CompanionJob(double bonusHealth, double bonusAttack, double armor, double knockbackResistance,
			float miningSpeed, int mineRadius, float durabilitySave) {
		this.bonusHealth = bonusHealth;
		this.bonusAttack = bonusAttack;
		this.armor = armor;
		this.knockbackResistance = knockbackResistance;
		this.miningSpeed = miningSpeed;
		this.mineRadius = mineRadius;
		this.durabilitySave = durabilitySave;
	}

	public static CompanionJob byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : WARRIOR;
	}

	public String translationKey() {
		return "companion.delversrealm.job." + name().toLowerCase();
	}

	/** Mining speed multiplier at the given companion level (+5% per level for miners). */
	public float miningSpeed(int level) {
		return this == MINER ? miningSpeed + 0.05f * (level - 1) : miningSpeed;
	}

	/** Hit points restored by a priest's heal pulse at the given level. */
	public static float healAmount(int level) {
		return 4.0f + 0.5f * (level - 1);
	}
}
