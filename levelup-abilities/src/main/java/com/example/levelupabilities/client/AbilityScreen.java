package com.example.levelupabilities.client;

import com.example.levelupabilities.network.ChoosePayload;
import com.example.levelupabilities.network.OfferPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** 最小版の選択画面。カード表示は手順3で作る。 */
public class AbilityScreen extends Screen {
    private static final int BUTTON_WIDTH = 260;
    private static final int BUTTON_HEIGHT = 20;
    private static final int SPACING = 26;

    private final OfferPayload offer;
    private final List<Button> buttons = new ArrayList<>();

    public AbilityScreen(OfferPayload offer) {
        super(Component.translatable("screen.levelupabilities.title"));
        this.offer = offer;
    }

    @Override
    protected void init() {
        buttons.clear();
        int top = firstButtonY();
        for (int i = 0; i < offer.choices().size(); i++) {
            int index = i;
            OfferPayload.Choice choice = offer.choices().get(i);
            Component label = Component.translatable("screen.levelupabilities.choice",
                    choice.ability().displayName(), choice.currentLevel() + 1, choice.ability().maxLevel(), choice.ability().description());
            buttons.add(addRenderableWidget(Button.builder(label, button -> choose(index))
                    .bounds((width - BUTTON_WIDTH) / 2, top + i * SPACING, BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build()));
        }
    }

    /** 結果はサーバーから届くので、二重に送らないようボタンを止めて待つ。 */
    private void choose(int index) {
        buttons.forEach(button -> button.active = false);
        ClientPacketDistributor.sendToServer(new ChoosePayload(index));
    }

    private int firstButtonY() {
        return height / 2 - SPACING;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, firstButtonY() - 36, 0xFFFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.levelupabilities.remaining", offer.pendingPicks()),
                width / 2, firstButtonY() - 20, 0xFFFFD700);
    }
}
