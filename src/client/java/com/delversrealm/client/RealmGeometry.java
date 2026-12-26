package com.delversrealm.client;

import com.delversrealm.item.Infusion;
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
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * A model with its animations, read from {@code assets/delversrealm/monster_models/<name>.json}, which tools/import_bbmodel.py makes from the Blockbench files; those of weapons
 * come from tools/import_weapon_motions.py.
 */
public final class RealmGeometry {
	/** What tools/import_bbmodel.py puts at the end of the name of a part that only tilts cubes. */
	private static final String TILTED = "_tilt";
	/** In the order of the bits that tell which faces of a cube are to be drawn. */
	private static final Direction[] FACES = {Direction.DOWN, Direction.UP, Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};

	private final JsonObject json;
	/** Armour and the monsters of the open realms: which note of a cube tells the faces to draw. Null: all of them. */
	private final String only;
	private final ModelPart root;
	private final Map<String, ModelPart> parts = new HashMap<>();

	private RealmGeometry(JsonObject json) {
		this(json, null);
	}

	private RealmGeometry(JsonObject json, String only) {
		this.json = json;
		this.only = only;
		JsonArray texture = json.getAsJsonArray("texture");
		this.root = new ModelPart(List.of(), readParts(json.getAsJsonArray("parts"), texture.get(0).getAsInt(), texture.get(1).getAsInt()));
	}

	/**
	 * The model of a monster of the open realms, of which many are in sight at once: like {@link #armor} without what
	 * nobody sees, and the tilted cubes turned once and for all.
	 *
	 * @param glowing only the faces that glow
	 */
	public static RealmGeometry wildMonster(String name, boolean glowing) {
		return withMore(new RealmGeometry(json("/assets/delversrealm/monster_models/" + name + ".json"), glowing ? "glows" : "faces"), name);
	}

	/** The model of a monster: assets/delversrealm/monster_models/<name>.json, and what monster_animations/<name>.json adds to it. */
	public static RealmGeometry monster(String name) {
		return withMore(read("/assets/delversrealm/monster_models/" + name + ".json"), name);
	}

	/** The name of the model that a monster has in the harder form of its dungeon, such as sunlit_<name>, or null if it looks the same there. */
	public static @Nullable String infused(String name) {
		return Arrays.stream(Infusion.values()).map(infusion -> infusion.id + "_" + name)
				.filter(called -> RealmGeometry.class.getResource("/assets/delversrealm/monster_models/" + called + ".json") != null).findFirst().orElse(null);
	}

	/** The name of a monster without what the harder form of its dungeon puts before it. */
	public static String plain(String called) {
		for (Infusion infusion : Infusion.values()) {
			if (called.startsWith(infusion.id + "_")) {
				return called.substring(infusion.id.length() + 1);
			}
		}
		return called;
	}

	public static boolean hasArmor(String name) {
		return RealmGeometry.class.getResource("/assets/delversrealm/armor_models/" + name + ".json") != null;
	}

	private static RealmGeometry withMore(RealmGeometry geometry, String called) {
		String name = plain(called); // it appears and dies the same way
		if (RealmGeometry.class.getResource("/assets/delversrealm/monster_animations/" + name + ".json") != null) {
			JsonObject more = json("/assets/delversrealm/monster_animations/" + name + ".json").getAsJsonObject("animations");
			more.entrySet().forEach(e -> geometry.json.getAsJsonObject("animations").add(e.getKey(), e.getValue()));
			if (!called.equals(name)) {
				more.entrySet().forEach(e -> hideEffects(geometry, e.getValue().getAsJsonObject().getAsJsonObject("bones")));
			}
		}
		return geometry;
	}

	/** The effects that only the one of the harder form has are not in the animations made for the other. */
	private static void hideEffects(RealmGeometry geometry, JsonObject bones) {
		for (String part : geometry.partNames()) {
			if (part.startsWith("fx_") && !part.endsWith(TILTED) && !bones.has(part)) {
				bones.add(part, JsonParser.parseString("{\"scale\":[[0,-1,-1,-1,\"linear\"]]}"));
			}
		}
	}

	/**
	 * A piece of armour on the bones of the player: assets/delversrealm/armor_models/<name>.json. It is made of so many
	 * cubes that it is worth leaving out empty faces, and turning the tilted cubes once and for all.
	 *
	 * @param glowing only the faces that glow
	 */
	public static RealmGeometry armor(String name, boolean glowing) {
		return new RealmGeometry(json("/assets/delversrealm/armor_models/" + name + ".json"), glowing ? "glows" : "faces");
	}

	/** The rig of how the player moves with a weapon, or the model of an effect that goes with it: {@code weapon_<kind>s/<name>.json}. */
	public static RealmGeometry weapon(String kind, String name) {
		return read("/assets/delversrealm/weapon_" + kind + "s/" + name + ".json");
	}

	private static RealmGeometry read(String resource) {
		return new RealmGeometry(json(resource));
	}

	private static JsonObject json(String resource) {
		try (InputStream in = RealmGeometry.class.getResourceAsStream(resource)) {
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

	/** The bones an animation moves. */
	public Iterable<String> bones(String animation) {
		return json.getAsJsonObject("animations").getAsJsonObject(animation).getAsJsonObject("bones").keySet();
	}

	/** Length of an animation in seconds. */
	public float length(String name) {
		return json.getAsJsonObject("animations").getAsJsonObject(name).get("length").getAsFloat();
	}

	public boolean loops(String name) {
		return json.getAsJsonObject("animations").getAsJsonObject(name).get("loop").getAsBoolean();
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
				addCube(cubes, cube.getAsJsonObject(), textureWidth, textureHeight);
			}
			JsonArray children = part.getAsJsonArray("children");
			if (only != null) {
				JsonArray bones = new JsonArray();
				for (JsonElement child : children) {
					if (child.getAsJsonObject().get("name").getAsString().endsWith(TILTED)) {
						addTilted(cubes, child.getAsJsonObject(), textureWidth, textureHeight);
					} else {
						bones.add(child);
					}
				}
				children = bones;
			}
			ModelPart result = new ModelPart(cubes, readParts(children, textureWidth, textureHeight));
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

	private void addCube(List<ModelPart.Cube> cubes, JsonObject cube, int textureWidth, int textureHeight) {
		if (only == null) {
			cubes.add(cube(cube, textureWidth, textureHeight, EnumSet.allOf(Direction.class)));
			return;
		}
		int mask = cube.get(only).getAsInt();
		if (mask != 0) {
			EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
			for (int i = 0; i < FACES.length; i++) {
				if ((mask & 1 << i) != 0) {
					faces.add(FACES[i]);
				}
			}
			cubes.add(cube(cube, textureWidth, textureHeight, faces));
		}
	}

	/** Adds the cubes of a part that only tilts them, turned to where they are. */
	private void addTilted(List<ModelPart.Cube> cubes, JsonObject part, int textureWidth, int textureHeight) {
		float[] rot = floats(part.getAsJsonArray("rotation"));
		Quaternionf turn = new Quaternionf().rotationZYX((float) Math.toRadians(rot[2]), (float) Math.toRadians(rot[1]), (float) Math.toRadians(rot[0]));
		Vector3f pivot = new Vector3f(floats(part.getAsJsonArray("pivot")));
		List<ModelPart.Cube> own = new ArrayList<>();
		for (JsonElement cube : part.getAsJsonArray("cubes")) {
			addCube(own, cube.getAsJsonObject(), textureWidth, textureHeight);
		}
		for (ModelPart.Cube cube : own) {
			for (int side = 0; side < cube.polygons.length; side++) {
				ModelPart.Vertex[] vertices = cube.polygons[side].vertices();
				for (int i = 0; i < vertices.length; i++) {
					Vector3f at = turn.transform(new Vector3f(vertices[i].x(), vertices[i].y(), vertices[i].z())).add(pivot);
					vertices[i] = new ModelPart.Vertex(at.x, at.y, at.z, vertices[i].u(), vertices[i].v());
				}
				cube.polygons[side] = new ModelPart.Polygon(vertices, turn.transform(new Vector3f(cube.polygons[side].normal())));
			}
		}
		cubes.addAll(own);
	}

	private static ModelPart.Cube cube(JsonObject json, int textureWidth, int textureHeight, Set<Direction> faces) {
		float[] size = floats(json.getAsJsonArray("size"));
		ModelPart.Cube cube = box(json, size, textureWidth, textureHeight, faces);
		// The texture uses whole pixels per face where the cube itself has a fractional size, which a vanilla
		// cube cannot express: take the texture coordinates from a second cube of the rounded size.
		ModelPart.Cube rounded = box(json, floats(json.getAsJsonArray("uv_size")), textureWidth, textureHeight, faces);
		for (int side = 0; side < cube.polygons.length; side++) {
			ModelPart.Vertex[] vertices = cube.polygons[side].vertices();
			for (int i = 0; i < vertices.length; i++) {
				ModelPart.Vertex uv = rounded.polygons[side].vertices()[i];
				vertices[i] = vertices[i].remap(uv.u(), uv.v());
			}
		}
		return cube;
	}

	private static ModelPart.Cube box(JsonObject json, float[] size, int textureWidth, int textureHeight, Set<Direction> faces) {
		float[] origin = floats(json.getAsJsonArray("origin"));
		float[] uv = floats(json.getAsJsonArray("uv"));
		float grow = json.get("inflate").getAsFloat();
		return new ModelPart.Cube((int) uv[0], (int) uv[1], origin[0], origin[1], origin[2], size[0], size[1], size[2],
				grow, grow, grow, json.has("mirror"), textureWidth, textureHeight, faces);
	}

	private static float[] floats(JsonArray array) {
		float[] out = new float[array.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = array.get(i).getAsFloat();
		}
		return out;
	}
}
