package com.delversrealm.client.guide;

import com.delversrealm.item.ModItems;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What the guide book holds: chapters of sections. The words are in the language files (tools/gen_guide.py). */
public final class GuideContents {
	public record Chapter(String id, List<Section> sections) {
		public Component title() {
			return Component.translatable("guide.delversrealm.chapter." + id);
		}
	}

	/** @param keys the key bindings the text names, in the order of its %1$s, %2$s… */
	public record Section(String id, Item icon, List<String> keys) {
		Section(String id, Item icon, String... keys) {
			this(id, icon, List.of(keys));
		}

		public Component title() {
			return Component.translatable("guide.delversrealm." + id + ".title");
		}

		public Component body() {
			return Component.translatable("guide.delversrealm." + id + ".body", keys.stream().map(Component::keybind).toArray());
		}
	}

	public static List<Chapter> chapters() {
		return List.of(
				new Chapter("journey", List.of(
						new Section("start", ModItems.GUIDE_BOOK),
						new Section("mining", ModItems.DRILL_PICK_MK1, "key.delversrealm.toggle_vein_mine"),
						new Section("caverns", ModItems.CRYSTAL_KEY),
						new Section("dungeons", ModItems.DUNGEON_KEY),
						new Section("rules", Items.CAMPFIRE),
						new Section("rewards", ModItems.DRILL_CORE),
						new Section("ruins", ModItems.FORGOTTEN_KEY),
						new Section("abyss", ModItems.ABYSS_KEY))),
				new Chapter("arms", List.of(
						new Section("parts", ModItems.THUNDER_BLADE),
						new Section("thunder", ModItems.THUNDER_SWORD),
						new Section("sun", ModItems.SUN_GREATSWORD, "key.delversrealm.weapon_skill"),
						new Section("scythe", ModItems.UMBRAL_SCYTHE),
						new Section("contracts", ModItems.COMPANION_CONTRACT),
						new Section("jobs", ModItems.CONTRACT_MINER),
						new Section("orders", Items.BREAD, "key.delversrealm.companion_wheel"),
						new Section("revival", ModItems.REVIVAL_FEATHER))));
	}

	private GuideContents() {}
}
