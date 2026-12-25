package com.delversrealm;

import com.delversrealm.block.ModBlocks;
import com.delversrealm.companion.CompanionCommands;
import com.delversrealm.companion.CompanionExperience;
import com.delversrealm.companion.CompanionMenu;
import com.delversrealm.companion.CompanionPerks;
import com.delversrealm.companion.ModEntities;
import com.delversrealm.companion.PartyLimit;
import com.delversrealm.enemy.ModEnemies;
import com.delversrealm.item.GuideBookItem;
import com.delversrealm.item.ModItems;
import com.delversrealm.item.RealmWeapons;
import com.delversrealm.item.RecipeUnlock;
import com.delversrealm.mining.AutoPickup;
import com.delversrealm.mining.DrillMiner;
import com.delversrealm.mining.VeinMiner;
import com.delversrealm.radar.OreRadar;
import com.delversrealm.sound.ModSounds;
import com.delversrealm.storage.ModComponents;
import com.delversrealm.dungeon.Dungeons;
import com.delversrealm.world.ModDimensions;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DelversRealm implements ModInitializer {
	public static final String MOD_ID = "delversrealm";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModComponents.init();
		ModBlocks.init();
		ModItems.init();
		RealmWeapons.init();
		RecipeUnlock.init();
		GuideBookItem.init();
		ModEntities.init();
		ModEnemies.init();
		CompanionMenu.init();
		PartyLimit.init();
		ModDimensions.init();
		Dungeons.init();
		CompanionCommands.init();
		CompanionExperience.init();
		CompanionPerks.init();
		VeinMiner.init();
		DrillMiner.init();
		AutoPickup.init();
		OreRadar.init();
		LOGGER.info("Delvers' Realm initialized");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
