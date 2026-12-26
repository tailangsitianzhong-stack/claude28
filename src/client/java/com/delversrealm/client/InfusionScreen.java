package com.delversrealm.client;

import com.delversrealm.item.InfusionMenu;
import com.delversrealm.item.Infusion;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * An altar: the piece on the left, the bar of its power on the right, and the button that pours a shard or a soul into it;
 * held down, it goes on pouring.
 */
public class InfusionScreen extends AbstractContainerScreen<InfusionMenu> {
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
	/** Ticks the button is held before it repeats, and between one shard and the next. */
	private static final int HOLD = 8;
	private static final int EVERY = 3;
	private static final int BAR_X = 148;
	private static final int BAR_Y = 17;
	private static final int BAR_WIDTH = 14;
	private static final int BAR_HEIGHT = 50;

	private Button pour;
	/** Ticks the button has been held down, or -1. */
	private int held = -1;

	public InfusionScreen(InfusionMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, InfusionMenu.WIDTH, InfusionMenu.HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		this.pour = this.addRenderableWidget(Button.builder(Component.translatable(words("pour")), b -> {
			send();
			held = 0;
		}).bounds(this.leftPos + 30, this.topPos + 40, 82, 20).build());
		update();
	}

	/** A screen is told when the button of the mouse comes up again; the mouse itself is not asked while one is open. */
	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		held = -1;
		return super.mouseReleased(event);
	}

	private String words(String what) {
		return this.menu.infusion.words + "_altar.delversrealm." + what;
	}

	private void send() {
		this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, InfusionMenu.POUR);
	}

	private void update() {
		pour.active = Infusion.takesShards(this.menu.piece())
				&& (this.menu.infusion.carried(this.minecraft.player) > 0 || this.minecraft.player.hasInfiniteMaterials());
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		update();
		if (held < 0) {
			return;
		}
		if (!pour.active || !pour.isHovered()) {
			held = -1;
		} else if (++held >= HOLD && (held - HOLD) % EVERY == 0) {
			send();
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int x = this.leftPos;
		int y = this.topPos;
		graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF000000);
		graphics.fill(x + 1, y + 1, x + this.imageWidth - 1, y + this.imageHeight - 1, 0xFFFFFFFF);
		graphics.fill(x + 2, y + 2, x + this.imageWidth - 1, y + this.imageHeight - 1, 0xFF555555);
		graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + this.imageHeight - 2, 0xFFC6C6C6);
		for (Slot slot : this.menu.slots) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT, x + slot.x - 1, y + slot.y - 1, 18, 18);
		}
		ItemStack piece = this.menu.piece();
		if (!piece.isEmpty()) {
			bar(graphics, x + BAR_X, y + BAR_Y, Infusion.power(piece), Infusion.cost(piece));
		}
	}

	/** Filled from the bottom, a notch for every shard it takes. */
	private void bar(GuiGraphicsExtractor graphics, int x, int y, int power, int cost) {
		if (cost <= 0) {
			return;
		}
		graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xFF000000);
		graphics.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + BAR_HEIGHT - 1, 0xFF373737);
		int inside = BAR_HEIGHT - 2;
		int filled = inside * power / cost;
		boolean full = power >= cost;
		boolean sun = this.menu.infusion == Infusion.SUN;
		int bottom = y + BAR_HEIGHT - 1;
		graphics.fill(x + 1, bottom - filled, x + BAR_WIDTH - 1, bottom, sun ? full ? 0xFFFFE070 : 0xFFF09A20 : full ? 0xFFD9A8FF : 0xFF8A3FE0);
		graphics.fill(x + 2, bottom - filled, x + 4, bottom, sun ? full ? 0xFFFFFAD0 : 0xFFFFC850 : full ? 0xFFFBEEFF : 0xFFC07BFF);
		for (int i = 1; i < cost; i++) {
			graphics.fill(x + 1, bottom - inside * i / cost, x + BAR_WIDTH - 1, bottom - inside * i / cost + 1, 0x80000000);
		}
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
		graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
		graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
		ItemStack piece = this.menu.piece();
		if (piece.isEmpty()) {
			Component hint = Component.translatable(words("place"));
			graphics.text(this.font, hint, 71 - this.font.width(hint) / 2, 62, 0xFF606060, false);
			return;
		}
		int cost = Infusion.cost(piece);
		int power = Infusion.power(piece);
		Component name = Component.translatable(words("power"));
		int middle = BAR_X + BAR_WIDTH / 2;
		graphics.text(this.font, name, middle - this.font.width(name) / 2, BAR_Y - 11, 0xFF404040, false);
		String count = power + "/" + cost;
		graphics.text(this.font, count, middle - this.font.width(count) / 2, BAR_Y + BAR_HEIGHT + 3, 0xFF404040, false);
		graphics.item(new ItemStack(this.menu.infusion.shard()), 92, InfusionMenu.SLOT_Y);
		graphics.text(this.font, "×" + this.menu.infusion.carried(this.minecraft.player), 109, InfusionMenu.SLOT_Y + 5, 0xFF404040, false);
		if (power >= cost) {
			Component done = Component.translatable(words("full"));
			graphics.text(this.font, done, 71 - this.font.width(done) / 2, 62, this.menu.infusion == Infusion.SUN ? 0xFF9A5A00 : 0xFF6A1FB0, false);
		}
	}
}
