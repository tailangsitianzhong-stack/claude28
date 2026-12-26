package com.delversrealm.client;

import com.delversrealm.dungeon.RiddleProp;
import com.delversrealm.dungeon.RiddleProp.Act;
import com.delversrealm.dungeon.StatueClues;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Draws the things of the riddle rooms, put together from blocks until their models from Blockbench are there
 * (docs/ABYSS_DUNGEON_MODELS.md). From the front, positive z comes towards whoever looks, and positive x is on their right.
 */
public class RiddlePropRenderer extends EntityRenderer<RiddleProp, RiddlePropRenderer.State> {
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static final int BRIGHT = LightCoordsUtil.FULL_BRIGHT;
	private static final Block[] EYES = {Blocks.LIGHT_BLUE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.PURPLE_CONCRETE};
	private static final Block[] CAPS = {Blocks.RED_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.MAGENTA_CONCRETE};
	/** Of the texts, in pixels of the font, and how large one is. */
	private static final int LINE = 10;
	private static final int WIDEST = 290;
	private static final float PIXEL = 0.026f;

	public static class State extends EntityRenderState {
		RiddleProp.Kind kind = RiddleProp.Kind.BOARD;
		Act act = Act.REST;
		float ticks;
		float yaw;
		StatueClues.Statue statue;
		List<FormattedCharSequence> lines = List.of();
		final BlockModelRenderState stone = new BlockModelRenderState();
		final BlockModelRenderState dark = new BlockModelRenderState();
		final BlockModelRenderState metal = new BlockModelRenderState();
		final BlockModelRenderState colour = new BlockModelRenderState();
		final ItemStackRenderState item = new ItemStackRenderState();
	}

	private final BlockModelResolver blocks;
	private final ItemModelResolver items;
	private final Font font;

	public RiddlePropRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.blocks = context.getBlockModelResolver();
		this.items = context.getItemModelResolver();
		this.font = context.getFont();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RiddleProp prop, State state, float partialTick) {
		super.extractRenderState(prop, state, partialTick);
		state.kind = prop.kind();
		state.act = prop.act();
		state.ticks = prop.ticks(partialTick);
		state.yaw = prop.getYRot();
		state.lines = state.kind == RiddleProp.Kind.BOARD ? font.split(prop.text(), WIDEST) : List.of();
		state.statue = prop.statue();
		state.item.clear();
		switch (state.kind) {
			case STATUE -> {
				set(state, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DEEPSLATE, Blocks.GOLD_BLOCK, EYES[Math.min(state.statue.eyes(), 2)]);
				ItemStack held = switch (state.statue.item()) {
					case 0 -> new ItemStack(Items.TRIAL_KEY);
					case 1 -> new ItemStack(Items.LANTERN);
					case 2 -> new ItemStack(Items.IRON_SWORD);
					default -> ItemStack.EMPTY; // a cup is made of gold
				};
				items.updateForNonLiving(state.item, held, ItemDisplayContext.FIXED, prop);
			}
			case BUTTON -> set(state, Blocks.POLISHED_ANDESITE, Blocks.POLISHED_DEEPSLATE, Blocks.IRON_BLOCK, CAPS[Math.floorMod(prop.look(), CAPS.length)]);
			case DOOR -> set(state, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE, Blocks.GOLD_BLOCK, Blocks.PURPLE_CONCRETE);
			case LAMP -> set(state, Blocks.POLISHED_DEEPSLATE, Blocks.POLISHED_BLACKSTONE, Blocks.IRON_BLOCK, Blocks.SOUL_FIRE);
			case BOARD -> {}
		}
	}

	/** What a statue holds has to be seen in the darkest room as well. */
	private static int clear(int light) {
		return LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 11), LightCoordsUtil.sky(light));
	}

	private void set(State state, Block stone, Block dark, Block metal, Block colour) {
		blocks.update(state.stone, stone.defaultBlockState(), CONTEXT);
		blocks.update(state.dark, dark.defaultBlockState(), CONTEXT);
		blocks.update(state.metal, metal.defaultBlockState(), CONTEXT);
		blocks.update(state.colour, colour.defaultBlockState(), CONTEXT);
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
		poses.pushPose();
		if (state.kind == RiddleProp.Kind.BOARD) {
			board(state, poses, collector, camera);
		} else {
			poses.mulPose(Axis.YP.rotationDegrees(-state.yaw));
			if (state.act == Act.NO && state.ticks < 12.0f) { // it shakes
				poses.translate(Mth.sin(state.ticks * 2.6f) * 0.05f * (1.0f - state.ticks / 12.0f), 0.0f, 0.0f);
			}
			switch (state.kind) {
				case STATUE -> statue(state, poses, collector);
				case BUTTON -> button(state, poses, collector);
				case DOOR -> door(state, poses, collector);
				default -> lamp(state, poses, collector);
			}
		}
		poses.popPose();
		super.submit(state, poses, collector, camera);
	}

	/** A block pulled to that size, standing on y, around the middle of x and z. */
	private static void box(BlockModelRenderState block, PoseStack poses, SubmitNodeCollector collector, int light, double x, double y, double z, double wide, double high, double deep) {
		poses.pushPose();
		poses.translate(x - wide / 2.0, y, z - deep / 2.0);
		poses.scale((float) wide, (float) high, (float) deep);
		block.submit(poses, collector, light, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}

	private static void statue(State state, PoseStack poses, SubmitNodeCollector collector) {
		int light = clear(state.lightCoords);
		box(state.dark, poses, collector, light, 0.0, 0.0, 0.0, 1.0, 0.25, 1.0);
		box(state.stone, poses, collector, light, 0.0, 0.25, 0.0, 0.7, 0.75, 0.5); // a long robe
		box(state.stone, poses, collector, light, 0.0, 1.0, 0.0, 0.6, 0.65, 0.4);
		box(state.dark, poses, collector, light, 0.0, 0.98, 0.0, 0.64, 0.1, 0.44);
		for (int side = -1; side <= 1; side += 2) {
			box(state.stone, poses, collector, light, side * 0.39, 1.1, 0.05, 0.18, 0.5, 0.26);
			box(state.stone, poses, collector, light, side * 0.3, 1.08, 0.28, 0.17, 0.17, 0.4);
		}
		// what it holds out in both hands
		if (state.statue.item() == 3) {
			box(state.metal, poses, collector, light, 0.0, 1.2, 0.5, 0.22, 0.05, 0.22);
			box(state.metal, poses, collector, light, 0.0, 1.25, 0.5, 0.07, 0.14, 0.07);
			box(state.metal, poses, collector, light, 0.0, 1.39, 0.5, 0.28, 0.2, 0.28);
		} else {
			poses.pushPose();
			poses.translate(0.0, 1.42, 0.52);
			poses.scale(0.75f, 0.75f, 0.75f);
			state.item.submit(poses, collector, light, OverlayTexture.NO_OVERLAY, 0);
			poses.popPose();
		}
		poses.pushPose();
		poses.translate(0.0, 1.65, 0.0);
		poses.mulPose(Axis.YP.rotationDegrees((state.statue.turn() - 1) * 55.0f));
		box(state.stone, poses, collector, light, 0.0, 0.0, 0.0, 0.5, 0.5, 0.5);
		box(state.dark, poses, collector, light, 0.0, 0.4, -0.02, 0.56, 0.14, 0.56);
		box(state.stone, poses, collector, light, 0.0, 0.14, 0.27, 0.09, 0.14, 0.08); // a nose shows where it looks
		double eye = state.act == Act.YES ? 0.16 : 0.12;
		for (int side = -1; side <= 1; side += 2) {
			box(state.colour, poses, collector, BRIGHT, side * 0.13, 0.24, 0.25, eye, eye, 0.03);
		}
		poses.popPose();
	}

	private static void button(State state, PoseStack poses, SubmitNodeCollector collector) {
		int light = clear(state.lightCoords);
		boolean shines = (state.act == Act.SHINE || state.act == Act.YES) && state.ticks < 10.0f;
		double down = state.act == Act.YES && state.ticks < 8.0f ? 0.09 * Mth.sin(state.ticks / 8.0f * Mth.PI) : 0.0;
		box(state.dark, poses, collector, light, 0.0, 0.0, 0.0, 1.0, 0.2, 1.0);
		box(state.stone, poses, collector, light, 0.0, 0.2, 0.0, 0.8, 0.5, 0.8);
		box(state.dark, poses, collector, light, 0.0, 0.7, 0.0, 1.0, 0.12, 1.0);
		box(state.colour, poses, collector, shines ? BRIGHT : LightCoordsUtil.pack(2, 0), 0.0, 0.82 - down, 0.0, 0.7, 0.16, 0.7);
		if (shines) { // light that rises from it
			double fade = 1.0 - state.ticks / 10.0;
			box(state.colour, poses, collector, BRIGHT, 0.0, 0.98 - down, 0.0, 0.5 * fade, 0.9 * fade, 0.5 * fade);
			for (int side = -1; side <= 1; side += 2) {
				box(state.colour, poses, collector, BRIGHT, side * 0.505, 0.72, 0.0, 0.02, 0.08, 0.9);
				box(state.colour, poses, collector, BRIGHT, 0.0, 0.72, side * 0.505, 0.9, 0.08, 0.02);
			}
		}
	}

	private static void door(State state, PoseStack poses, SubmitNodeCollector collector) {
		int light = clear(state.lightCoords);
		float open = state.act == Act.YES ? Mth.clamp(state.ticks / 24.0f, 0.0f, 1.0f) : 0.0f;
		open = open * open * (3.0f - 2.0f * open);
		for (int side = -1; side <= 1; side += 2) {
			poses.pushPose();
			poses.translate(side * 0.99, 0.0, 0.1);
			poses.mulPose(Axis.YP.rotationDegrees(side * -85.0f * open)); // away from whoever opens it
			double middle = side * -0.49;
			box(state.stone, poses, collector, light, middle, 0.0, 0.0, 0.98, 2.98, 0.2);
			for (double y : new double[] {0.1, 1.4, 2.7}) {
				box(state.dark, poses, collector, light, middle, y, 0.0, 0.9, 0.18, 0.28);
			}
			box(state.metal, poses, collector, light, side * -0.82, 1.05, 0.0, 0.1, 0.3, 0.34);
			box(state.metal, poses, collector, light, side * -0.84, 1.75, 0.0, 0.28, 0.5, 0.25);
			box(state.colour, poses, collector, BRIGHT, side * -0.88, 1.88, 0.0, 0.16, 0.24, 0.29);
			poses.popPose();
		}
	}

	private static void lamp(State state, PoseStack poses, SubmitNodeCollector collector) {
		int light = clear(state.lightCoords);
		box(state.dark, poses, collector, light, 0.0, 0.0, 0.0, 0.7, 0.12, 0.7);
		box(state.metal, poses, collector, light, 0.0, 0.12, 0.0, 0.18, 0.5, 0.18);
		box(state.stone, poses, collector, light, 0.0, 0.62, 0.0, 0.8, 0.12, 0.8);
		for (int side = -1; side <= 1; side += 2) {
			box(state.stone, poses, collector, light, side * 0.38, 0.74, 0.0, 0.08, 0.12, 0.84);
			box(state.stone, poses, collector, light, 0.0, 0.74, side * 0.38, 0.84, 0.12, 0.08);
		}
		float burns = state.act == Act.YES ? Math.min(state.ticks / 8.0f, 1.0f) : state.act == Act.REST ? Math.max(1.0f - state.ticks / 5.0f, 0.0f) : 0.0f;
		if (burns > 0.02f && !(state.act == Act.REST && state.ageInTicks < 6.0f)) {
			box(state.colour, poses, collector, BRIGHT, 0.0, 0.74, 0.0, 0.7 * burns, 0.8 * burns, 0.7 * burns);
		}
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
