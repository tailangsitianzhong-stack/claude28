package com.example.levelupabilities.client;

import com.example.levelupabilities.Rarity;
import com.example.levelupabilities.network.ChoosePayload;
import com.example.levelupabilities.network.OfferPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * カードを横に並べた選択画面。最小のGUIサイズ（320x240）に収まる寸法にしている。
 * 開くとスロットのように回り、左から順に止まる。クリックかキーですぐ止められる。
 */
public class AbilityScreen extends Screen {
    private static final int GAP = 6;
    /** 左のリールが止まるまでの時間と、隣との差。 */
    private static final long SPIN_MILLIS = 700;
    private static final long SPIN_STAGGER_MILLIS = 300;
    /** 開いてすぐの入力は無視する。戦闘中の連打で意図せず選ぶのを防ぐ。 */
    private static final long MIN_OPEN_MILLIS = 400;
    private static final long SKIP_AFTER_MILLIS = 250;
    private static final long SKIP_LOCK_MILLIS = 400;
    /** 受付前に押し続けている間は、手を止めてからこの時間がたつまで選べない。 */
    private static final long QUIET_MILLIS = 300;

    /** 最後に回し終えた候補。同じ候補を開き直した時は回さない。 */
    private static @Nullable OfferPayload revealed;

    private final OfferPayload offer;
    private final List<Reel> reels = new ArrayList<>();
    private final List<AbilityCard> cards = new ArrayList<>();
    private final boolean[] announced;
    private final long openedAt = Util.getMillis();
    private long unlockAt = openedAt + MIN_OPEN_MILLIS;
    private int ticks;
    private boolean sent;

    public AbilityScreen(OfferPayload offer) {
        super(Component.translatable("screen.levelupabilities.title"));
        this.offer = offer;
        this.announced = new boolean[offer.choices().size()];
        boolean alreadySeen = offer.equals(revealed);
        for (int i = 0; i < offer.choices().size(); i++) {
            long duration = alreadySeen ? 0 : SPIN_MILLIS + i * SPIN_STAGGER_MILLIS;
            reels.add(new Reel(offer.choices().get(i).ability(), 10 + i * 4, openedAt, duration));
            announced[i] = alreadySeen;
            unlockAt = Math.max(unlockAt, openedAt + duration + SKIP_AFTER_MILLIS);
        }
    }

    static void forgetRevealed() {
        revealed = null;
    }

    @Override
    protected void init() {
        cards.clear();
        int count = offer.choices().size();
        int left = (width - (count * AbilityCard.WIDTH + (count - 1) * GAP)) / 2;
        for (int i = 0; i < count; i++) {
            int index = i;
            cards.add(addRenderableWidget(new AbilityCard(left + i * (AbilityCard.WIDTH + GAP), cardTop(), i + 1,
                    offer.choices().get(i), reels.get(i), () -> choose(index))));
        }
        updateCards();
    }

    @Override
    public void tick() {
        updateCards();
        announceStops();
    }

    /** 止まったリールがあれば音を鳴らす。同時に止まった時は1回にまとめる。 */
    private void announceStops() {
        long now = Util.getMillis();
        int stopped = -1;
        Rarity best = Rarity.COMMON;
        boolean spinning = false;
        for (int i = 0; i < reels.size(); i++) {
            if (reels.get(i).spinning(now)) {
                spinning = true;
            } else if (!announced[i]) {
                announced[i] = true;
                stopped = i;
                Rarity rarity = offer.choices().get(i).rarity();
                best = rarity.ordinal() > best.ordinal() ? rarity : best;
            }
        }
        if (spinning && ticks++ % 2 == 0) {
            play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.25F);
        }
        if (stopped >= 0) {
            play(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F + stopped * 0.2F, 0.5F);
            if (best == Rarity.RARE) {
                play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.0F);
            } else if (best == Rarity.EPIC) {
                play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.8F);
            }
        }
        if (!spinning) {
            revealed = offer;
        }
    }

    private void play(SoundEvent sound, float pitch, float volume) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private boolean acceptsInput() {
        return !sent && Util.getMillis() >= unlockAt;
    }

    private void updateCards() {
        cards.forEach(card -> {
            card.active = acceptsInput();
            card.setWaiting(sent);
        });
    }

    /** 受付前の入力。回っていれば止め、止まっていれば受付を少し先に延ばす。 */
    private void hurry() {
        long now = Util.getMillis();
        if (reels.stream().anyMatch(reel -> reel.spinning(now))) {
            if (now - openedAt >= SKIP_AFTER_MILLIS) {
                reels.forEach(reel -> reel.finish(now));
                unlockAt = now + SKIP_LOCK_MILLIS;
            }
        } else {
            unlockAt = Math.max(unlockAt, now + QUIET_MILLIS);
        }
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
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!sent && !acceptsInput()) {
            hurry();
            return true;
        }
        updateCards();
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            return super.keyPressed(event);
        }
        if (!sent && !acceptsInput()) {
            hurry();
            return true;
        }
        updateCards();
        int digit = event.getDigit();
        if (digit >= 1 && digit <= cards.size()) {
            choose(digit - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    /** 下の説明がHPの表示に重なりにくいように、中央より少し上に置く。 */
    private int cardTop() {
        return (height - AbilityCard.HEIGHT) / 2 - 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateCards();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, cardTop() - 32, 0xFFFFFFFF);
        graphics.centeredText(font, Component.translatable("screen.levelupabilities.remaining", offer.pendingPicks()),
                width / 2, cardTop() - 18, 0xFFFFD700);

        Component hint = Component.translatable("screen.levelupabilities.hint",
                cards.size(), LevelUpAbilitiesClient.OPEN_KEY.getTranslatedKeyMessage());
        int hintY = cardTop() + AbilityCard.HEIGHT + 7;
        int half = font.width(hint) / 2 + 4;
        // 後ろのHPなどの表示と混ざらないように下地を敷く
        graphics.fill(width / 2 - half, hintY - 2, width / 2 + half, hintY + 10, 0xE0000000);
        graphics.centeredText(font, hint, width / 2, hintY, 0xFFC0C0C8);
    }
}
