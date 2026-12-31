package com.trial;

import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

/** Writes down the shapes of the monsters, as the game has them: every face with its place on the skin, and where each part is joined. */
final class Models {
	static void write() {
		Map<String, ModelLayerLocation> all = new LinkedHashMap<>();
		all.put("zombie_baby", ModelLayers.ZOMBIE_BABY);
		all.put("husk", ModelLayers.HUSK);
		all.put("stray", ModelLayers.STRAY);
		all.put("stray_outer", ModelLayers.STRAY_OUTER_LAYER);
		all.put("bogged", ModelLayers.BOGGED);
		all.put("bogged_outer", ModelLayers.BOGGED_OUTER_LAYER);
		all.put("spider", ModelLayers.SPIDER);
		all.put("breeze", ModelLayers.BREEZE);
		all.put("breeze_wind", ModelLayers.BREEZE_WIND);
		all.put("breeze_eyes", ModelLayers.BREEZE_EYES);
		List<String> lines = new ArrayList<>();
		all.forEach((name, layer) -> {
			ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(layer);
			lines.add("model\t" + name);
			root.visit(new PoseStack(), (pose, path, index, cube) -> {
				Vector3f at = pose.pose().transformPosition(0, 0, 0, new Vector3f());
				lines.add(String.format(Locale.ROOT, "part\t%s\t%d\t%.4f\t%.4f\t%.4f", path.isEmpty() ? "/" : path, index, at.x * 16, at.y * 16, at.z * 16));
				for (ModelPart.Polygon face : cube.polygons) {
					StringBuilder line = new StringBuilder("face");
					for (ModelPart.Vertex v : face.vertices()) {
						Vector3f p = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
						line.append(String.format(Locale.ROOT, "\t%.4f\t%.4f\t%.4f\t%.6f\t%.6f", p.x * 16, p.y * 16, p.z * 16, v.u(), v.v()));
					}
					lines.add(line.toString());
				}
			});
		});
		try {
			Path folder = Path.of(Trial.word("TRIAL_OUT", "out"));
			Files.createDirectories(folder);
			Files.write(folder.resolve("models.txt"), lines);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		System.out.println("[trial] models " + all.size());
	}
}
