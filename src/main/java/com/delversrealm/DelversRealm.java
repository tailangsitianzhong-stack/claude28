package com.delversrealm;

import com.delversrealm.mining.VeinMiner;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DelversRealm implements ModInitializer {
	public static final String MOD_ID = "delversrealm";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		VeinMiner.init();
		LOGGER.info("Delvers' Realm initialized");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
