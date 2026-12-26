package com.delversrealm.companion.client;

import com.delversrealm.companion.CompanionEntity;
import com.delversrealm.companion.CompanionJob;
import com.delversrealm.companion.CompanionMenu;
import com.delversrealm.companion.CompanionPerk;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The companion's equipment screen, in the style of the player's inventory, with her level beside it. */
public class CompanionScreen extends AbstractContainerScreen<CompanionMenu> {
	private static final Identifier SLOT = Identifier.withDefaultNamespace("container/slot");
	/** Pixels per block in the picture of her. */
	private static final int PICTURE_SCALE = 35;

	/** The panel with her level, to the right of the inventory. */
	private static final int SIDE_X = CompanionMenu.WIDTH + 4;
	private static final int SIDE_WIDTH = 108;
	private static final int WIDTH = SIDE_X + SIDE_WIDTH;
	private static final int BAR_Y = 20;
	private static final int STATS_Y = 40;
	private static final int PERKS_Y = 92;
	private static final int PERK_STEP = 27;
	private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier ARMOR = Identifier.withDefaultNamespace("hud/armor_full");

	private float mouseX;
	private float mouseY;

	public CompanionScreen(CompanionMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, CompanionMenu.HEIGHT);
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
		panel(graphics, x, y, CompanionMenu.WIDTH, this.imageHeight);
		panel(graphics, x + SIDE_X, y, SIDE_WIDTH, this.imageHeight);
		levelPanel(graphics, x + SIDE_X, y, mouseX, mouseY);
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
		for (var part : this.font.split(this.title, CompanionMenu.WIDTH - this.titleLabelX - 6)) {
			graphics.text(this.font, part, this.titleLabelX, line, 0xFF404040, false);
			line += 10;
		}
		graphics.text(this.font, Component.translatable("companion.delversrealm.screen.bag"), 8, CompanionMenu.BAG_Y - 11, 0xFF404040, false);
		graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
	}

	/** Her level, the way to the next one, what she can do now and what she will learn, mostly as pictures. */
	private void levelPanel(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
		CompanionEntity companion = this.menu.companion();
		CompanionJob job = companion.getJob();
		int level = companion.getCompanionLevel();
		boolean max = level >= CompanionJob.MAX_LEVEL;
		int needed = CompanionEntity.xpToNextLevel(level);

		int left = x + 7;
		int width = SIDE_WIDTH - 14;
		graphics.text(this.font, Component.translatable("companion.delversrealm.screen.level", level, CompanionJob.MAX_LEVEL),
				left, y + 8, 0xFF404040, false);
		// the experience bar
		graphics.fill(left, y + BAR_Y, left + width, y + BAR_Y + 7, 0xFF000000);
		graphics.fill(left + 1, y + BAR_Y + 1, left + width - 1, y + BAR_Y + 6, 0xFF373737);
		int filled = max ? width - 2 : (width - 2) * companion.getXp() / needed;
		graphics.fill(left + 1, y + BAR_Y + 1, left + 1 + filled, y + BAR_Y + 6, max ? 0xFFFFC83D : 0xFF6FD13F);
		Component rest = max ? Component.translatable("companion.delversrealm.screen.max_level")
				: Component.translatable("companion.delversrealm.screen.xp_left", needed - companion.getXp());
		graphics.text(this.font, rest, left, y + BAR_Y + 9, 0xFF404040, false);
		if (!max && over(mouseX, mouseY, left, y + BAR_Y, width, 17)) {
			graphics.setComponentTooltipForNextFrame(this.font, List.of(
					Component.translatable("companion.delversrealm.screen.xp", companion.getXp(), needed),
					Component.translatable("companion.delversrealm.screen.xp_how").withStyle(ChatFormatting.GRAY),
					Component.translatable("companion.delversrealm.screen.xp_how." + job.name().toLowerCase(Locale.ROOT))
							.withStyle(ChatFormatting.GRAY)),
					mouseX, mouseY);
		}

		// what she can do, and in green what the next level brings
		int next = max ? level : level + 1;
		int row = y + STATS_Y;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART, left, row, 9, 9);
		stat(graphics, x, row, number(job.health(level)), number(job.health(next)));
		row += 13;
		switch (job) {
			case WARRIOR -> {
				icon(graphics, Items.IRON_SWORD, left, row);
				stat(graphics, x, row, number(job.attack(level)), number(job.attack(next)));
				row += 13;
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ARMOR, left, row, 9, 9);
				stat(graphics, x, row, number(job.armor(level)), number(job.armor(next)));
			}
			case MINER -> {
				icon(graphics, Items.IRON_PICKAXE, left, row);
				stat(graphics, x, row, "x" + number(job.miningSpeed(level)), "x" + number(job.miningSpeed(next)));
				row += 13;
				icon(graphics, Items.IRON_SWORD, left, row);
				stat(graphics, x, row, number(job.attack(level)), number(job.attack(next)));
			}
			case PRIEST -> {
				icon(graphics, Items.GLISTERING_MELON_SLICE, left, row);
				stat(graphics, x, row, "+" + number(job.healAmount(level)), "+" + number(job.healAmount(next)));
				row += 13;
				icon(graphics, Items.CLOCK, left, row);
				stat(graphics, x, row, seconds(job.healInterval(level)), seconds(job.healInterval(next)));
			}
		}

		// what she learns on the way
		graphics.text(this.font, Component.translatable("companion.delversrealm.screen.perks"), left, y + PERKS_Y - 11, 0xFF404040, false);
		int top = y + PERKS_Y;
		for (CompanionPerk perk : CompanionPerk.of(job)) {
			boolean reached = level >= perk.level;
			int resting = reached && perk.rests() ? companion.perkRestSeconds() : 0;
			graphics.fill(left, top, left + 22, top + 22, reached ? 0xFFE0A526 : 0xFF373737);
			graphics.fill(left + 2, top + 2, left + 20, top + 20, reached ? 0xFFFFF0C0 : 0xFF8B8B8B);
			graphics.fakeItem(new ItemStack(perk.icon()), left + 3, top + 3);
			if (!reached || resting > 0) {
				graphics.nextStratum();
				graphics.fill(left + 2, top + 2, left + 20, top + 20, 0x90505050);
			}
			Component name = Component.translatable(perk.translationKey());
			Component state = resting > 0 ? Component.literal(CompanionEntity.clock(resting))
					: Component.translatable("companion.delversrealm.screen.perk_level", perk.level);
			graphics.text(this.font, state, left + 26, top + 2, resting > 0 ? 0xFFB02020 : reached ? 0xFF8A5A00 : 0xFF707070, false);
			graphics.text(this.font, name, left + 26, top + 12, reached ? 0xFF202020 : 0xFF707070, false);
			if (over(mouseX, mouseY, left, top, width, 22)) {
				graphics.setComponentTooltipForNextFrame(this.font, List.of(
						name.copy().withStyle(ChatFormatting.GOLD),
						Component.translatable(perk.translationKey() + ".desc"),
						(resting > 0 ? Component.translatable("companion.delversrealm.screen.perk_rest", CompanionEntity.clock(resting))
								: reached ? Component.translatable("companion.delversrealm.screen.perk_known")
								: Component.translatable("companion.delversrealm.screen.perk_soon", perk.level)).withStyle(ChatFormatting.GRAY)),
						mouseX, mouseY);
			}
			top += PERK_STEP;
		}
	}

	private void stat(GuiGraphicsExtractor graphics, int panelX, int y, String now, String next) {
		int x = panelX + 20;
		graphics.text(this.font, now, x, y + 1, 0xFF202020, false);
		if (!next.equals(now)) {
			graphics.text(this.font, "> " + next, x + this.font.width(now) + 5, y + 1, 0xFF2E7D32, false);
		}
	}

	/** An item drawn as small as the heart and armor symbols. */
	private static void icon(GuiGraphicsExtractor graphics, Item item, int x, int y) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x - 0.5f, y - 0.5f);
		graphics.pose().scale(0.625f, 0.625f);
		graphics.fakeItem(new ItemStack(item), 0, 0);
		graphics.pose().popMatrix();
	}

	private static boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private static String number(double value) {
		long tenths = Math.round(value * 10);
		return tenths % 10 == 0 ? Long.toString(tenths / 10) : String.format(Locale.ROOT, "%.1f", tenths / 10.0);
	}

	private static String seconds(int ticks) {
		return number(ticks / 20.0) + "s";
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
