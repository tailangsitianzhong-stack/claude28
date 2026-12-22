package com.delversrealm.client;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The companion's equipment screen, in the style of the player's inventory. */
public class CompanionScreen extends AbstractContainerScreen<CompanionMenu> {
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
	/** Pixels per block in the picture of her. */
	private static final int PICTURE_SCALE = 35;

	private float mouseX;
	private float mouseY;

	public CompanionScreen(CompanionMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, CompanionMenu.WIDTH, CompanionMenu.HEIGHT);
		this.titleLabelX = 100;
		this.titleLabelY = 10;
		this.inventoryLabelY = CompanionMenu.INVENTORY_Y - 11;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int x = this.leftPos;
		int y = this.topPos;
		panel(graphics, x, y, this.imageWidth, this.imageHeight);
		for (Slot slot : this.menu.slots) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, x + slot.x - 1, y + slot.y - 1, 18, 18);
		}
		graphics.fill(x + 26, y + 8, x + 75, y + 79, 0xFF000000);
		picture(graphics, x + 26, y + 8, x + 75, y + 79);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
		// her name is long: wrap it in the space to the right of the picture
		int line = this.titleLabelY;
		for (var part : this.font.split(this.title, this.imageWidth - this.titleLabelX - 6)) {
			graphics.text(this.font, part, this.titleLabelX, line, 0xFF404040, false);
			line += 10;
		}
		graphics.text(this.font, Component.translatable("companion.delversrealm.screen.bag"), 8, CompanionMenu.BAG_Y - 11, 0xFF404040, false);
		graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
	}

	/** A raised grey panel like the vanilla container screens. */
	private static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x + 1, y, x + width - 1, y + height, 0xFF000000);
		graphics.fill(x, y + 1, x + width, y + height - 1, 0xFF000000);
		graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFFC6C6C6);
		graphics.fill(x + 1, y + 1, x + width - 2, y + 3, 0xFFFFFFFF);
		graphics.fill(x + 1, y + 1, x + 3, y + height - 2, 0xFFFFFFFF);
		graphics.fill(x + 2, y + height - 3, x + width - 1, y + height - 1, 0xFF555555);
		graphics.fill(x + width - 3, y + 2, x + width - 1, y + height - 1, 0xFF555555);
	}

	/** Her, turning to the mouse, as the player is shown in the inventory (without the name tag). */
	private void picture(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
		CompanionEntity companion = this.menu.companion();
		float xAngle = (float) Math.atan(((x0 + x1) / 2.0f - mouseX) / 40.0f);
		float yAngle = (float) Math.atan(((y0 + y1) / 2.0f - mouseY) / 40.0f);
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
		Quaternionf tilt = new Quaternionf().rotateX(yAngle * 20.0f * (float) (Math.PI / 180.0));
		rotation.mul(tilt);
		EntityRenderer<? super LivingEntity, ?> renderer = this.minecraft.getEntityRenderDispatcher().getRenderer(companion);
		LivingEntityRenderState state = (LivingEntityRenderState) renderer.createRenderState(companion, 1.0f);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.bodyRot = 180.0f + xAngle * 20.0f;
		state.yRot = xAngle * 20.0f;
		state.xRot = -yAngle * 20.0f;
		Vector3f translation = new Vector3f(0.0f, state.boundingBoxHeight / 2.0f + 0.0625f, 0.0f);
		graphics.entity(state, PICTURE_SCALE, translation, rotation, tilt, x0, y0, x1, y1);
	}
}
