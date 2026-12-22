package com.delversrealm.companion;

import com.delversrealm.item.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The effects a companion learns every five levels; {@link CompanionPerks} holds what they do. */
public enum CompanionPerk {
	TAUNT(CompanionJob.WARRIOR, 5, () -> Items.BELL),
	SWEEP(CompanionJob.WARRIOR, 10, () -> Items.GOLDEN_SWORD),
	UNYIELDING(CompanionJob.WARRIOR, 15, () -> Items.IRON_CHESTPLATE),
	SACRIFICE(CompanionJob.WARRIOR, 20, () -> Items.TOTEM_OF_UNDYING),

	VEIN(CompanionJob.MINER, 5, () -> Items.RAW_IRON_BLOCK),
	FORTUNE(CompanionJob.MINER, 10, () -> Items.EMERALD),
	DOWSING(CompanionJob.MINER, 15, () -> Items.COMPASS),
	SMELTING(CompanionJob.MINER, 20, () -> Items.FURNACE),

	PURIFY(CompanionJob.PRIEST, 5, () -> Items.MILK_BUCKET),
	CIRCLE(CompanionJob.PRIEST, 10, () -> Items.GLISTERING_MELON_SLICE),
	BLESSING(CompanionJob.PRIEST, 15, () -> Items.GOLDEN_APPLE),
	RESURRECTION(CompanionJob.PRIEST, 20, () -> ModItems.REVIVAL_FEATHER);

	public final CompanionJob job;
	public final int level;
	private final Supplier<Item> icon;

	CompanionPerk(CompanionJob job, int level, Supplier<Item> icon) {
		this.job = job;
		this.level = level;
		this.icon = icon;
	}

	public Item icon() {
		return icon.get();
	}

	public String translationKey() {
		return "perk.delversrealm." + name().toLowerCase();
	}

	/** Whether it needs a long rest after every use. */
	public boolean rests() {
		return this == SACRIFICE || this == RESURRECTION;
	}

	/** Those of one job, lowest level first. */
	public static List<CompanionPerk> of(CompanionJob job) {
		return Arrays.stream(values()).filter(p -> p.job == job).toList();
	}
}
