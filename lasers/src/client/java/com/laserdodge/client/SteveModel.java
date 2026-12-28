package com.laserdodge.client;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The game's own figure of a player, but one whose parts may go anywhere. */
final class SteveModel extends Model<Pose> {
	private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
	private final ModelPart[] parts = new ModelPart[PARTS.length];

	SteveModel() {
		super(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64).bakeRoot(), RenderTypes::entityTranslucent);
		for (int i = 0; i < PARTS.length; i++) {
			parts[i] = root.getChild(PARTS[i]);
		}
	}

	@Override
	public void setupAnim(Pose pose) {
		super.setupAnim(pose);
		for (int i = 0; i < parts.length; i++) {
			ModelPart part = parts[i];
			part.x += pose.get(i, Pose.X);
			part.y += pose.get(i, Pose.Y);
			part.z += pose.get(i, Pose.Z);
			part.xRot = pose.get(i, Pose.TURN_X);
			part.yRot = pose.get(i, Pose.TURN_Y);
			part.zRot = pose.get(i, Pose.TURN_Z);
		}
	}
}
