package com.example.levelupabilities.client;

import com.example.levelupabilities.Ability;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * カード1枚分のスロットの回転。結果はサーバーが決めたもので、ここは見せ方だけを担当する。
 * 時間はミリ秒で、ゲームが一時停止していても進む。
 */
final class Reel {
    private final List<Ability> strip = new ArrayList<>(Arrays.asList(Ability.values()));
    private final Ability result;
    private final int steps;
    private final long startAt;
    private long stopAt;

    /** @param duration 回る時間。0なら最初から止まった状態 */
    Reel(Ability result, int steps, long now, long duration) {
        this.result = result;
        this.steps = steps;
        this.startAt = now;
        this.stopAt = duration == 0 ? 0 : now + duration;
        Collections.shuffle(strip);
    }

    boolean spinning(long now) {
        return now < stopAt;
    }

    long stopAt() {
        return stopAt;
    }

    /** すぐに止める。 */
    void finish(long now) {
        stopAt = Math.min(stopAt, now);
    }

    /** 何個分回ったか。だんだん遅くなり、{@code steps}で結果が中央に来る。 */
    double position(long now) {
        double progress = spinning(now) ? (double) (now - startAt) / (stopAt - startAt) : 1.0;
        return steps * (1.0 - (1.0 - progress) * (1.0 - progress));
    }

    Ability symbol(int index) {
        return index == steps ? result : strip.get(Math.floorMod(index, strip.size()));
    }
}
