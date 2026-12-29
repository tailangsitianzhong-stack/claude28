package com.chaos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Something that flies, until it does not: it goes its way, leaves smoke behind it, and comes to pieces where it hits the ground. */
public final class Machine implements Prop {
	/** Where it is and how it lies in the air: turned, nose down, and on its side, in degrees. */
	public record Pose(Vec3 at, float yaw, float pitch, float roll) {}

	private static final int DAY = LightCoordsUtil.pack(0, 15);
	private static final int FIRE = LightCoordsUtil.pack(15, 15);

	private final List<Box> boxes;
	private final Function<Float, Pose> way;
	private final float from;
	private final float crash;
	private final Vec3 burns;
	private final double thrown;
	/** For each box: how it flies off, and how it tumbles. */
	private final List<Vec3> off = new ArrayList<>();
	private final List<Vec3> tumbles = new ArrayList<>();

	/** From when it is seen, when it hits, where on it it burns, and how fast its pieces fly. */
	public Machine(List<Box> boxes, Function<Float, Pose> way, float from, float crash, Vec3 burns, double thrown, long seed) {
		this.boxes = boxes;
		this.way = way;
		this.from = from;
		this.crash = crash;
		this.burns = burns;
		this.thrown = thrown;
		Random random = new Random(seed);
		for (int i = 0; i < boxes.size(); i++) {
			off.add(new Vec3(random.nextGaussian(), 0.9 + random.nextDouble() * 1.2, random.nextGaussian()));
			tumbles.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(300));
		}
	}

	public Vec3 at(float seconds) {
		return way.apply(Math.clamp(seconds, from, crash)).at();
	}

	public boolean flies(float seconds) {
		return seconds >= from && seconds < crash;
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		if (seconds < from) {
			return;
		}
		Pose pose = way.apply(Math.min(seconds, crash));
		if (seconds < crash) {
			poses.pushPose();
			turn(poses, pose, eye);
			for (Box box : boxes) {
				poses.pushPose();
				spin(poses, box, seconds);
				submit(poses, nodes, box, 0xffffffff, DAY);
				poses.popPose();
			}
			poses.popPose();
		} else {
			for (int i = 0; i < boxes.size(); i++) {
				piece(poses, nodes, eye, pose, i, seconds - crash);
			}
		}
		trail(poses, nodes, eye, seconds);
	}

	private static void turn(PoseStack poses, Pose pose, Vec3 eye) {
		poses.translate(pose.at.x - eye.x, pose.at.y - eye.y, pose.at.z - eye.z);
		poses.mulPose(Axis.YP.rotationDegrees(-pose.yaw));
		poses.mulPose(Axis.XP.rotationDegrees(pose.pitch));
		poses.mulPose(Axis.ZP.rotationDegrees(pose.roll));
	}

	private static void spin(PoseStack poses, Box box, float seconds) {
		if (box.turns() == ' ') {
			return;
		}
		float x = (box.x0() + box.x1()) / 2;
		float y = (box.y0() + box.y1()) / 2;
		float z = (box.z0() + box.z1()) / 2;
		poses.translate(x, y, z);
		switch (box.turns()) {
			case 'm' -> poses.mulPose(Axis.YP.rotationDegrees(seconds * 1130));
			case 't' -> poses.mulPose(Axis.XP.rotationDegrees(seconds * 1900));
			default -> poses.mulPose(Axis.ZP.rotationDegrees(seconds * 1500));
		}
		poses.translate(-x, -y, -z);
	}

	private void piece(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, Pose pose, int i, float age) {
		Box box = boxes.get(i);
		Vec3 middle = new Vec3((box.x0() + box.x1()) / 2, (box.y0() + box.y1()) / 2, (box.z0() + box.z1()) / 2);
		Vec3 start = pose.at.add(middle.xRot((float) -Math.toRadians(pose.pitch)).yRot((float) -Math.toRadians(pose.yaw)));
		double fast = thrown / (1 + Math.sqrt(box.volume()) * 0.5);
		Vec3 go = off.get(i).scale(fast);
		double lands = (go.y + Math.sqrt(go.y * go.y + 2 * 20 * Math.max(0.5, start.y - pose.at.y + 1))) / 20;
		double t = Math.min(age, lands);
		Vec3 now = start.add(go.x * t, go.y * t - 10 * t * t, go.z * t);
		int ground = Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(now.x), Mth.floor(now.z));
		double low = ground + Math.min(box.x1() - box.x0(), Math.min(box.y1() - box.y0(), box.z1() - box.z0())) / 2;
		if (age >= lands || now.y < low) {
			now = new Vec3(now.x, low, now.z);
		}
		Vec3 tumble = tumbles.get(i).scale(t / (1 + box.volume() * 0.12));
		poses.pushPose();
		poses.translate(now.x - eye.x, now.y - eye.y, now.z - eye.z);
		poses.mulPose(Axis.YP.rotationDegrees((float) (tumble.y - pose.yaw)));
		poses.mulPose(Axis.XP.rotationDegrees((float) (tumble.x + pose.pitch)));
		poses.mulPose(Axis.ZP.rotationDegrees((float) (tumble.z + pose.roll)));
		poses.translate(-middle.x, -middle.y, -middle.z);
		int burnt = (int) (255 * Mth.lerp(Math.min(1, age * 3), 1, 0.33f));
		submit(poses, nodes, box, 0xff000000 | burnt << 16 | burnt << 8 | burnt, DAY);
		poses.popPose();
	}

	/** Puffs that stay where they were left, burning first and then only smoke. */
	private void trail(PoseStack poses, SubmitNodeCollector nodes, Vec3 eye, float seconds) {
		float apart = 0.022f;
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern("white_concrete_powder")), (pose, buffer) -> {
			int last = (int) ((Math.min(seconds, crash) - from) / apart);
			for (int i = Math.max(0, (int) ((seconds - from - 2.6f) / apart)); i <= last; i++) {
				float then = from + i * apart;
				float age = seconds - then;
				Pose was = way.apply(then);
				Vec3 at = was.at.add(burns.xRot((float) -Math.toRadians(was.pitch)).yRot((float) -Math.toRadians(was.yaw)));
				Random random = new Random(i * 7919L);
				double wide = 0.25 + age * 0.7;
				at = at.add(random.nextGaussian() * wide * 0.6, age * 1.3 + random.nextGaussian() * wide * 0.5, random.nextGaussian() * wide * 0.6);
				float size = (0.35f + Math.min(age, 0.8f) * 1.1f) * (1 - Math.max(0, age - 1.2f) / 1.4f) * (0.6f + random.nextFloat() * 0.6f);
				if (size > 0.02f) {
					cube(pose, buffer, at.subtract(eye), size, Fireball.burns(age * 2.4f, 0.24f + random.nextFloat() * 0.2f), age < 0.35f ? FIRE : DAY);
				}
			}
		});
	}

	static void cube(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, Vec3 at, float size, int color, int light) {
		float half = size / 2;
		Box.draw(pose, buffer, (float) at.x - half, (float) at.y - half, (float) at.z - half, (float) at.x + half, (float) at.y + half, (float) at.z + half, color, light);
	}

	private static void submit(PoseStack poses, SubmitNodeCollector nodes, Box box, int color, int light) {
		nodes.submitCustomGeometry(poses, RenderTypes.entityCutout(Box.pattern(box.block())), (pose, buffer) -> box.draw(pose, buffer, color, light));
	}

	/** Nose to +z, eleven blocks long. */
	public static List<Box> helicopter() {
		String body = "green_terracotta";
		String dark = "gray_concrete";
		String glass = "black_stained_glass";
		List<Box> all = new ArrayList<>(List.of(
				Box.of(-1.15, 0.5, -2.2, 1.15, 1.5, 2.0, body), Box.of(-1.15, 2.4, -2.2, 1.15, 2.8, 1.8, body), Box.of(-1.15, 1.5, -2.2, 1.15, 2.4, -0.9, body),
				Box.of(-1.0, 0.6, 2.0, 1.0, 1.5, 3.2, body), Box.of(-0.7, 0.7, 3.2, 0.7, 1.3, 3.7, dark), Box.of(-1.0, 1.5, 1.2, 1.0, 2.4, 2.4, "light_blue_terracotta"), Box.of(-0.9, 1.5, 2.4, 0.9, 2.0, 2.9, "light_blue_terracotta"),
				Box.of(-1.05, 1.5, -0.9, 1.05, 2.4, 1.2, "black_concrete"), Box.of(-1.16, 1.5, 0.1, 1.16, 2.4, 0.3, body),
				Box.of(-0.7, 2.8, -1.9, 0.7, 3.4, 0.9, dark), Box.of(-0.15, 3.4, -0.35, 0.15, 3.9, -0.05, dark),
				Box.of(-0.4, 1.6, -4.4, 0.4, 2.5, -2.2, body), Box.of(-0.3, 1.8, -7.0, 0.3, 2.4, -4.4, body), Box.of(-0.12, 1.8, -7.9, 0.12, 4.0, -6.9, body), Box.of(-1.3, 2.0, -6.6, 1.3, 2.12, -5.9, body),
				Box.of(-1.35, 0, -2.0, -1.2, 0.15, 2.6, dark), Box.of(1.2, 0, -2.0, 1.35, 0.15, 2.6, dark), Box.of(-1.3, 0.15, -1.3, -1.15, 0.6, -1.15, dark), Box.of(1.15, 0.15, -1.3, 1.3, 0.6, -1.15, dark),
				Box.of(-1.3, 0.15, 1.4, -1.15, 0.6, 1.55, dark), Box.of(1.15, 0.15, 1.4, 1.3, 0.6, 1.55, dark),
				Box.of(-6.2, 3.85, -0.45, 6.2, 3.93, 0.05, "black_concrete").turning('m'), Box.of(-0.25, 3.85, -6.4, 0.25, 3.93, 6.0, "black_concrete").turning('m'),
				Box.of(0.14, 2.2, -7.5, 0.22, 5.0, -7.25, "black_concrete").turning('t')));
		return all;
	}

	/** An old one for freight, nose to +z, twenty blocks long and wider than that. */
	public static List<Box> plane() {
		String body = "light_gray_concrete";
		String belly = "gray_concrete";
		String band = "orange_terracotta";
		List<Box> all = new ArrayList<>(List.of(
				Box.of(-1.5, 0.4, -5, 1.5, 0.9, 6.5, belly), Box.of(-1.9, 0.9, -5, 1.9, 2.9, 0, body), Box.of(-1.9, 0.9, 0, 1.9, 2.9, 6.5, body), Box.of(-1.5, 2.9, -5, 1.5, 3.5, 6.5, body),
				Box.of(-1.92, 1.7, -3.5, 1.92, 2.1, 5.5, band),
				Box.of(-1.5, 0.7, 6.5, 1.5, 2.3, 8.2, body), Box.of(-1.0, 0.9, 8.2, 1.0, 1.9, 9.1, belly), Box.of(-1.3, 2.3, 6.5, 1.3, 3.1, 7.4, "black_concrete"),
				Box.of(-1.3, 1.2, -8, 1.3, 3.3, -5, body), Box.of(-0.8, 1.9, -10.5, 0.8, 3.3, -8, body),
				Box.of(-7, 3.3, -0.6, 0, 3.75, 2.6, body), Box.of(0, 3.3, -0.6, 7, 3.75, 2.6, body), Box.of(-13, 3.35, -0.2, -7, 3.7, 2.0, body), Box.of(7, 3.35, -0.2, 13, 3.7, 2.0, body),
				Box.of(-13.02, 3.33, -0.22, -11.6, 3.72, 2.02, band), Box.of(11.6, 3.33, -0.22, 13.02, 3.72, 2.02, band),
				Box.of(-0.25, 3.3, -10.6, 0.25, 7.6, -7.9, body), Box.of(-0.27, 6.0, -10.62, 0.27, 7.0, -7.88, band), Box.of(-5, 3.0, -10.3, 5, 3.3, -8.3, body)));
		for (double x : new double[] {-9, -4.6, 4.6, 9}) {
			all.add(Box.of(x - 0.55, 2.5, 0.2, x + 0.55, 3.6, 3.6, belly));
			all.add(Box.of(x - 1.9, 2.9, 3.62, x + 1.9, 3.2, 3.72, "black_concrete").turning('p'));
			all.add(Box.of(x - 0.15, 1.15, 3.64, x + 0.15, 4.95, 3.74, "black_concrete").turning('p'));
		}
		return all;
	}
}
