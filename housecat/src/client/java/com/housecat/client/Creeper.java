package com.housecat.client;

import static com.housecat.client.Limbs.v;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The game's own creeper, but it can be turned any way, and its head is not as firm as one thinks. */
final class Creeper implements Role {
	private static final Identifier SKIN = Identifier.withDefaultNamespace("textures/entity/creeper/creeper.png");
	/** Half of how high it is. */
	static final float HALF = 0.8125f;
	private static ModelPart root;

	/**
	 * Its middle, and how it is turned there; how far it swells, 0 to 1, and whether it flashes then; how its legs go and how much they kick; where its head looks; how far
	 * the head and the rest are away from where they should be; and how far the rest hangs down from where its feet are held, in degrees.
	 */
	record Now(Vec3 middle, Quaternionf turned, float swells, boolean flashes, float legs, float brisk, float kicks, float nod, float look, float head, float rest, float hangs, float tips) {}

	private final Function<Float, Now> does;
	private final Function<Float, Vec3> stands;

	/** What it does; and what it stands on, or would: there it is as light as there. */
	Creeper(Function<Float, Now> does, Function<Float, Vec3> stands) {
		this.does = does;
		this.stands = stands;
	}

	/** Where a point of it is in the world: so far up from its middle, either of its head or of the rest. */
	static Vec3 point(Now now, double up, boolean head) {
		Vector3f at = head ? v(0, up + now.head, 0) : v(0, up - now.rest, 0);
		now.turned.transform(at);
		return now.middle.add(at.x, at.y, at.z);
	}

	@Override
	public Vec3 at(float t) {
		return stands.apply(t);
	}

	@Override
	public float shadow() {
		return 0.5f;
	}

	@Override
	public void draw(float t, PoseStack poses, SubmitNodeCollector nodes, int light, CameraRenderState camera) {
		if (root == null) {
			root = CreeperModel.createBodyLayer(CubeDeformation.NONE).bakeRoot();
			root.getAllParts().forEach(part -> part.setPos(0, 0, 0));
		}
		Now now = does.apply(t);
		Vec3 from = stands.apply(t);
		float g = now.swells;
		float white = !now.flashes || (int) (g * 10) % 2 == 0 ? 0 : Mth.clamp(g, 0.5f, 1);
		int overlay = OverlayTexture.pack(OverlayTexture.u(white), OverlayTexture.v(false));
		RenderType type = RenderTypes.entityCutout(SKIN);
		poses.pushPose();
		poses.translate(now.middle.x - from.x, now.middle.y - from.y, now.middle.z - from.z);
		poses.mulPose(now.turned);
		// it swells from its feet up
		float wobble = 1 + Mth.sin(g * 100) * g * 0.01f;
		g = g * g * g * g;
		poses.translate(0, -HALF, 0);
		poses.scale((1 + g * 0.4f) * wobble, (1 + g * 0.1f) / wobble, (1 + g * 0.4f) * wobble);

		// the head, in pixels from the feet up
		poses.pushPose();
		poses.translate(0, now.head + 18 / 16f, 0);
		poses.translate(0, 0.25f, 0);
		poses.mulPose(Axis.ZP.rotationDegrees(now.tips));
		poses.translate(0, -0.25f, 0);
		poses.mulPose(Axis.YP.rotationDegrees(-now.look));
		poses.mulPose(Axis.XP.rotationDegrees(now.nod));
		poses.scale(-1, -1, 1);
		poses.mulPose(Axis.YP.rotationDegrees(180));
		nodes.submitModelPart(root.getChild("head"), poses, type, light, overlay, null);
		poses.popPose();

		// all the rest, which hangs from its feet if somebody holds them
		poses.pushPose();
		poses.translate(0, -now.rest, 0);
		poses.mulPose(Axis.ZP.rotationDegrees(now.hangs));
		poses.pushPose();
		poses.translate(0, 18 / 16f, 0);
		poses.scale(-1, -1, 1);
		poses.mulPose(Axis.YP.rotationDegrees(180));
		nodes.submitModelPart(root.getChild("body"), poses, type, light, overlay, null);
		poses.popPose();
		for (int i = 0; i < 4; i++) {
			boolean left = i % 2 == 0;
			boolean front = i < 2;
			float swing = Mth.cos(now.legs * 0.6662f + (left == front ? 0 : Mth.PI)) * 80 * now.brisk;
			swing += now.kicks * Mth.sin(t * (31 + i * 3.7f) + i * 2.1f);
			poses.pushPose();
			poses.translate(left ? 2 / 16f : -2 / 16f, 6 / 16f, front ? 4 / 16f : -4 / 16f);
			poses.mulPose(Axis.XP.rotationDegrees(swing));
			poses.mulPose(Axis.ZP.rotationDegrees(now.kicks * 0.35f * Mth.sin(t * (27 + i * 2.9f) + i)));
			poses.scale(-1, -1, 1);
			poses.mulPose(Axis.YP.rotationDegrees(180));
			nodes.submitModelPart(root.getChild((left ? "left" : "right") + (front ? "_front" : "_hind") + "_leg"), poses, type, light, overlay, null);
			poses.popPose();
		}
		poses.popPose();
		poses.popPose();
	}
}
