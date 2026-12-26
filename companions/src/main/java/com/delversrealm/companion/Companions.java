package com.delversrealm.companion;

import com.delversrealm.companion.realm.RealmLink;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

/**
 * Companions: recruited with a contract, they fight, mine and heal at their owner's side. This package is a mod of its
 * own. Delvers' Realm knows nothing of it; the only class here that knows that mod is {@link RealmLink}.
 */
public final class Companions implements ModInitializer {
	/** Companions were a part of this mod once. Their names begin with its id still, so that old worlds keep them. */
	public static final String NAMESPACE = "delversrealm";
	private static final String REALM = "delversrealm";

	private static Realm realm = Realm.NONE;

	@Override
	public void onInitialize() {
		CompanionItems.init();
		ModEntities.init();
		CompanionMenu.init();
		PartyLimit.init();
		CompanionCommands.init();
		CompanionExperience.init();
		CompanionPerks.init();
		CompanionTravel.init();
		if (withRealm()) {
			realm = RealmLink.connect();
		}
	}

	/** Whether Delvers' Realm is there. */
	static boolean withRealm() {
		return FabricLoader.getInstance().isModLoaded(REALM);
	}

	/** Delvers' Realm, or what stands in for it when it is not there. */
	static Realm realm() {
		return realm;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(NAMESPACE, path);
	}
}
