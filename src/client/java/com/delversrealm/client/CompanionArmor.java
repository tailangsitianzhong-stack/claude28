package com.delversrealm.client;

import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.ArmorModelSet;

/**
 * Vanilla armour reshaped for the chibi body: every vanilla part is moved to the chibi joint and
 * scaled per axis, so the armour (and its textures) lines up with the chibi cubes.
 */
public final class CompanionArmor {
	/** joint x, y, z and scale x, y, z for each humanoid part (see chibi_body in tools/companion_chibi.py). */
	private static final Map<String, float[]> CHIBI = Map.of(
			"head", new float[] {0, 14, 0, 1.25f, 1.25f, 1.25f},
			"body", new float[] {0, 14, 0, 0.75f, 0.5f, 0.75f},
			"right_arm", new float[] {-ChibiHumanoidModel.SHOULDER, 15, 0, 0.75f, 0.5f, 0.75f},
			"left_arm", new float[] {ChibiHumanoidModel.SHOULDER, 15, 0, 0.75f, 0.5f, 0.75f},
			"right_leg", new float[] {-1.5f, 20, 0, 0.75f, 1 / 3f, 0.75f},
			"left_leg", new float[] {1.5f, 20, 0, 0.75f, 1 / 3f, 0.75f});

	private CompanionArmor() {}

	public static ArmorModelSet<ChibiHumanoidModel> create() {
		return HumanoidModel.createArmorMeshSet(new CubeDeformation(0.5f), new CubeDeformation(1.0f))
				.map(mesh -> new ChibiHumanoidModel(LayerDefinition.create(chibify(mesh), 64, 32).bakeRoot()));
	}

	private static MeshDefinition chibify(MeshDefinition mesh) {
		MeshDefinition out = new MeshDefinition();
		for (Map.Entry<String, PartDefinition> entry : mesh.getRoot().getChildren()) {
			float[] t = CHIBI.get(entry.getKey());
			PartDefinition part = entry.getValue();
			out.getRoot().addOrReplaceChild(entry.getKey(), t == null ? part
					: part.transformed(pose -> PartPose.offset(t[0], t[1], t[2]).scaled(t[3], t[4], t[5])));
		}
		return out;
	}
}
