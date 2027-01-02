package com.example.levelupabilities;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 矢・吸血・反射の能力。すべてサーバー側で行う。 */
public final class CombatAbilities {
    /** 処理済みの矢に付ける印。増やした矢がさらに増えることと、ポータル通過後の再処理を防ぐ。 */
    private static final String PROCESSED = LevelUpAbilities.MOD_ID + ":processed";
    private static final float SPREAD_DEGREES = 10.0F;
    private static final float FIRE_SECONDS = 100.0F;
    private static final float LIFESTEAL_PER_LEVEL = 0.05F;
    private static final float THORNS_PER_LEVEL = 2.0F;
    private static final int SLOWNESS_TICKS = 80;

    /** 撃たれたばかりで、まだ能力を反映していない矢。 */
    private static final List<AbstractArrow> NEW_ARROWS = new ArrayList<>();

    private CombatAbilities() {}

    /** トライデントは複製すると回収で増やせてしまうので、矢だけを対象にする。 */
    private static boolean isArrow(Entity entity) {
        return entity instanceof Arrow || entity instanceof SpectralArrow;
    }

    /**
     * この時点ではエンチャント（フレイムなど）がまだ矢に付いていないので、ここでは覚えるだけにして、
     * 矢が動き出す前の次のtickで処理する。
     */
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !isArrow(event.getEntity())) {
            return;
        }
        AbstractArrow arrow = (AbstractArrow) event.getEntity();
        if (arrow.getPersistentData().getBooleanOr(PROCESSED, false) || !(arrow.getOwner() instanceof ServerPlayer)) {
            return;
        }
        arrow.getPersistentData().putBoolean(PROCESSED, true);
        NEW_ARROWS.add(arrow);
    }

    static void onLevelTick(LevelTickEvent.Pre event) {
        if (NEW_ARROWS.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<AbstractArrow> arrows = NEW_ARROWS.stream().filter(arrow -> arrow.level() == level).toList();
        NEW_ARROWS.removeAll(arrows);
        for (AbstractArrow arrow : arrows) {
            if (!arrow.isRemoved() && arrow.getOwner() instanceof ServerPlayer player) {
                enhance(level, player, arrow);
            }
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        NEW_ARROWS.clear();
    }

    private static void enhance(ServerLevel level, ServerPlayer player, AbstractArrow arrow) {
        AbilityData data = AbilityManager.get(player);
        // 複製する前に火を付けて、増えた矢も燃えるようにする
        if (data.levelOf(Ability.FIRE_ARROW) > 0) {
            arrow.igniteForSeconds(FIRE_SECONDS);
        }
        Vec3 up = player.getUpVector(1.0F);
        for (int i = 1; i <= data.levelOf(Ability.MULTISHOT); i++) {
            spawnCopy(level, arrow, up, SPREAD_DEGREES * i);
            spawnCopy(level, arrow, up, -SPREAD_DEGREES * i);
        }
    }

    /** 矢の状態（威力・エンチャント・効能など）を写して、向きだけずらす。増えた矢は回収できない。 */
    private static void spawnCopy(ServerLevel level, AbstractArrow original, Vec3 axis, float degrees) {
        if (!(original.getType().create(level, EntitySpawnReason.TRIGGERED) instanceof AbstractArrow copy)) {
            return;
        }
        copy.restoreFrom(original);
        copy.setUUID(Mth.createInsecureUUID(level.getRandom()));
        copy.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;

        Vector3f motion = original.getDeltaMovement().toVector3f().rotate(
                new Quaternionf().setAngleAxis(degrees * Mth.DEG_TO_RAD, (float) axis.x, (float) axis.y, (float) axis.z));
        copy.setDeltaMovement(new Vec3(motion.x, motion.y, motion.z));
        copy.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        copy.setXRot((float) (Mth.atan2(motion.y, Math.hypot(motion.x, motion.z)) * Mth.RAD_TO_DEG));
        level.addFreshEntity(copy);
    }

    static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || event.getInflictedDamage() <= 0) {
            return;
        }
        LivingEntity target = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        // 反射のダメージには吸血も反射も反応させない（反射し合いの無限ループを防ぐ）
        if (attacker == target || event.getSource().is(DamageTypes.THORNS)) {
            return;
        }

        if (attacker instanceof ServerPlayer player) {
            applyArrowEffects(player, event.getSource().getDirectEntity(), target);
            drainLife(player, target, event.getHealthDamage());
        }
        if (target instanceof ServerPlayer player && attacker instanceof LivingEntity living) {
            reflect(level, player, living);
        }
    }

    private static void applyArrowEffects(ServerPlayer player, Entity projectile, LivingEntity target) {
        if (projectile == null || !isArrow(projectile)) {
            return;
        }
        AbilityData data = AbilityManager.get(player);
        int poison = data.levelOf(Ability.POISON_ARROW);
        if (poison > 0) {
            // 3秒、5秒、7秒
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * (1 + 2 * poison)), player);
        }
        int slowness = data.levelOf(Ability.SLOWNESS_ARROW);
        if (slowness > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWNESS_TICKS, slowness - 1), player);
        }
    }

    private static void drainLife(ServerPlayer player, LivingEntity target, float healthDamage) {
        int level = AbilityManager.get(player).levelOf(Ability.VAMPIRISM);
        if (level > 0 && player.isAlive()) {
            // とどめの一撃の余り分で回復しすぎないように、相手の最大体力までにする
            player.heal(Math.min(healthDamage, target.getMaxHealth()) * LIFESTEAL_PER_LEVEL * level);
        }
    }

    private static void reflect(ServerLevel level, ServerPlayer player, LivingEntity attacker) {
        int thorns = AbilityManager.get(player).levelOf(Ability.THORNS);
        if (thorns > 0 && attacker.isAlive()) {
            attacker.hurtServer(level, level.damageSources().thorns(player), THORNS_PER_LEVEL * thorns);
        }
    }
}
