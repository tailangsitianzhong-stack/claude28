package com.delversrealm.companion;

import com.delversrealm.DelversRealm;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.entity.EntityTypeTest;

/**
 * How many companions a player may have at once: {@link #BASE} at the start, +1 for every Party Charter used,
 * up to {@link #MAX}. Companions sealed into contracts do not count. Creative players have no limit.
 */
public final class PartyLimit {
	public static final int BASE = 2;
	public static final int MAX = 6;

	/** Charters used so far (0 .. MAX - BASE). */
	private static final AttachmentType<Integer> EXTRA = AttachmentRegistry.<Integer>builder()
			.persistent(Codec.INT)
			.copyOnDeath()
			.initializer(() -> 0)
			.buildAndRegister(DelversRealm.id("party_extra"));

	private PartyLimit() {}

	public static void init() {
		// Loading this class registers the attachment.
	}

	public static int limit(ServerPlayer player) {
		return Math.min(MAX, BASE + extra(player));
	}

	public static int extra(ServerPlayer player) {
		return Math.clamp(player.getAttachedOrElse(EXTRA, 0), 0, MAX - BASE);
	}

	public static void setExtra(ServerPlayer player, int extra) {
		player.setAttached(EXTRA, Math.clamp(extra, 0, MAX - BASE));
	}

	/** Loaded companions currently owned by {@code player}, in every dimension. */
	public static int count(ServerPlayer player) {
		int n = 0;
		for (ServerLevel level : player.level().getServer().getAllLevels()) {
			n += level.getEntities(EntityTypeTest.forClass(CompanionEntity.class), c -> c.isAlive() && c.isOwnedBy(player)).size();
		}
		return n;
	}

	public static boolean canAdd(ServerPlayer player) {
		return player.getAbilities().instabuild || count(player) < limit(player);
	}

	/** Uses up one charter's worth of room; false when the party is already at its maximum size. */
	public static boolean unlockOne(ServerPlayer player) {
		if (extra(player) >= MAX - BASE) {
			return false;
		}
		setExtra(player, extra(player) + 1);
		return true;
	}
}
