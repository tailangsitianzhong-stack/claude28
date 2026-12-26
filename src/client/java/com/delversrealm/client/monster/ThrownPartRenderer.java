package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.client.RealmGeometry;
import com.delversrealm.enemy.DungeonMonster;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Objects;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** Draws a weapon that a monster has thrown: the very one it held a moment ago. */
public class ThrownPartRenderer<E extends Entity> extends EntityRenderer<E, ThrownPartRenderer.State> {
	public static class State extends EntityRenderState {
		float yaw;
		float pitch;
		boolean infused;
	}

	private final ModelPart part;
	private final RenderType look;
	/** Out of the hand of one from the harder form of its dungeon. */
	private final ModelPart infusedPart;
	private final RenderType infusedLook;
	private final float size;
	/** How far above the hand that holds it its middle lies, and how far to the side, in blocks. */
	private final float up;
	private final float aside;
	/** Degrees a tick it turns end over end; 0: it points where it flies. */
	private final float spins;

	/** As {@code spins}: it flies the way it was held, upright. */
	public static final float UPRIGHT = -1.0f;

	public ThrownPartRenderer(EntityRendererProvider.Context context, String monster, String bone, float size, float up, float aside, float spins) {
		super(context);
		this.part = part(monster, bone);
		this.look = look(monster);
		String infused = Objects.requireNonNullElse(RealmGeometry.infused(monster), monster);
		this.infusedPart = part(infused, bone);
		this.infusedLook = look(infused);
		this.size = size;
		this.up = up;
		this.aside = aside;
		this.spins = spins;
	}

	/** That bone of a monster alone, not turned. */
	static ModelPart part(String monster, String bone) {
		ModelPart part = RealmGeometry.wildMonster(monster, false).find(bone);
		part.setPos(0.0f, 0.0f, 0.0f);
		part.setRotation(0.0f, 0.0f, 0.0f);
		return part;
	}

	static RenderType look(String monster) {
		return RenderTypes.entityCutout(DelversRealm.id("textures/entity/monster/" + monster + ".png"));
	}

	static boolean isInfused(Entity thrown) {
		return thrown instanceof Projectile projectile && projectile.getOwner() instanceof DungeonMonster owner && owner.isInfused();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(E thrown, State state, float partialTick) {
		super.extractRenderState(thrown, state, partialTick);
		state.infused = isInfused(thrown);
		Vec3 way = thrown.getDeltaMovement();
		state.yaw = (float) Math.toDegrees(Math.atan2(-way.z, way.x));
		state.pitch = (float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		poses.translate(0.0f, state.boundingBoxHeight / 2.0f, 0.0f);
		poses.mulPose(Axis.YP.rotationDegrees(state.yaw)); // from here on it flies towards positive x
		// what it held upright points downwards in the space of a model
		poses.mulPose(Axis.ZP.rotationDegrees(spins == 0.0f ? 90.0f + state.pitch : spins == UPRIGHT ? 180.0f : -state.ageInTicks * spins));
		poses.scale(size, size, size);
		poses.translate(-aside, up, 0.0f);
		collector.submitModelPart(state.infused ? infusedPart : part, poses, state.infused ? infusedLook : look, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}
}
