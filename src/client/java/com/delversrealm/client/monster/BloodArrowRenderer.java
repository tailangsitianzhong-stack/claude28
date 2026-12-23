package com.delversrealm.client.monster;

import com.delversrealm.DelversRealm;
import com.delversrealm.enemy.BloodArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** An arrow of red crystal; it shines. */
public class BloodArrowRenderer extends ArrowRenderer<BloodArrow, ArrowRenderState> {
	private static final Identifier TEXTURE = DelversRealm.id("textures/entity/projectiles/blood_arrow.png");

	public BloodArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected Identifier getTextureLocation(ArrowRenderState state) {
		return TEXTURE;
	}

	@Override
	public ArrowRenderState createRenderState() {
		return new ArrowRenderState();
	}

	@Override
	protected int getBlockLightLevel(BloodArrow arrow, BlockPos pos) {
		return 15;
	}
}
