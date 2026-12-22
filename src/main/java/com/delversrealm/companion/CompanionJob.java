package com.delversrealm.companion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A companion's specialty, fixed when recruited. Numbers scale a little with the companion's level. */
public enum CompanionJob {
	WARRIOR(10.0, 1.5, 4.0, 0.3, 0.6f, 8),
	MINER(0.0, 0.0, 0.0, 0.0, 2.0f, 12),
	PRIEST(0.0, -1.0, 0.0, 0.0, 0.6f, 8);

	public final double bonusHealth;
	public final double bonusAttack;
	public final double armor;
	public final double knockbackResistance;
	/** Multiplier on mining progress per tick. */
	public final float miningSpeed;
	/** Radius in which the companion looks for ore. */
	public final int mineRadius;

	CompanionJob(double bonusHealth, double bonusAttack, double armor, double knockbackResistance,
			float miningSpeed, int mineRadius) {
		this.bonusHealth = bonusHealth;
		this.bonusAttack = bonusAttack;
		this.armor = armor;
		this.knockbackResistance = knockbackResistance;
		this.miningSpeed = miningSpeed;
		this.mineRadius = mineRadius;
	}

	public static CompanionJob byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : WARRIOR;
	}

	/**
	 * The weapon that is part of this job's model. She cannot swap or lose it, and it never wears out; it is not
	 * kept in a slot, so there is nothing to take from her either. The priest's staff is only for show.
	 */
	public ItemStack weapon() {
		return switch (this) {
			case WARRIOR -> new ItemStack(Items.DIAMOND_AXE);
			case MINER -> new ItemStack(Items.DIAMOND_PICKAXE);
			case PRIEST -> ItemStack.EMPTY;
		};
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
