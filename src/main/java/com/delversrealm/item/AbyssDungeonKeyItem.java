package com.delversrealm.item;

import com.delversrealm.dungeon.AbyssAltars;
import com.delversrealm.dungeon.RuinAltars;
import com.delversrealm.world.ModDimensions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The same for the altars beside the seal towers of the Abyssal Kingdom. */
public class AbyssDungeonKeyItem extends ForgottenDungeonKeyItem {
	public AbyssDungeonKeyItem(Properties properties) {
		super(properties);
	}

	@Override
	protected ResourceKey<Level> realm() {
		return ModDimensions.ABYSSAL_KINGDOM;
	}

	@Override
	protected List<RuinAltars.Found> altars(ServerLevel level, BlockPos from, ItemStack key) {
		return AbyssAltars.nearest(level, from);
	}
}
