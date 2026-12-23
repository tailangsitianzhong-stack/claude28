package com.delversrealm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

/**
 * A model with its animations, read from {@code assets/delversrealm/companion_models/<job>.json} or
 * {@code monster_models/<name>.json}, which tools/import_bbmodel.py makes from the Blockbench files; those of weapons
 * come from tools/import_weapon_motions.py.
 */
public final class CompanionGeometry {
	private final JsonObject json;
	private final ModelPart root;
	private final Map<String, ModelPart> parts = new HashMap<>();

	private CompanionGeometry(JsonObject json) {
		this.json = json;
		JsonArray texture = json.getAsJsonArray("texture");
		this.root = new ModelPart(List.of(), readParts(json.getAsJsonArray("parts"), texture.get(0).getAsInt(), texture.get(1).getAsInt()));
	}

	public static CompanionGeometry load(String job) {
		return read("/assets/delversrealm/companion_models/" + job + ".json");
	}

	/** The model of a monster: assets/delversrealm/monster_models/<name>.json, and what monster_animations/<name>.json adds to it. */
	public static CompanionGeometry monster(String name) {
		CompanionGeometry geometry = read("/assets/delversrealm/monster_models/" + name + ".json");
		if (CompanionGeometry.class.getResource("/assets/delversrealm/monster_animations/" + name + ".json") != null) {
			JsonObject more = json("/assets/delversrealm/monster_animations/" + name + ".json").getAsJsonObject("animations");
			more.entrySet().forEach(e -> geometry.json.getAsJsonObject("animations").add(e.getKey(), e.getValue()));
		}
		return geometry;
	}

	/** The rig of how the player moves with a weapon, or the model of an effect that goes with it: {@code weapon_<kind>s/<name>.json}. */
	public static CompanionGeometry weapon(String kind, String name) {
		return read("/assets/delversrealm/weapon_" + kind + "s/" + name + ".json");
	}

	private static CompanionGeometry read(String resource) {
		return new CompanionGeometry(json(resource));
	}

	private static JsonObject json(String resource) {
		try (InputStream in = CompanionGeometry.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("missing model " + resource);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		} catch (IOException e) {
			throw new IllegalStateException("cannot read model " + resource, e);
		}
	}

	/** Whether parts of it, such as water, can be seen through. */
	public boolean isTranslucent() {
		return json.has("translucent");
	}

	public ModelPart root() {
		return root;
	}

	/** The part with this name anywhere in the model, or null. */
	public ModelPart find(String name) {
		return parts.get(name);
	}

	public Iterable<String> partNames() {
		return parts.keySet();
	}

	public boolean hasAnimation(String name) {
		return json.getAsJsonObject("animations").has(name);
	}

	public Iterable<String> animations() {
		return json.getAsJsonObject("animations").keySet();
	}

	/** Length of an animation in seconds. */
	public float length(String name) {
		return json.getAsJsonObject("animations").getAsJsonObject(name).get("length").getAsFloat();
	}

	/** How brightly the model shines during an animation, as pairs of a time in seconds and a share from 0 to 1; empty if it says nothing about that. */
	public float[][] glow(String name) {
		JsonArray rows = json.getAsJsonObject("animations").getAsJsonObject(name).getAsJsonArray("glow");
		float[][] out = new float[rows == null ? 0 : rows.size()][];
		for (int i = 0; i < out.length; i++) {
			out[i] = floats(rows.get(i).getAsJsonArray());
		}
		return out;
	}

	/** The channels ("position", "rotation", "scale") of an animation accepted by {@code filter(part, channel)}. */
	public KeyframeAnimation animation(String name, BiPredicate<String, String> filter) {
		JsonObject animation = json.getAsJsonObject("animations").getAsJsonObject(name);
		AnimationDefinition.Builder builder = AnimationDefinition.Builder.withLength(animation.get("length").getAsFloat());
		if (animation.get("loop").getAsBoolean()) {
			builder.looping();
		}
		for (Map.Entry<String, JsonElement> bone : animation.getAsJsonObject("bones").entrySet()) {
			for (Map.Entry<String, JsonElement> channel : bone.getValue().getAsJsonObject().entrySet()) {
				if (filter.test(bone.getKey(), channel.getKey())) {
					builder.addAnimation(bone.getKey(), channel(channel.getKey(), channel.getValue().getAsJsonArray()));
				}
			}
		}
		return builder.build().bake(root);
	}

	private static AnimationChannel channel(String name, JsonArray rows) {
		boolean rotation = name.equals("rotation");
		AnimationChannel.Target target = rotation ? AnimationChannel.Targets.ROTATION
				: name.equals("position") ? AnimationChannel.Targets.POSITION : AnimationChannel.Targets.SCALE;
		Keyframe[] frames = new Keyframe[rows.size()];
		for (int i = 0; i < frames.length; i++) {
			JsonArray row = rows.get(i).getAsJsonArray();
			Vector3f value = new Vector3f(row.get(1).getAsFloat(), row.get(2).getAsFloat(), row.get(3).getAsFloat());
			if (rotation) {
				value.mul((float) (Math.PI / 180.0));
			}
			frames[i] = new Keyframe(row.get(0).getAsFloat(), value, row.get(4).getAsString().equals("smooth")
					? AnimationChannel.Interpolations.CATMULLROM : AnimationChannel.Interpolations.LINEAR);
		}
		return new AnimationChannel(target, frames);
	}

	private Map<String, ModelPart> readParts(JsonArray array, int textureWidth, int textureHeight) {
		Map<String, ModelPart> out = new LinkedHashMap<>();
		for (JsonElement element : array) {
			JsonObject part = element.getAsJsonObject();
			List<ModelPart.Cube> cubes = new ArrayList<>();
			for (JsonElement cube : part.getAsJsonArray("cubes")) {
				cubes.add(cube(cube.getAsJsonObject(), textureWidth, textureHeight));
			}
			ModelPart result = new ModelPart(cubes, readParts(part.getAsJsonArray("children"), textureWidth, textureHeight));
			float[] pivot = floats(part.getAsJsonArray("pivot"));
			float[] rot = floats(part.getAsJsonArray("rotation"));
			result.setInitialPose(PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2],
					(float) Math.toRadians(rot[0]), (float) Math.toRadians(rot[1]), (float) Math.toRadians(rot[2])));
			result.resetPose();
			out.put(part.get("name").getAsString(), result);
			parts.put(part.get("name").getAsString(), result);
		}
		return out;
	}

	private static ModelPart.Cube cube(JsonObject json, int textureWidth, int textureHeight) {
		float[] size = floats(json.getAsJsonArray("size"));
		ModelPart.Cube cube = box(json, size, textureWidth, textureHeight);
		// The texture uses whole pixels per face where the cube itself has a fractional size, which a vanilla
		// cube cannot express: take the texture coordinates from a second cube of the rounded size.
		ModelPart.Cube rounded = box(json, floats(json.getAsJsonArray("uv_size")), textureWidth, textureHeight);
		for (int side = 0; side < cube.polygons.length; side++) {
			ModelPart.Vertex[] vertices = cube.polygons[side].vertices();
			for (int i = 0; i < vertices.length; i++) {
				ModelPart.Vertex uv = rounded.polygons[side].vertices()[i];
				vertices[i] = vertices[i].remap(uv.u(), uv.v());
			}
		}
		return cube;
	}

	private static ModelPart.Cube box(JsonObject json, float[] size, int textureWidth, int textureHeight) {
		float[] origin = floats(json.getAsJsonArray("origin"));
		float[] uv = floats(json.getAsJsonArray("uv"));
		float grow = json.get("inflate").getAsFloat();
		return new ModelPart.Cube((int) uv[0], (int) uv[1], origin[0], origin[1], origin[2], size[0], size[1], size[2],
				grow, grow, grow, json.has("mirror"), textureWidth, textureHeight, EnumSet.allOf(Direction.class));
	}

	private static float[] floats(JsonArray array) {
		float[] out = new float[array.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = array.get(i).getAsFloat();
		}
		return out;
	}
}
