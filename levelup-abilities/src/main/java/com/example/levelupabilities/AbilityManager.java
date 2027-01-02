package com.example.levelupabilities;

import com.example.levelupabilities.network.OfferPayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** レベル検知・抽選・能力の付与。すべてサーバー側で行う。 */
public final class AbilityManager {
    public static final int CHOICES = 3;
    private static final float PROTECTION_PER_LEVEL = 0.04F;

    private AbilityManager() {}

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /** 毎tickの処理。 */
    public static void tick(ServerPlayer player) {
        update(player);
        applyEffects(player);
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            int level = effectiveLevel(player, Ability.PROTECTION);
            event.setAmount(damageAfterProtection(level, event.getSource(), event.getAmount()));
        }
    }

    /** 奈落や/kill、飢えは減らさない。 */
    public static float damageAfterProtection(int level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_RESISTANCE) || source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return amount;
        }
        return amount * (1.0F - PROTECTION_PER_LEVEL * level);
    }

    /** 牛乳などで消えても付け直す。アイコンは出すが、泡の粒子は出さない。 */
    private static void applyEffects(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        AbilityData data = get(player);
        for (Ability ability : Ability.values()) {
            Holder<MobEffect> effect = ability.effect();
            if (effect == null || data.levelOf(ability) == 0) {
                continue;
            }
            MobEffectInstance current = player.getEffect(effect);
            if (Config.isEnabled(ability)) {
                if (current == null) {
                    player.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
                }
            } else if (current != null && current.isInfiniteDuration() && !current.isVisible()) {
                // 設定で無効にされたら、このMODが付けた効果だけを外す
                player.removeEffect(effect);
            }
        }
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
        }
    }

    /** 死亡で引き継ぐ設定の時だけ、新しいプレイヤーにデータを写す。 */
    static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && Config.KEEP_ON_DEATH.get()) {
            event.getEntity().setData(LevelUpAbilities.ABILITY_DATA, event.getOriginal().getData(LevelUpAbilities.ABILITY_DATA));
        }
    }

    /** 死亡後の復活とエンドからの帰還の両方で呼ばれる。 */
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refresh(player);
            // 復活直後の体力は能力を付ける前の最大値なので、満タンにし直す
            if (!event.isEndConquered() && Config.KEEP_ON_DEATH.get()) {
                player.setHealth(player.getMaxHealth());
            }
        }
    }

    /** ステータスと候補を、いまの保存データと設定に合わせ直す。 */
    public static void refresh(ServerPlayer player) {
        applyModifiers(player);
        if (!update(player)) {
            sendOffer(player);
        }
    }

    /** 能力の実際の段階。設定で無効なら0、上限を下げたら上限まで。 */
    public static int effectiveLevel(ServerPlayer player, Ability ability) {
        return Config.isEnabled(ability) ? Math.min(get(player).levelOf(ability), Config.maxLevel(ability)) : 0;
    }

    private static boolean isAvailable(AbilityData data, Ability ability) {
        return Config.isEnabled(ability) && Config.weight(ability) > 0 && data.levelOf(ability) < Config.maxLevel(ability);
    }

    public static AbilityData get(ServerPlayer player) {
        return player.getData(LevelUpAbilities.ABILITY_DATA);
    }

    private static void set(ServerPlayer player, AbilityData data) {
        player.setData(LevelUpAbilities.ABILITY_DATA, data);
    }

    /**
     * 最高レベルを超えた分だけ選択回数を増やし、候補がなければ抽選する。
     *
     * @return 内容が変わってクライアントに送ったらtrue
     */
    public static boolean update(ServerPlayer player) {
        AbilityData data = get(player);
        int level = player.experienceLevel;
        boolean changed = false;

        if (data.highestLevel() == AbilityData.UNSET) {
            // 新規参加・MOD導入直後・復活直後は、いまのレベルを出発点にする
            data = data.withHighestLevel(level, 0);
            set(player, data);
        } else if (level > data.highestLevel()) {
            data = data.withHighestLevel(level, level - data.highestLevel());
            changed = true;
        }

        // 設定の変更などで取れなくなった候補があれば、抽選し直す
        AbilityData current = data;
        if (!data.offer().stream().allMatch(ability -> isAvailable(current, ability))) {
            data = data.withOffer(List.of());
            changed = true;
        }

        if (data.pendingPicks() > 0 && data.offer().isEmpty()) {
            List<Ability> offer = rollOffer(player, data);
            if (!offer.isEmpty()) {
                data = data.withOffer(offer);
                changed = true;
            }
        }

        if (changed) {
            set(player, data);
            sendOffer(player);
        }
        return changed;
    }

    /** 取れる能力から、レア度の重みに従って重複なしで最大3つ選ぶ。 */
    private static List<Ability> rollOffer(ServerPlayer player, AbilityData data) {
        List<Ability> pool = Arrays.stream(Ability.values()).filter(ability -> isAvailable(data, ability)).toList();
        return weightedSample(pool, Config::weight, player.getRandom(), CHOICES);
    }

    public static List<Ability> weightedSample(List<Ability> candidates, ToIntFunction<Ability> weight,
                                               RandomSource random, int count) {
        List<Ability> pool = new ArrayList<>(candidates);
        List<Ability> result = new ArrayList<>();
        while (result.size() < count && !pool.isEmpty()) {
            int pick = random.nextInt(pool.stream().mapToInt(weight).sum());
            int index = 0;
            while (pick >= weight.applyAsInt(pool.get(index))) {
                pick -= weight.applyAsInt(pool.get(index));
                index++;
            }
            result.add(pool.remove(index));
        }
        return result;
    }

    /** クライアントから届いた番号を検証して能力を付与する。不正な番号なら、いまの候補を送り直すだけ。 */
    public static void choose(ServerPlayer player, int index) {
        AbilityData data = get(player);
        if (!player.isAlive() || data.pendingPicks() <= 0 || index < 0 || index >= data.offer().size()
                || !isAvailable(data, data.offer().get(index))) {
            update(player);
            sendOffer(player);
            return;
        }

        Ability ability = data.offer().get(index);
        float oldMaxHealth = player.getMaxHealth();
        data = data.withPicked(ability);
        set(player, data.withOffer(rollOfferIfPending(player, data)));
        applyModifiers(player);
        applyEffects(player);

        float gainedHealth = player.getMaxHealth() - oldMaxHealth;
        if (gainedHealth > 0) {
            player.heal(gainedHealth);
        }
        sendOffer(player);
    }

    private static List<Ability> rollOfferIfPending(ServerPlayer player, AbilityData data) {
        return data.pendingPicks() > 0 ? rollOffer(player, data) : List.of();
    }

    /** 保存データに合わせてステータスを付け直す。保存される種類の修正値なので、再ログイン時に体力が削れない。 */
    private static void applyModifiers(ServerPlayer player) {
        for (Ability ability : Ability.values()) {
            Holder<Attribute> attribute = ability.attribute();
            if (attribute == null) {
                continue;
            }
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            int level = effectiveLevel(player, ability);
            if (level > 0) {
                instance.addOrReplacePermanentModifier(ability.modifier(level));
            } else {
                instance.removeModifier(ability.modifierId());
            }
        }
    }

    private static void sendOffer(ServerPlayer player) {
        if (!player.connection.hasChannel(OfferPayload.TYPE)) {
            return;
        }
        AbilityData data = get(player);
        List<OfferPayload.Choice> choices = data.offer().stream()
                .map(ability -> new OfferPayload.Choice(ability, data.levelOf(ability), Config.maxLevel(ability), Config.rarity(ability)))
                .toList();
        PacketDistributor.sendToPlayer(player, new OfferPayload(choices, data.pendingPicks()));
    }
}
