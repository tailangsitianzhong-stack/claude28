package com.delversrealm.client;

import com.delversrealm.DelversRealm;
import com.delversrealm.block.ModBlocks;
import com.delversrealm.block.InfusionAltarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Draws the altars of both realms from their models in Blockbench, standing in the world and as an item: "idle" round and round, "light"
 * when shards are poured and "lit" for as long as it shines.
 */
public class InfusionAltarRenderer implements BlockEntityRenderer<InfusionAltarBlockEntity, InfusionAltarRenderer.State> {
	private static final String SUN = "sunlight_altar";
	private static final String ABYSS = "abyss_altar";
	/** Ticks over which it settles back to idle. */
	private static final float SETTLE = 10.0f;

	public static class State extends BlockEntityRenderState {
		/** Ticks of the world, for what goes round and round. */
		float time;
		boolean abyss;
		boolean shining;
		/** Ticks since it began or stopped shining. */
		float since = 1000.0f;
	}

	private static final class AltarModel extends Model<State> {
		private final List<ModelPart> effects = new ArrayList<>();
		private final KeyframeAnimation idle;
		private final KeyframeAnimation light;
		private final KeyframeAnimation lit;
		/** Ticks "light" takes. */
		private final float lighting;

		AltarModel(String name, boolean glowing) {
			this(RealmGeometry.wildMonster(name, glowing));
		}

		private AltarModel(RealmGeometry geometry) {
			super(geometry.root(), RenderTypes::entityCutout);
			this.idle = geometry.animation("idle", (part, channel) -> true);
			this.light = geometry.animation("light", (part, channel) -> true);
			this.lit = geometry.animation("lit", (part, channel) -> true);
			this.lighting = geometry.length("light") * 20.0f;
			for (String name : geometry.partNames()) {
				if (name.startsWith("fx_")) {
					effects.add(geometry.find(name));
				}
			}
		}

		@Override
		public void setupAnim(State state) {
			super.setupAnim(state);
			for (ModelPart part : effects) { // animations add to how a part rests, and every one of them sizes these
				part.xScale = part.yScale = part.zScale = 1.0f;
			}
			if (state.shining) {
				if (state.since < lighting) {
					light.apply((long) (state.since * 50.0f), 1.0f);
				} else {
					lit.apply((long) ((state.since - lighting) * 50.0f), 1.0f);
				}
			} else {
				float settled = Math.min(1.0f, state.since / SETTLE);
				if (settled < 1.0f) {
					lit.apply((long) (state.since * 50.0f), 1.0f - settled);
				}
				idle.apply((long) (state.time * 50.0f), settled);
			}
			for (ModelPart part : effects) {
				part.visible = part.xScale > 0.01f && part.yScale > 0.01f && part.zScale > 0.01f;
			}
		}
	}

	/** The altar's two layers: what it is and what of it shines. */
	private static final class Layers {
		private final AltarModel body;
		private final AltarModel glow;
		private final RenderType solid;
		private final RenderType shining;

		Layers(String name) {
			this.body = new AltarModel(name, false);
			this.glow = new AltarModel(name, true);
			this.solid = RenderTypes.entityCutout(DelversRealm.id("textures/entity/monster/" + name + ".png"));
			this.shining = RenderTypes.entityTranslucentEmissive(DelversRealm.id("textures/entity/monster/" + name + "_glow.png"));
		}

		/** In the space of a block: from 0 to 1, its floor at 0. */
		void submit(State state, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, int outline,
				ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
			poses.pushPose();
			toModel(poses);
			collector.submitModel(body, state, poses, solid, light, overlay, outline, crumbling);
			collector.submitModel(glow, state, poses, shining, LightCoordsUtil.FULL_BRIGHT, overlay, outline, null);
			poses.popPose();
		}
	}

	/** From the space of a block to that of models: its feet at 24, upside down. */
	private static void toModel(PoseStack poses) {
		poses.translate(0.5f, 0.0f, 0.5f);
		poses.scale(-1.0f, -1.0f, 1.0f);
		poses.translate(0.0f, -1.501f, 0.0f);
	}

	/** The altar as an item: as it stands when nobody is at it. */
	private static final class AsItem implements SpecialModelRenderer<Unit> {
		private final Layers layers;

		AsItem(String name) {
			this.layers = new Layers(name);
		}

		@Override
		public void submit(@Nullable Unit argument, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
			layers.submit(new State(), poses, collector, light, overlay, outline, null);
		}

		@Override
		public void getExtents(Consumer<Vector3fc> output) {
			PoseStack poses = new PoseStack();
			toModel(poses);
			layers.body.setupAnim(new State());
			layers.body.root().getExtentsForGui(poses, output);
		}

		@Override
		public @Nullable Unit extractArgument(ItemStack stack) {
			return null;
		}
	}

	private record Unbaked(String name) implements SpecialModelRenderer.Unbaked<Unit> {
		static final MapCodec<Unbaked> OF_SUN = MapCodec.unit(new Unbaked(SUN));
		static final MapCodec<Unbaked> OF_ABYSS = MapCodec.unit(new Unbaked(ABYSS));

		@Override
		public SpecialModelRenderer<Unit> bake(SpecialModelRenderer.BakingContext context) {
			return new AsItem(name);
		}

		@Override
		public MapCodec<Unbaked> type() {
			return name.equals(SUN) ? OF_SUN : OF_ABYSS;
		}
	}

	private final Layers sun = new Layers(SUN);
	private final Layers abyss = new Layers(ABYSS);

	static void init() {
		SpecialModelRenderers.ID_MAPPER.put(DelversRealm.id("sun_altar"), Unbaked.OF_SUN);
		SpecialModelRenderers.ID_MAPPER.put(DelversRealm.id("abyss_altar"), Unbaked.OF_ABYSS);
		BlockEntityRenderers.register(ModBlocks.INFUSION_ALTAR_ENTITY, context -> new InfusionAltarRenderer());
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(InfusionAltarBlockEntity altar, State state, float partialTick, Vec3 camera,
			ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(altar, state, partialTick, camera, crumbling);
		state.time = altar.getLevel() == null ? 0.0f : altar.getLevel().getGameTime() % 24000 + partialTick;
		state.abyss = altar.getBlockState().is(ModBlocks.ABYSS_ALTAR);
		state.shining = altar.shining();
		state.since = altar.since() + partialTick;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		(state.abyss ? abyss : sun).submit(state, poses, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0, state.breakProgress);
	}
}
