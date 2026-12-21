package com.delversrealm.storage;

import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import io.netty.buffer.ByteBuf;

import java.util.HashMap;
import java.util.Map;

/** Immutable item-id -> count map stored on a Portable Storage item stack. */
public record StorageContents(Map<Identifier, Integer> counts) {
	public static final StorageContents EMPTY = new StorageContents(Map.of());

	public static final Codec<StorageContents> CODEC = Codec.unboundedMap(Identifier.CODEC, Codec.INT)
			.xmap(m -> new StorageContents(Map.copyOf(m)), StorageContents::counts);

	public static final StreamCodec<ByteBuf, StorageContents> STREAM_CODEC =
			ByteBufCodecs.map(HashMap<Identifier, Integer>::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT)
					.map(m -> new StorageContents(Map.copyOf(m)), c -> new HashMap<>(c.counts()));

	public int count(Identifier id) {
		return counts.getOrDefault(id, 0);
	}

	public int types() {
		return counts.size();
	}

	/** Returns a copy with the count of {@code id} replaced (removed when {@code count <= 0}). */
	public StorageContents with(Identifier id, int count) {
		Map<Identifier, Integer> next = new HashMap<>(counts);
		if (count <= 0) {
			next.remove(id);
		} else {
			next.put(id, count);
		}
		return new StorageContents(Map.copyOf(next));
	}
}
