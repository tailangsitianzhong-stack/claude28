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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * A companion model read from {@code assets/delversrealm/companion_models/<job>.json}, which
 * tools/companion_chibi.py writes together with the matching textures.
 */
public final class CompanionGeometry {
	private final ModelPart root;
	private final Map<String, List<String>> paths;

	private CompanionGeometry(ModelPart root, Map<String, List<String>> paths) {
		this.root = root;
		this.paths = paths;
	}

	public ModelPart root() {
		return root;
	}

	/** The part with this name anywhere in the model, or null. */
	public ModelPart find(String name) {
		List<String> path = paths.get(name);
		if (path == null) {
			return null;
		}
		ModelPart part = root;
		for (String step : path) {
			part = part.getChild(step);
		}
		return part;
	}

	public static CompanionGeometry load(String job) {
		String resource = "/assets/delversrealm/companion_models/" + job + ".json";
		try (InputStream in = CompanionGeometry.class.getResourceAsStream(resource)) {
			if (in == null) {
				throw new IllegalStateException("missing companion model " + resource);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
				JsonArray texture = json.getAsJsonArray("texture");
				MeshDefinition mesh = new MeshDefinition();
				Map<String, List<String>> paths = new HashMap<>();
				for (JsonElement part : json.getAsJsonArray("parts")) {
					addPart(mesh.getRoot(), part.getAsJsonObject(), new ArrayList<>(), paths);
				}
				ModelPart root = LayerDefinition.create(mesh, texture.get(0).getAsInt(), texture.get(1).getAsInt()).bakeRoot();
				return new CompanionGeometry(root, paths);
			}
		} catch (IOException e) {
			throw new IllegalStateException("cannot read companion model " + resource, e);
		}
	}

	private static void addPart(PartDefinition parent, JsonObject json, List<String> parentPath, Map<String, List<String>> paths) {
		String name = json.get("name").getAsString();
		CubeListBuilder cubes = CubeListBuilder.create();
		for (JsonElement element : json.getAsJsonArray("cubes")) {
			JsonObject cube = element.getAsJsonObject();
			float[] origin = floats(cube.getAsJsonArray("origin"));
			float[] size = floats(cube.getAsJsonArray("size"));
			float[] uv = floats(cube.getAsJsonArray("uv"));
			cubes.texOffs((int) uv[0], (int) uv[1]).addBox(origin[0], origin[1], origin[2], size[0], size[1], size[2],
					new CubeDeformation(cube.get("inflate").getAsFloat()));
		}
		float[] pivot = floats(json.getAsJsonArray("pivot"));
		float[] rot = floats(json.getAsJsonArray("rotation"));
		PartDefinition part = parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2],
				(float) Math.toRadians(rot[0]), (float) Math.toRadians(rot[1]), (float) Math.toRadians(rot[2])));
		List<String> path = new ArrayList<>(parentPath);
		path.add(name);
		paths.put(name, List.copyOf(path));
		for (JsonElement child : json.getAsJsonArray("children")) {
			addPart(part, child.getAsJsonObject(), path, paths);
		}
	}

	private static float[] floats(JsonArray array) {
		float[] out = new float[array.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = array.get(i).getAsFloat();
		}
		return out;
	}
}
