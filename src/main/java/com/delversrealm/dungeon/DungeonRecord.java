package com.delversrealm.dungeon;

import com.delversrealm.ally.Allies;
import com.delversrealm.DelversRealm;
import com.delversrealm.item.ModItems;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Which kinds of dungeon a player has conquered. The first victory over each boss earns a Party Charter for certain, or a Drill Core. */
public final class DungeonRecord {
	private static final AttachmentType<List<String>> CONQUERED = AttachmentRegistry.<List<String>>builder()
			.persistent(Codec.STRING.listOf()).copyOnDeath().buildAndRegister(DelversRealm.id("dungeons_conquered"));

	private DungeonRecord() {}

	static void init() {
		// Loading this class registers the attachment.
	}

	public static List<String> of(ServerPlayer player) {
		return player.getAttachedOrElse(CONQUERED, List.of());
	}

	/** Notes the victory; true, and {@link #firstReward} for the player, if it was the first over this theme's boss. */
	public static boolean win(ServerPlayer player, DungeonTheme theme) {
		if (of(player).contains(theme.id)) {
			return false;
		}
		List<String> all = new ArrayList<>(of(player));
		all.add(theme.id);
		player.setAttached(CONQUERED, List.copyOf(all));
		give(player, firstReward());
		if (theme == DungeonTheme.ABYSS) {
			give(player, new ItemStack(ModItems.ABYSS_CROWN));
		}
		player.sendSystemMessage(Component.translatable(Allies.words(theme == DungeonTheme.ABYSS ? "dungeon.delversrealm.first_win.abyss" : "dungeon.delversrealm.first_win"), theme.title())
				.withStyle(ChatFormatting.GOLD));
		return true;
	}

	/** For the party, or for the player's drill if there can be none. */
	private static ItemStack firstReward() {
		return Allies.exist() ? Allies.charter() : new ItemStack(ModItems.DRILL_CORE);
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}
}
