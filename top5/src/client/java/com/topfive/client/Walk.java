package com.topfive.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.topfive.Sets;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Number 3: it stands in the dark, and the camera goes around it. Counted in pictures of the video, and without any sound. */
final class Walk extends Clip {
	/** Which way it is seen, from how far, then where in the picture: to its right, and the top of its head from above. How much it is turned away. */
	private final Keys round = new Keys(new double[] {664, 180, 3.6, 0.56, 0.12, 86}, new double[] {672, 180, 3.6, 0.54, 0.135, 86}, new double[] {680, 180, 3.58, 0.51, 0.165, 85}, new double[] {689, 180, 3.58, 0.5, 0.165, 85},
			new double[] {696, 180, 3.56, 0.57, 0.15, 85}, new double[] {706, 180, 3.55, 0.58, 0.155, 86}, new double[] {713, 180, 3.5, 0.62, 0.1, 86}, new double[] {720, 180, 3.45, 0.66, 0.1, 87}, new double[] {729, 180, 3.4, 0.6, 0.105, 87},
			new double[] {736, 180, 3.36, 0.55, 0.105, 87}, new double[] {744, 180, 3.25, 0.66, 0.12, 88}, new double[] {752, 180, 3.1, 0.55, 0.14, 88}, new double[] {760, 180, 2.9, 0.44, 0.09, 88}, new double[] {768, 180.5, 2.6, 0.45, 0, 87},
			new double[] {776, 181, 2.4, 0.4, -0.02, 84}, new double[] {783, 182, 2.3, 0.28, -0.05, 80}, new double[] {785, 183, 2.25, 0.18, -0.05, 78}, new double[] {788, 185, 2.18, 0.1, 0, 74}, new double[] {791, 187, 2.12, 0.09, 0.03, 70},
			new double[] {797, 191, 2.08, 0.19, 0.13, 62}, new double[] {804, 195, 2.02, 0.23, 0.1, 54}, new double[] {808, 198, 1.98, 0.28, 0.05, 47}, new double[] {813, 202, 1.96, 0.27, 0.05, 40}, new double[] {817, 205, 1.94, 0.31, 0.07, 33},
			new double[] {821, 208, 1.9, 0.33, 0.08, 24}, new double[] {825, 211, 1.88, 0.2, 0.08, 14}, new double[] {832, 215, 1.85, 0.15, 0.08, 5});
	private static final double EYE = 1.7;
	/** Half of the picture, at one block from the eye. */
	private static final double HALF = Math.tan(Math.toRadians(26));

	Walk() {
		super(2, 664, 833, 392);
	}

	@Override
	Shot shot(float t) {
		float f = t * Cards.FPS;
		double from = Math.toRadians(round.get(f, 1));
		double far = round.get(f, 2);
		double aside = Math.toDegrees(Math.atan((round.get(f, 3) - 0.5) * 2 * HALF * wide / 720));
		double up = Math.toDegrees(Math.atan((0.5 - round.get(f, 4)) * 2 * HALF) - Math.atan((2 - EYE) / (far - 0.1)));
		return new Shot(here(Math.sin(from) * far, EYE, -Math.cos(from) * far), (float) (round.get(f, 1) - aside), (float) up, 0, 52);
	}

	private Pose skeleton(float t) {
		float f = t * Cards.FPS;
		double near = Mth.clamp((f - 780) / 50, 0, 1);
		double breath = Math.sin(f * 0.13);
		return stands(0, 0, 0, round.get(f, 1) - 180 + round.get(f, 5)).chest(3 + breath, -6 * near, 0).head(-2 + breath, 10 * Math.sin(near * Math.PI), 5 * Math.sin(near * Math.PI)).jaw(5)
				.right(6 + breath, 5, 0, 10).left(-4 - breath, 5, 0, 10).legs(-9, 1, 3, 10, 1, 5).onFloor(Sets.FLOOR);
	}

	private Role standing(Boxes boxes, double x, double y, double z, double yaw) {
		Vec3 at = here(x, y, z);
		return new Thing(boxes, t -> at, (float) yaw, 1);
	}

	@Override
	List<Role> cast() {
		return List.of(new Skeleton(Bones.ROSY, this::skeleton) {
			@Override
			public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
				// the closer, the more it shines
				int bright = Math.round(Mth.clamp(13 + (t * Cards.FPS - 740) / 20, 13, 15));
				super.draw(t, poses, nodes, bright << 20 | bright << 4, camera);
			}
		}, new Thing(Props.STRIP, t -> t * Cards.FPS < 780 ? here(0, 2.5, -2.98) : null, 0, 1), standing(Props.CARPET, -0.5, 0.01, 0.5, 0), standing(Props.CLOTHES, -0.75, 0, -1.3, 10), standing(Props.BAG, 0.95, 0, -0.15, 25), standing(Props.CABLE, 0.72, 0, 0.7, 0), standing(Props.CABLE, 2.4, 0, -1.4, 60),
				standing(Props.TOY, 2.4, 0, -1.05, 50), standing(Props.POSTER, 3.97, 1.3, -2.2, 90), standing(Props.POSTER, 3.97, 1.1, 0.4, 90));
	}
}
