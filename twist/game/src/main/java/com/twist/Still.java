package com.twist;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** How a creaking stands while somebody looks: how far in its stride and in its blow, where its head is turned to, how high its arms are and how far it bends. */
public record Still(float stride, float blow, float yaw, float pitch, float arms, float bends) {
	/** Which picture of the renderer is whose. */
	public static final Map<Object, Still> DRAWN = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

	private static final Map<Integer, Still> ALL = new ConcurrentHashMap<>();

	Still(double stride, double blow, double yaw, double pitch) {
		this((float) stride, (float) blow, (float) yaw, (float) pitch, 0, 0);
	}

	public static Still of(int id) {
		return ALL.get(id);
	}

	static void stands(int id, Still how) {
		if (how == null) {
			ALL.remove(id);
		} else {
			ALL.put(id, how);
		}
	}
}
