package com.example.levelupabilities.client;

import com.example.levelupabilities.Ability;
import com.example.levelupabilities.Rarity;
import com.example.levelupabilities.network.OfferPayload;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** 候補1つ分のカード。上から、番号・アイコン・名前・段階・説明・段階の目盛り。 */
final class AbilityCard extends AbstractButton {
    static final int WIDTH = 96;
    static final int HEIGHT = 132;
    private static final int PADDING = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int PIP_WIDTH = 5;
    private static final int PIP_GAP = 2;

    private final Ability ability;
    private final int currentLevel;
    private final int maxLevel;
    private final Rarity rarity;
    private final int number;
    private final Runnable onChosen;
    private final ItemStack icon;

    AbilityCard(int x, int y, int number, OfferPayload.Choice choice, Runnable onChosen) {
        super(x, y, WIDTH, HEIGHT, Component.translatable("screen.levelupabilities.choice",
                choice.ability().displayName(), choice.currentLevel() + 1, choice.maxLevel(), choice.ability().description()));
        this.ability = choice.ability();
        this.currentLevel = choice.currentLevel();
        this.maxLevel = choice.maxLevel();
        this.rarity = choice.rarity();
        this.number = number;
        this.onChosen = onChosen;
        this.icon = ability.icon();
    }

    @Override
    public void onPress(InputWithModifiers input) {
        onChosen.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        boolean highlighted = active && isHoveredOrFocused();
        int x = getX();
        // 選びかけのカードは少し浮かせる（当たり判定は動かさない）
        int y = getY() - (highlighted ? 3 : 0);
        int center = x + width / 2;

        int background = rarity == Rarity.EPIC ? 0xE02A2010 : rarity == Rarity.RARE ? 0xE0141C30 : 0xE0181820;
        graphics.fill(x, y, x + width, y + height, highlighted ? 0xF0303040 : background);
        graphics.fill(x, y, x + width, y + 3, ability.color());
        graphics.outline(x, y, width, height, highlighted ? ability.color() : rarityColor());
        if (highlighted) {
            // 1本だと見落としやすいので、内側にもう1本引く
            graphics.outline(x + 1, y + 1, width - 2, height - 2, ability.color());
        }
        graphics.text(font, String.valueOf(number), x + PADDING, y + 8, 0xFFA0A0A8);
        if (rarity != Rarity.COMMON) {
            Component label = Component.translatable("rarity.levelupabilities." + rarity.name().toLowerCase(Locale.ROOT));
            graphics.text(font, label, x + width - PADDING - font.width(label), y + 8, rarityColor());
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(center - 16, y + 14);
        graphics.pose().scale(2.0F, 2.0F);
        graphics.item(icon, 0, 0);
        graphics.pose().popMatrix();

        graphics.centeredText(font, ability.displayName(), center, y + 52, 0xFFFFFFFF);
        graphics.centeredText(font, levelText(), center, y + 65, currentLevel == 0 ? 0xFF7CFC7C : 0xFFFFD700);

        List<FormattedCharSequence> lines = font.split(ability.description(), width - PADDING * 2);
        for (int i = 0; i < lines.size() && i < 3; i++) {
            graphics.centeredText(font, lines.get(i), center, y + 82 + i * LINE_HEIGHT, 0xFFD0D0D8);
        }

        extractPips(graphics, center, y + height - 12);

        if (!active) {
            graphics.fill(x, y, x + width, y + height, 0x80000000);
        }
    }

    private Component levelText() {
        if (currentLevel == 0) {
            return Component.translatable("screen.levelupabilities.new");
        }
        if (currentLevel + 1 >= maxLevel) {
            return Component.translatable("screen.levelupabilities.upgrade_max", currentLevel);
        }
        return Component.translatable("screen.levelupabilities.upgrade", currentLevel, currentLevel + 1);
    }

    private int rarityColor() {
        return switch (rarity) {
            case COMMON -> 0xFF55555F;
            case RARE -> 0xFF6FA8FF;
            case EPIC -> 0xFFFFC23C;
        };
    }

    /** 取得済みは能力の色、今回増える分は白、残りは暗い色。上限が大きくて目盛りが入らない時は1本のバーにする。 */
    private void extractPips(GuiGraphicsExtractor graphics, int center, int y) {
        int total = maxLevel * (PIP_WIDTH + PIP_GAP) - PIP_GAP;
        if (total > width - PADDING * 2) {
            int barWidth = width - PADDING * 2;
            int left = center - barWidth / 2;
            graphics.fill(left, y, left + barWidth, y + PIP_WIDTH, 0xFF45454F);
            graphics.fill(left, y, left + barWidth * (currentLevel + 1) / maxLevel, y + PIP_WIDTH, 0xFFFFFFFF);
            graphics.fill(left, y, left + barWidth * currentLevel / maxLevel, y + PIP_WIDTH, ability.color());
            return;
        }
        int left = center - total / 2;
        for (int i = 0; i < maxLevel; i++) {
            int color = i < currentLevel ? ability.color() : i == currentLevel ? 0xFFFFFFFF : 0xFF45454F;
            int px = left + i * (PIP_WIDTH + PIP_GAP);
            graphics.fill(px, y, px + PIP_WIDTH, y + PIP_WIDTH, color);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
