package com.delversrealm.client;

import com.delversrealm.dungeon.RiddleProp;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.StatueClues;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** Draws the things of the riddle rooms, and what is written there. */
public class RiddlePropRenderer extends EntityRenderer<RiddleProp, RiddlePropRenderer.State> {
	private static final int BRIGHT = LightCoordsUtil.FULL_BRIGHT;
	/** What the five pedestals shine in, from the left. */
	private static final int[] LIGHTS = {0xFFFF5046, 0xFFFFD23C, 0xFF5AF064, 0xFF46BEFF, 0xFFDC64FF};
	private static final String[] ITEMS = {"item_key", "item_lantern", "item_sword", "item_cup"};
	private static final String[] EYES = {"eyes_blue", "eyes_gold", "eyes_violet"};
	private static final float TURN = 50.0f * Mth.DEG_TO_RAD;
	/** Of the texts, in pixels of the font, and how large one is. */
	private static final int LINE = 10;
	private static final int WIDEST = 290;
	private static final float PIXEL = 0.04f;

	public static class State extends EntityRenderState {
		RiddleProp.Kind kind = RiddleProp.Kind.BOARD;
		Act act = Act.REST;
		boolean acted;
		float ticks;
		float yaw;
		int look;
		StatueClues.Statue statue;
		List<FormattedCharSequence> lines = List.of();
	}

	/** One of the four models. */
	private static final class Thing extends PropRenderer<RiddleProp, State> {
		Thing(EntityRendererProvider.Context context, String name, Function<CompanionGeometry, Pose<State>> pose) {
			super(context, name, name.equals("order_button"), pose);
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		protected int tint(State state) {
			return state.kind == RiddleProp.Kind.BUTTON ? LIGHTS[Math.floorMod(state.look, LIGHTS.length)] : -1;
		}
	}

	private final Map<RiddleProp.Kind, Thing> things = new EnumMap<>(RiddleProp.Kind.class);
	private final Font font;

	public RiddlePropRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.font = context.getFont();
		things.put(RiddleProp.Kind.STATUE, new Thing(context, "riddle_statue", RiddlePropRenderer::statue));
		things.put(RiddleProp.Kind.BUTTON, new Thing(context, "order_button", RiddlePropRenderer::button));
		things.put(RiddleProp.Kind.DOOR, new Thing(context, "fate_door", RiddlePropRenderer::door));
		things.put(RiddleProp.Kind.LAMP, new Thing(context, "riddle_lamp", RiddlePropRenderer::lamp));
	}

	// ---------------------------------------------------------------- what they do

	private static KeyframeAnimation animation(CompanionGeometry geometry, String name) {
		return geometry.animation(name, (part, channel) -> true);
	}

	private static void play(KeyframeAnimation animation, float ticks, ModelPart... effects) {
		for (ModelPart part : effects) { // animations add to how a part rests
			part.xScale = part.yScale = part.zScale = 1.0f;
		}
		animation.apply((long) (ticks * 50.0f), 1.0f);
	}

	private static PropRenderer.Pose<State> statue(CompanionGeometry geometry) {
		KeyframeAnimation right = animation(geometry, "right");
		KeyframeAnimation wrong = animation(geometry, "wrong");
		ModelPart head = geometry.find("head");
		ModelPart halo = geometry.find("fx_halo");
		return state -> {
			for (int i = 0; i < ITEMS.length; i++) {
				geometry.find(ITEMS[i]).visible = state.statue.item() == i;
			}
			for (int i = 0; i < EYES.length; i++) {
				geometry.find(EYES[i]).visible = state.statue.eyes() == i;
			}
			head.yRot -= (state.statue.turn() - 1) * TURN;
			if (state.act == Act.YES) {
				play(right, state.ticks, halo);
			} else if (state.act == Act.NO) {
				play(wrong, state.ticks);
			}
		};
	}

	private static PropRenderer.Pose<State> button(CompanionGeometry geometry) {
		KeyframeAnimation light = animation(geometry, "light");
		// the light is taken from the other one, which hides it
		KeyframeAnimation press = geometry.animation("press", (part, channel) -> !part.equals("fx_glow"));
		float length = geometry.length("light") * 20.0f;
		ModelPart glow = geometry.find("fx_glow");
		return state -> {
			boolean shines = (state.act == Act.SHINE || state.act == Act.YES) && state.ticks < length;
			glow.visible = shines;
			if (shines) {
				play(light, state.ticks);
			}
			if (state.act == Act.YES || state.act == Act.NO) {
				play(press, state.ticks);
			}
		};
	}

	private static PropRenderer.Pose<State> door(CompanionGeometry geometry) {
		KeyframeAnimation open = animation(geometry, "open");
		ModelPart seal = geometry.find("fx_seal");
		return state -> {
			if (state.act == Act.YES) {
				play(open, state.ticks, seal);
			}
		};
	}

	private static PropRenderer.Pose<State> lamp(CompanionGeometry geometry) {
		KeyframeAnimation light = animation(geometry, "light");
		KeyframeAnimation lit = animation(geometry, "lit");
		KeyframeAnimation douse = animation(geometry, "douse");
		float length = geometry.length("light") * 20.0f;
		ModelPart flame = geometry.find("fx_flame");
		return state -> {
			if (state.act == Act.YES) {
				play(state.ticks < length ? light : lit, state.ticks < length ? state.ticks : state.ticks - length, flame);
			} else if (state.acted) {
				play(douse, state.ticks, flame);
			}
		};
	}

	// ---------------------------------------------------------------- drawing

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RiddleProp prop, State state, float partialTick) {
		super.extractRenderState(prop, state, partialTick);
		state.kind = prop.kind();
		state.act = prop.act();
		state.acted = prop.hasActed();
		state.ticks = Math.max(prop.ticks(partialTick), 0.0f);
		state.yaw = prop.getYRot();
		state.look = prop.look();
		state.statue = prop.statue();
		state.lines = state.kind == RiddleProp.Kind.BOARD ? font.split(prop.text(), WIDEST) : List.of();
		// what a statue holds has to be seen in the darkest room as well
		state.lightCoords = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), 12), LightCoordsUtil.sky(state.lightCoords));
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		if (state.kind == RiddleProp.Kind.BOARD) {
			board(state, poses, collector, camera);
		} else {
			poses.mulPose(Axis.YP.rotationDegrees(180.0f - state.yaw));
			PropRenderer.toModel(poses);
			things.get(state.kind).draw(state, poses, collector, true);
		}
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}

	private void board(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.lines.isEmpty()) {
			return;
		}
		int wide = state.lines.stream().mapToInt(font::width).max().orElse(0);
		int high = state.lines.size() * LINE;
		poses.mulPose(Axis.YP.rotationDegrees(180.0f - camera.yRot));
		poses.scale(PIXEL, -PIXEL, PIXEL);
		poses.translate(0.0f, -high, 0.0f);
		collector.submitCustomGeometry(poses, RenderTypes.textBackground(), (pose, buffer) -> {
			float x = wide / 2.0f + 5.0f;
			for (float[] corner : new float[][] {{-x, -5.0f}, {-x, high + 4.0f}, {x, high + 4.0f}, {x, -5.0f}}) {
				buffer.addVertex(pose, corner[0], corner[1], 0.0f).setColor(0xB0100C1C).setLight(BRIGHT);
			}
		});
		for (int i = 0; i < state.lines.size(); i++) {
			FormattedCharSequence line = state.lines.get(i);
			collector.order(1).submitText(poses, -font.width(line) / 2.0f, i * LINE, line, false, Font.DisplayMode.POLYGON_OFFSET, BRIGHT, 0xFFFFFFFF, 0, 0);
		}
	}
}
