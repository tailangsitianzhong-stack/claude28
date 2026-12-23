package com.delversrealm.item;

import com.delversrealm.DelversRealm;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The guide book. Reading it happens entirely in the client; everyone is given one the first time they join. */
public class GuideBookItem extends Item {
	/** Opens the book's screen; set by the client, which alone has one. */
	public static Runnable open = () -> {};

	private static final AttachmentType<Boolean> GIVEN = AttachmentRegistry.<Boolean>builder()
			.persistent(Codec.BOOL).copyOnDeath().buildAndRegister(DelversRealm.id("guide_book_given"));

	public GuideBookItem(Properties properties) {
		super(properties);
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> giveOnce(handler.getPlayer()));
	}

	/** True if a book was given now. */
	public static boolean giveOnce(ServerPlayer player) {
		if (player.getAttachedOrElse(GIVEN, false)) {
			return false;
		}
		player.setAttached(GIVEN, true);
		ItemStack book = new ItemStack(ModItems.GUIDE_BOOK);
		if (!player.getInventory().add(book)) {
			player.drop(book, false);
		}
		return true;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			open.run();
		}
		return InteractionResult.SUCCESS;
	}
}
