package com.delversrealm.item;

import net.minecraft.world.item.Item;

/** A multi-purpose mining tool (pickaxe + axe + shovel + hoe) that mines a square area. */
public class DrillItem extends Item {
	private final int radius;

	public DrillItem(Properties properties, int radius) {
		super(properties);
		this.radius = radius;
	}

	/** Half-width of the mined square: 1 = 3x3, 2 = 5x5, 3 = 7x7. */
	public int radius() {
		return radius;
	}
}
