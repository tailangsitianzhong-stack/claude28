package com.housecat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** The cat dances in front of nothing at all but one colour, to be cut out. Only for the film. */
final class Dance extends Clip {
	private static final Moves MOVES = new Moves();
	private static final Vec3 EYE = com.housecat.Stage.STANDS[0].add(0, 30, 0);
	private static final int BLANK = 0xff0000ff;

	Dance() {
		super(0, 0, MOVES.lasts());
	}

	@Override
	Shot shot(float t, boolean upright) {
		return new Shot(EYE, 180, 0, 0, MOVES.fov);
	}

	@Override
	long day(float t) {
		return 6000;
	}

	@Override
	List<Role> cast() {
		return List.of(new Role() {
			@Override
			public Vec3 at(float t) {
				return EYE;
			}

			@Override
			public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
				nodes.submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, to) -> {
					to.addVertex(pose, -30, -30, -9).setColor(BLANK);
					to.addVertex(pose, 30, -30, -9).setColor(BLANK);
					to.addVertex(pose, 30, 30, -9).setColor(BLANK);
					to.addVertex(pose, -30, 30, -9).setColor(BLANK);
				});
				Cat.dances(MOVES.at(t), MOVES.pixel, poses, nodes, 0xf000f0);
			}
		});
	}
}
