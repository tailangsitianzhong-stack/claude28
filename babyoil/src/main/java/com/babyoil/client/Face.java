package com.babyoil.client;

import com.babyoil.mixin.client.ModelPartAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SnowGolemRenderState;
import net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A flat picture in front of the face of a mob. Where the face is comes from the model itself: the biggest box of the head says how wide and high, the
 * tip of the nose says how far in front. It is measured while the mob stands still, and then moves with the head.
 */
public final class Face {
	private static final Identifier SKULL = Identifier.fromNamespaceAndPath("babyoil", "textures/skull.png");
	/** So much bigger than the face, as the skull is round and the face has corners. */
	private static final float BIGGER = 1.35f;
	private static final float GAP = 0.3f;
	private static final float HELMET = 1.1f;
	/** Horns and ears beside the head. */
	private static final float HORNS = 1.1f;
	private static final float BRIM = 2.1f;
	/** Parts of a head that stick out of it. */
	private static final Pattern NOT_FACE = Pattern.compile(".*(neck|ear|horn|antenna|hat|tendril|mane|spike|tail|gill|whisker|feather|tusk|mushroom|coral|fin|stinger|inner|bridle|saddle|rein|wing|leg).*");
	/** Without a head of its own: the part that has the face. */
	private static final String[] OTHERS = {"cube", "segment0", "body"};
	private static final Pattern SIDE_EYES = Pattern.compile(".*(\\.animal\\.(?!golem|ghast)|Hoglin|Ravager|Dragon|Spider|Shulker|ZombieNautilus).*");
	private static final Map<ModelPart, List<Face>> KNOWN = new WeakHashMap<>();

	/** From the root down to the head. */
	private final List<ModelPart> path;
	/** From the place at rest to the head's own. */
	private final Matrix4f back = new Matrix4f();
	private float left = Float.MAX_VALUE, top = Float.MAX_VALUE, front = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE, rear = -Float.MAX_VALUE;
	/** A nautilus swims with its face behind. */
	private boolean behind;
	/** Animals have eyes at the sides too: the picture goes round to the side it is seen from, but never to the back. */
	private boolean turns;

	private Face(List<ModelPart> path) {
		this.path = path;
	}

	/** In the pose of the whole model. */
	public static <S extends EntityRenderState> void submit(EntityModel<?> model, S state, PoseStack pose, SubmitNodeCollector collector, boolean red) {
		float size = Grey.skull(state);
		if (state.isInvisible || size <= 0) {
			return;
		}
		@SuppressWarnings("unchecked")
		EntityModel<S> its = (EntityModel<S>) model;
		its.setupAnim(state);
		float more = more(state);
		for (Face face : KNOWN.computeIfAbsent(model.root(), root -> find(root, model.getClass()))) {
			face.submit(pose, collector, state.lightCoords, OverlayTexture.pack(0, red), more, size);
		}
	}

	/** What it wears on its head needs room behind the picture. */
	private static float more(EntityRenderState state) {
		if (state instanceof VillagerDataHolderRenderState villager && villager.getVillagerData() != null && !villager.getVillagerData().profession().is(VillagerProfession.NONE)) {
			return BRIM;
		}
		boolean helmet = state instanceof HumanoidRenderState human && !human.headEquipment.isEmpty() || state instanceof LivingEntityRenderState living && !living.headItem.isEmpty();
		return helmet || state instanceof SnowGolemRenderState ? HELMET : 0;
	}

	private void submit(PoseStack pose, SubmitNodeCollector collector, int light, int overlay, float more, float size) {
		for (ModelPart part : path) {
			if (!part.visible) {
				return;
			}
		}
		pose.pushPose();
		path.forEach(part -> part.translateAndRotate(pose));
		pose.mulPose(back);
		Vector3f way = new Vector3f(0, 0, behind ? 1 : -1);
		if (turns) {
			// the camera is where the poses begin
			Vector3f eye = pose.last().pose().invertAffine(new Matrix4f()).transformPosition(new Vector3f()).mul(16).sub((left + right) / 2, 0, (front + rear) / 2);
			eye.y = 0;
			if (eye.lengthSquared() > 0.01f) {
				way = eye.z * way.z > 0 ? eye.normalize() : new Vector3f(Math.signum(eye.x), 0, 0);
			}
		}
		float nx = way.x, nz = way.z, wide = (right - left) / 2, deep = (rear - front) / 2, high = (bottom - top) / 2;
		float across = (float) Math.hypot(wide * nz, deep * nx), out = (wide + (turns ? HORNS : 0)) * Math.abs(nx) + deep * Math.abs(nz) + GAP + more;
		float half = (Math.max(across, high) * 0.6f + Math.min(across, high) * 0.4f) * BIGGER * size;
		float x = (left + right) / 2 + nx * out, y = (top + bottom) / 2 + half * 0.06f, z = (front + rear) / 2 + nz * out;
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SKULL), (at, buffer) -> {
			for (int i = 0; i < 4; i++) {
				int u = i == 1 || i == 2 ? 1 : 0, v = i > 1 ? 1 : 0;
				float aside = half * (1 - 2 * u);
				buffer.addVertex(at, (x - nz * aside) / 16, (y + half * (2 * v - 1)) / 16, (z + nx * aside) / 16).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(at, nx, 0, nz);
			}
		});
		pose.popPose();
	}

	private static List<Face> find(ModelPart root, Class<?> model) {
		List<Face> faces = new ArrayList<>();
		switch (model.getSimpleName()) {
			case "GolemModel" -> faces.add(measured(root, "head", false).is(-9, -19, -6, 9, 0, 6));
			case "WitherBossModel" -> {
				for (String head : List.of("center_head", "right_head", "left_head")) {
					faces.add(measured(root, head, true));
				}
			}
			case "ShulkerModel" -> {
				faces.add(measured(root, "head", true));
				faces.add(measured(root, "lid", true));
			}
			case "AbstractEquineModel", "HorseModel", "DonkeyModel", "BabyHorseModel", "BabyDonkeyModel" -> faces.add(measured(root, "head_parts", false));
			// the neck belongs to the head
			case "AdultCamelModel" -> faces.add(measured(root, "head", false).is(-3.5f, -21, -21, 3.5f, -14, -8));
			case "BabyCamelModel" -> faces.add(measured(root, "head", false).is(-2.5f, -12, -10.5f, 2.5f, -7, -2.5f));
			case "LlamaModel" -> faces.add(measured(root, "head", false).is(-4, -16, -10, 4, -8, 0));
			case "BabyLlamaModel" -> faces.add(measured(root, "head", false).is(-3, -9, -7, 3, -3, 0));
			// its eyes are far behind its nose: more of it, or they look over the edge
			case "EnderDragonModel" -> faces.add(measured(root, "head", false).is(-11, -14, -24, 11, 9, 6));
			case "MagmaCubeModel" -> faces.add(measured(root, "cube3", false).is(-4, 16, -4, 4, 24, 4));
			case "SlimeModel" -> faces.add(measured(root, "cube", false).is(-4, 16, -4, 4, 24, 4));
			case "SquidModel" -> {
				Face face = measured(root, "body", false);
				// its eyes are low
				faces.add(path(root, "body").getLast().getInitialPose().y() < 10 ? face.is(-6, -5, -6, 6, 7, 6) : face.is(-4, -4, -4, 4, 4, 4));
			}
			case "HoglinModel", "BabyHoglinModel" -> {
				Face face = measured(root, "head", true);
				face.front -= 2.5f; // the tusks
				faces.add(face);
			}
			case "GuardianModel" -> faces.add(measured(root, "head", false).is(-6, 10, -9.2f, 6, 22, 8));
			case "NautilusModel" -> {
				Face face = measured(root, "body", true);
				face.behind = true;
				faces.add(face);
			}
			default -> {
				Face face = measured(root, "head", true);
				for (int i = 0; face == null && i < OTHERS.length; i++) {
					face = measured(root, OTHERS[i], true);
				}
				if (face != null) {
					faces.add(face);
				}
			}
		}
		faces.removeIf(face -> face == null || face.right < face.left);
		boolean turns = SIDE_EYES.matcher(model.getName()).matches();
		faces.forEach(face -> face.turns = turns);
		return faces;
	}

	private record Box(float left, float top, float front, float right, float bottom, float rear, boolean eye) {
		float size() {
			return (right - left) * (bottom - top) * (rear - front);
		}
	}

	/** Null if there is no such part. */
	private static Face measured(ModelPart root, String name, boolean own) {
		List<ModelPart> path = path(root, name);
		if (path == null) {
			return null;
		}
		Face face = new Face(path);
		Matrix4f rest = new Matrix4f();
		path.forEach(part -> rest(rest, part));
		rest.invert(face.back);
		// boxes count in sixteenths of a block, poses in blocks
		face.back.setTranslation(face.back.m30() / 16, face.back.m31() / 16, face.back.m32() / 16);
		List<Box> boxes = new ArrayList<>();
		boxes(path.getLast(), rest, boxes, own, false);
		float biggest = (float) boxes.stream().mapToDouble(Box::size).max().orElse(0);
		for (Box box : boxes) {
			if (box.eye || box.size() > biggest * 0.3f) {
				face.left = Math.min(face.left, box.left);
				face.top = Math.min(face.top, box.top);
				face.right = Math.max(face.right, box.right);
				face.bottom = Math.max(face.bottom, box.bottom);
			}
			face.front = Math.min(face.front, box.front);
			face.rear = Math.max(face.rear, box.rear);
		}
		return face;
	}

	/** Told by hand, in the numbers of the head itself. */
	private Face is(float left, float top, float front, float right, float bottom, float rear) {
		this.left = left;
		this.top = top;
		this.front = front;
		this.right = right;
		this.bottom = bottom;
		this.rear = rear;
		back.identity();
		return this;
	}

	/** The nearest to the root first. */
	private static List<ModelPart> path(ModelPart root, String name) {
		Deque<List<ModelPart>> next = new ArrayDeque<>(List.of(List.of(root)));
		while (!next.isEmpty()) {
			List<ModelPart> path = next.poll();
			for (Map.Entry<String, ModelPart> child : children(path.getLast()).entrySet()) {
				List<ModelPart> longer = new ArrayList<>(path);
				longer.add(child.getValue());
				if (child.getKey().equals(name)) {
					return longer;
				}
				next.add(longer);
			}
		}
		return null;
	}

	private static void boxes(ModelPart part, Matrix4f at, List<Box> boxes, boolean own, boolean eye) {
		if (own) {
			for (ModelPart.Cube cube : ((ModelPartAccessor) (Object) part).babyoil$cubes()) {
				if (cube.maxX - cube.minX < 0.01f || cube.maxY - cube.minY < 0.01f || cube.maxZ - cube.minZ < 0.01f) {
					continue;
				}
				Vector3f low = new Vector3f(), high = new Vector3f();
				at.transformAab(cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ, low, high);
				boxes.add(new Box(low.x, low.y, low.z, high.x, high.y, high.z, eye));
			}
		}
		children(part).forEach((name, child) -> {
			if (!NOT_FACE.matcher(name).matches()) {
				boxes(child, rest(new Matrix4f(at), child), boxes, true, name.endsWith("_eye"));
			}
		});
	}

	private static Map<String, ModelPart> children(ModelPart part) {
		return ((ModelPartAccessor) (Object) part).babyoil$children();
	}

	private static Matrix4f rest(Matrix4f at, ModelPart part) {
		PartPose pose = part.getInitialPose();
		return at.translate(pose.x(), pose.y(), pose.z()).rotate(new Quaternionf().rotationZYX(pose.zRot(), pose.yRot(), pose.xRot())).scale(pose.xScale(), pose.yScale(), pose.zScale());
	}
}
