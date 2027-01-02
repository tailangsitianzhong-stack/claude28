package com.example.levelupabilities;

import com.example.levelupabilities.network.OfferPayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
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
            int level = get(player).levelOf(Ability.PROTECTION);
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
            if (effect != null && data.levelOf(ability) > 0 && !player.hasEffect(effect)) {
                player.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
            }
        }
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        refresh(event);
    }

    /** 死亡後の復活とエンドからの帰還の両方で呼ばれる。死亡時は能力が消えているので、画面側の候補も消える。 */
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        refresh(event);
    }

    private static void refresh(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            applyModifiers(player);
            sendOffer(player);
        }
    }

    public static AbilityData get(ServerPlayer player) {
        return player.getData(LevelUpAbilities.ABILITY_DATA);
    }

    private static void set(ServerPlayer player, AbilityData data) {
        player.setData(LevelUpAbilities.ABILITY_DATA, data);
    }

    /** 最高レベルを超えた分だけ選択回数を増やし、候補がなければ抽選する。 */
    public static void update(ServerPlayer player) {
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
    }

    /** 上限に達していない能力から、重複なしで最大3つ選ぶ。 */
    private static List<Ability> rollOffer(ServerPlayer player, AbilityData data) {
        List<Ability> pool = new ArrayList<>(Arrays.stream(Ability.values())
                .filter(ability -> data.levelOf(ability) < ability.maxLevel())
                .toList());
        for (int i = pool.size() - 1; i > 0; i--) {
            Collections.swap(pool, i, player.getRandom().nextInt(i + 1));
        }
        return pool.subList(0, Math.min(CHOICES, pool.size()));
    }

    /** クライアントから届いた番号を検証して能力を付与する。不正な番号なら、いまの候補を送り直すだけ。 */
    public static void choose(ServerPlayer player, int index) {
        AbilityData data = get(player);
        if (!player.isAlive() || data.pendingPicks() <= 0 || index < 0 || index >= data.offer().size()) {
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
        AbilityData data = get(player);
        for (Ability ability : Ability.values()) {
            Holder<Attribute> attribute = ability.attribute();
            if (attribute == null) {
                continue;
            }
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            int level = data.levelOf(ability);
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
                .map(ability -> new OfferPayload.Choice(ability, data.levelOf(ability)))
                .toList();
        PacketDistributor.sendToPlayer(player, new OfferPayload(choices, data.pendingPicks()));
    }
}
