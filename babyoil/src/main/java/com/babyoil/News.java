package com.babyoil;

import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** How the players' games get to know it: with the same little word for an entity that the game has for hearts and for shaking, in numbers it has no use for. So both loaders are content, and nothing has to be registered. */
public final class News {
	private static final int SHADE = -100, STAGE = -80;

	private News() {
	}

	static void shade(ServerLevel level, LivingEntity one, int shade) {
		Turned.of(one).babyoil$shade(shade);
		level.broadcastEntityEvent(one, (byte) (SHADE + shade));
	}

	/** Once in a second; also after he has come from another world, where his game forgets it. */
	static void stage(ServerPlayer player, int stage) {
		player.connection.send(new ClientboundEntityEventPacket(player, (byte) (STAGE + stage)));
		player.connection.send(new ClientboundEntityEventPacket(player, (byte) (SHADE + Turned.of(player).babyoil$shade())));
	}

	/** He has just come near enough to see it. */
	public static void seen(Entity one, ServerPlayer by) {
		if (one instanceof LivingEntity living && Turned.of(living).babyoil$shade() > 0) {
			by.connection.send(new ClientboundEntityEventPacket(one, (byte) (SHADE + Turned.of(living).babyoil$shade())));
		}
	}

	/** On his side. True if it was ours. */
	public static boolean read(Entity one, byte word) {
		if (one instanceof LivingEntity living && word >= SHADE && word <= SHADE + Turned.FULL) {
			Turned.of(living).babyoil$shade(word - SHADE);
			return true;
		}
		if (one instanceof Stage player && word >= STAGE && word < STAGE + 10) {
			player.babyoil$stage(word - STAGE);
			return true;
		}
		return false;
	}
}
