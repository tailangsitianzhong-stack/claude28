package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Locale;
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

	private final CompanionModel[] models = new CompanionModel[JOBS.length];
	private final Identifier[] textures = new Identifier[JOBS.length];

	public CompanionRenderer(EntityRendererProvider.Context context) {
		super(context, load(JOBS[0]), 0.35f);
		for (CompanionJob job : JOBS) {
			models[job.ordinal()] = job.ordinal() == 0 ? this.model : load(job);
			textures[job.ordinal()] = DelversRealm.id("textures/entity/companion/" + fileName(job) + ".png");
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
		state.eyesClosed = entity.isDeadOrDying() || blink % BLINK_EVERY < BLINK_FOR
				|| blink >= BLINK_FOR * 2 && blink < BLINK_FOR * 3;
		for (CompanionMotion.Move move : CompanionMotion.Move.values()) {
			state.weight[move.ordinal()] = entity.motion().weight(move, partialTick);
			state.time[move.ordinal()] = entity.motion().time(move, partialTick);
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
