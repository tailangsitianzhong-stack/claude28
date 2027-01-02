package com.example.levelupabilities.client;

import com.example.levelupabilities.network.ChoosePayload;
import com.example.levelupabilities.network.OfferPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** カードを横に並べた選択画面。最小のGUIサイズ（320x240）に収まる寸法にしている。 */
public class AbilityScreen extends Screen {
    private static final int GAP = 6;
    /** 開いてから入力を受け付けるまでの時間。戦闘中の連打で意図せず選ぶのを防ぐ。 */
    private static final int INPUT_DELAY_TICKS = 8;

    private final OfferPayload offer;
    private final List<AbilityCard> cards = new ArrayList<>();
    private int age;
    private boolean sent;

    public AbilityScreen(OfferPayload offer) {
        super(Component.translatable("screen.levelupabilities.title"));
        this.offer = offer;
    }

    @Override
    protected void init() {
        cards.clear();
        int count = offer.choices().size();
        int left = (width - (count * AbilityCard.WIDTH + (count - 1) * GAP)) / 2;
        for (int i = 0; i < count; i++) {
            int index = i;
            cards.add(addRenderableWidget(new AbilityCard(left + i * (AbilityCard.WIDTH + GAP), cardTop(), i + 1,
                    offer.choices().get(i), () -> choose(index))));
        }
        updateCards();
    }

    @Override
    public void tick() {
        age++;
        updateCards();
    }

    private boolean acceptsInput() {
        return !sent && age >= INPUT_DELAY_TICKS;
    }

    private void updateCards() {
        cards.forEach(card -> card.active = acceptsInput());
    }

    /** 結果はサーバーから届くので、二重に送らないようカードを止めて待つ。 */
    private void choose(int index) {
        if (!acceptsInput()) {
            return;
        }
        sent = true;
        updateCards();
        ClientPacketDistributor.sendToServer(new ChoosePayload(index));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int digit = event.getDigit();
        if (digit >= 1 && digit <= cards.size()) {
            choose(digit - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    private int cardTop() {
        return (height - AbilityCard.HEIGHT) / 2 + 8;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, cardTop() - 32, 0xFFFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.levelupabilities.remaining", offer.pendingPicks()),
                width / 2, cardTop() - 18, 0xFFFFD700);
        graphics.centeredText(font, Component.translatable("screen.levelupabilities.hint",
                        cards.size(), LevelUpAbilitiesClient.OPEN_KEY.getTranslatedKeyMessage()),
                width / 2, cardTop() + AbilityCard.HEIGHT + 8, 0xFFA0A0A8);
    }
}
