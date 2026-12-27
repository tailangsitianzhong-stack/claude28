package com.delversrealm.enemy;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the face and the hands of the {@link VoidGiant} are while he moves, as his animations have it: they reach so far that only this tells
 * what he hits and where he can be hit. Written by tools/gen_void_track.py. In blocks: x to his right, y up from the floor, z behind him.
 */
public final class VoidTrack {
	/** Ticks from one position to the next. */
	private static final float STEP = 2.0f;
	private static final Map<String, Map<String, Vec3[]>> ALL = read();

	private VoidTrack() {}

	private static Map<String, Map<String, Vec3[]>> read() {
		Map<String, Map<String, Vec3[]>> all = new HashMap<>();
		try (var in = Objects.requireNonNull(VoidTrack.class.getResourceAsStream("/data/delversrealm/void_giant_track.json"));
				var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			for (var animation : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
				Map<String, Vec3[]> points = new HashMap<>();
				for (var point : ((JsonObject) animation.getValue()).entrySet()) {
					JsonArray rows = point.getValue().getAsJsonArray();
					Vec3[] way = new Vec3[rows.size()];
					for (int i = 0; i < way.length; i++) {
						JsonArray row = rows.get(i).getAsJsonArray();
						way[i] = new Vec3(row.get(0).getAsDouble(), row.get(1).getAsDouble(), row.get(2).getAsDouble());
					}
					points.put(point.getKey(), way);
				}
				all.put(animation.getKey(), points);
			}
		} catch (IOException e) {
			throw new IllegalStateException("cannot read where the void giant has his hands", e);
		}
		return all;
	}

	/** Where that point is, so many ticks after that animation has begun; it stays where it is at the end. */
	public static Vec3 at(String animation, String point, float ticks) {
		Vec3[] way = ALL.get(animation).get(point);
		float step = Mth.clamp(ticks / STEP, 0.0f, way.length - 1.0f);
		int before = Math.min((int) step, way.length - 2);
		return way[before].lerp(way[before + 1], step - before);
	}
}
