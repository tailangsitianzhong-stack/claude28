package com.delversrealm.companion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A companion's specialty, fixed when recruited. Every number grows evenly from its level 1 value to its value at
 * {@link #MAX_LEVEL}.
 */
public enum CompanionJob {
	//      health    attack   armor  mining speed  healing  ticks between  knockback  mine radius
	WARRIOR(24, 44, 6, 11, 0, 6, 0, 0, 0, 0, 0, 0, 0.3, 8),
	MINER(20, 34, 2, 6, 0, 0, 0.6f, 2.0f, 0, 0, 0, 0, 0.0, 12),
	PRIEST(18, 32, 1, 1, 0, 0, 0, 0, 2, 6, 100, 60, 0.0, 8);

	public static final int MAX_LEVEL = 20;

	private final float health1, health20, attack1, attack20, armor1, armor20, mining1, mining20, heal1, heal20;
	private final int healTicks1, healTicks20;
	public final double knockbackResistance;
	/** Radius in which the companion looks for ore. */
	public final int mineRadius;

	CompanionJob(float health1, float health20, float attack1, float attack20, float armor1, float armor20,
			float mining1, float mining20, float heal1, float heal20, int healTicks1, int healTicks20,
			double knockbackResistance, int mineRadius) {
		this.health1 = health1;
		this.health20 = health20;
		this.attack1 = attack1;
		this.attack20 = attack20;
		this.armor1 = armor1;
		this.armor20 = armor20;
		this.mining1 = mining1;
		this.mining20 = mining20;
		this.heal1 = heal1;
		this.heal20 = heal20;
		this.healTicks1 = healTicks1;
		this.healTicks20 = healTicks20;
		this.knockbackResistance = knockbackResistance;
		this.mineRadius = mineRadius;
	}

	public static CompanionJob byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : WARRIOR;
	}

	/**
	 * The weapon that is part of this job's model. She cannot swap or lose it, and it never wears out; it is not
	 * kept in a slot, so there is nothing to take from her either. The priest's staff is only for show. How hard she
	 * hits depends on her level, not on this; the miner's pickaxe decides which ores she can break.
	 */
	public ItemStack weapon() {
		return switch (this) {
			case WARRIOR -> new ItemStack(Items.IRON_AXE);
			case MINER -> new ItemStack(Items.IRON_PICKAXE);
			case PRIEST -> ItemStack.EMPTY;
		};
	}

	public String translationKey() {
		return "companion.delversrealm.job." + name().toLowerCase();
	}

	private static float grown(float first, float last, int level) {
		return first + (last - first) * (Math.clamp(level, 1, MAX_LEVEL) - 1) / (MAX_LEVEL - 1);
	}

	/** Maximum health, in whole hit points. */
	public int health(int level) {
		return Math.round(grown(health1, health20, level));
	}

	/** Damage of one hit. */
	public double attack(int level) {
		return Math.round(grown(attack1, attack20, level) * 10) / 10.0;
	}

	/** Armor points she has of her own, before anything she wears. */
	public double armor(int level) {
		return Math.round(grown(armor1, armor20, level) * 10) / 10.0;
	}

	/** Multiplier on mining progress per tick. */
	public float miningSpeed(int level) {
		return grown(mining1, mining20, level);
	}

	/** Hit points restored by one of the priest's heal pulses. */
	public float healAmount(int level) {
		return Math.round(grown(heal1, heal20, level) * 10) / 10.0f;
	}

	/** Ticks between the priest's heal pulses. */
	public int healInterval(int level) {
		return Math.round(grown(healTicks1, healTicks20, level));
	}
}
