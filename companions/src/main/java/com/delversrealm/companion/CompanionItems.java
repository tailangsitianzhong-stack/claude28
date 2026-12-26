package com.delversrealm.companion;

import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

/** Contracts, and what else companions need. */
public final class CompanionItems {
	/** Use on a block to recruit a companion. */
	public static final Item COMPANION_CONTRACT = register("companion_contract", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), null));
	/** Recruit contracts with a fixed job (crafted from the plain contract plus one ingredient). */
	public static final Item CONTRACT_WARRIOR = register("contract_warrior", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.WARRIOR));
	public static final Item CONTRACT_MINER = register("contract_miner", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.MINER));
	public static final Item CONTRACT_PRIEST = register("contract_priest", props -> new CompanionContractItem(props.stacksTo(16).rarity(Rarity.UNCOMMON), CompanionJob.PRIEST));
	/** Use on one of your companions to seal it into a contract. Returned after recruiting. */
	public static final Item EMPTY_CONTRACT = register("empty_contract", props -> new Item(props.stacksTo(16)));
	/** Holds a whole companion. Use on a block to release it. */
	public static final Item SEALED_CONTRACT = register("sealed_contract", props -> new SealedContractItem(props.stacksTo(1).rarity(Rarity.RARE)));

	/** Use to raise the party size limit by one (2 at the start, 6 at most). The bosses of Delvers' Realm have it; without them it is crafted. */
	public static final Item PARTY_CHARTER = register("party_charter", props -> new PartyCharterItem(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), Companions.withRealm() ? "item.delversrealm.from_bosses" : "item.delversrealm.party_charter.lore")));

	/** Brings a knocked out companion back to her feet. */
	public static final Item REVIVAL_FEATHER = register("revival_feather", props -> new Item(lore(props.stacksTo(16).rarity(Rarity.UNCOMMON), "item.delversrealm.revival_feather.lore")));

	public static final List<Item> ALL = List.of(COMPANION_CONTRACT, CONTRACT_WARRIOR, CONTRACT_MINER, CONTRACT_PRIEST, EMPTY_CONTRACT, SEALED_CONTRACT,
			PARTY_CHARTER, REVIVAL_FEATHER);

	private CompanionItems() {}

	private static Item.Properties lore(Item.Properties props, String key) {
		return props.component(DataComponents.LORE, new ItemLore(List.of(Component.translatable(key).withStyle(ChatFormatting.GRAY))));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Companions.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
	}

	static void init() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output ->
				ALL.stream().filter(item -> item != SEALED_CONTRACT).forEach(output::accept));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> unlockRecipes(handler.getPlayer()));
	}

	/** The game lists only recipes a player has unlocked, and nothing else unlocks ours. */
	private static void unlockRecipes(ServerPlayer player) {
		player.awardRecipes(player.level().getServer().getRecipeManager().getRecipes().stream()
				.filter(r -> ALL.stream().anyMatch(item -> BuiltInRegistries.ITEM.getKey(item).equals(r.id().identifier()))).toList());
	}
}
