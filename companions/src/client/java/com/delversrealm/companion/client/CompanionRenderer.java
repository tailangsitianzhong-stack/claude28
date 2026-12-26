package com.delversrealm.companion.client;

import com.delversrealm.companion.Companions;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/**
 * Draws companions with their job's model and texture. Worn armour protects them but is never drawn, so that the
 * outfits stay visible.
 */
public class CompanionRenderer extends MobRenderer<CompanionEntity, CompanionRenderState, CompanionModel> {
	private static final CompanionJob[] JOBS = CompanionJob.values();
	/** Ticks between blinks, and how long one lasts. */
	private static final int BLINK_EVERY = 74;
	private static final int BLINK_FOR = 3;
	/** Where a lying companion's feet and back are, so that she rests on the ground in the middle of her spot. */
	private static final float LYING_BACK = 0.6f;
	private static final float LYING_UP = 0.2f;

	private final CompanionModel[] models = new CompanionModel[JOBS.length];
	private final Identifier[] textures = new Identifier[JOBS.length];

	public CompanionRenderer(EntityRendererProvider.Context context) {
		super(context, load(JOBS[0]), 0.35f);
		for (CompanionJob job : JOBS) {
			models[job.ordinal()] = job.ordinal() == 0 ? this.model : load(job);
			textures[job.ordinal()] = Companions.id("textures/entity/companion/" + fileName(job) + ".png");
		}
		this.addLayer(new ItemInHandLayer<>(this));
	}

	private static CompanionModel load(CompanionJob job) {
		return new CompanionModel(CompanionGeometry.load(fileName(job)));
	}

	private static String fileName(CompanionJob job) {
		return job.name().toLowerCase(Locale.ROOT);
	}

	@Override
	public CompanionRenderState createRenderState() {
		return new CompanionRenderState();
	}

	@Override
	public void extractRenderState(CompanionEntity entity, CompanionRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTick);
		state.job = entity.getJob().ordinal();
		// every companion blinks at her own moments, and now and then twice
		int blink = Math.floorMod(entity.tickCount + entity.getId() * 31, BLINK_EVERY * 4);
		state.downed = entity.isDowned();
		state.eyesClosed = state.downed || entity.isDeadOrDying() || blink % BLINK_EVERY < BLINK_FOR
				|| blink >= BLINK_FOR * 2 && blink < BLINK_FOR * 3;
		for (CompanionMotion.Move move : CompanionMotion.Move.values()) {
			state.weight[move.ordinal()] = entity.motion().weight(move, partialTick);
			state.time[move.ordinal()] = entity.motion().time(move, partialTick);
		}
	}

	@Override
	protected Component getNameTag(CompanionEntity entity) {
		Component name = super.getNameTag(entity);
		return name == null || !entity.isDowned() ? name : name.copy().append(Component.translatable(
				"companion.delversrealm.downed_tag", CompanionEntity.clock(entity.downedSeconds())).withStyle(ChatFormatting.RED));
	}

	@Override
	protected void setupRotations(CompanionRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
		if (state.downed) {
			state.deathTime = 0.0f; // she is lying already
		}
		super.setupRotations(state, poseStack, bodyRot, entityScale);
		if (state.downed) {
			poseStack.translate(0.0f, LYING_UP, -LYING_BACK);
			poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
		}
	}

	@Override
	public void submit(CompanionRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		this.model = models[state.job];
		super.submit(state, poseStack, collector, camera);
	}

	@Override
	public Identifier getTextureLocation(CompanionRenderState state) {
		return textures[state.job];
	}
}
