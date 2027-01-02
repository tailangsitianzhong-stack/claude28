package demo;

import com.example.levelupabilities.LevelUpAbilities;
import com.example.levelupabilities.client.AbilityScreen;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** 録画用の一時的な自動操作。配布するMODには含めない。 */
@EventBusSubscriber(modid = LevelUpAbilities.MOD_ID, value = Dist.CLIENT)
public final class Autopilot {
    private static final List<String> PREFER = List.of("拡散射撃", "火矢", "毒矢", "吸血", "反射", "剛力", "迅速", "生命力", "俊足", "守り", "跳躍");
    private static int age, screenAge, bowTicks, strafeTicks, deadAge;
    private static boolean strafeLeft;
    private static Vec3 lastPos = Vec3.ZERO;

    @SubscribeEvent
    static void tick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        if (mc.screen instanceof AbilityScreen screen) {
            release(mc);
            // 見ている人がカードを読めるように、2.5秒待ってから選ぶ
            if (++screenAge >= 50) {
                screenAge = 0;
                screen.keyPressed(new KeyEvent('1' + best(screen), 0, 0));
            }
            return;
        }
        screenAge = 0;
        if (mc.screen instanceof DeathScreen) {
            if (++deadAge > 60) {
                deadAge = 0;
                player.respawn();
                mc.setScreen(null);
            }
            return;
        }
        if (++age == 100) {
            System.out.println("DEMO_START");
        }
        if (age < 100 || mc.screen != null) {
            return;
        }

        LivingEntity enemy = StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
                .filter(e -> e instanceof Enemy && e instanceof LivingEntity living && living.isAlive() && player.distanceTo(e) < 32)
                .map(e -> (LivingEntity) e)
                .min(Comparator.comparingDouble(player::distanceTo)).orElse(null);
        Entity orb = StreamSupport.stream(mc.level.entitiesForRendering().spliterator(), false)
                .filter(e -> e instanceof ExperienceOrb && player.distanceTo(e) < 24)
                .min(Comparator.comparingDouble(player::distanceTo)).orElse(null);

        KeyMapping use = mc.options.keyUse;
        boolean hungry = player.getFoodData().getFoodLevel() <= 14;
        if (hungry && (enemy == null || player.distanceTo(enemy) > 6) && bowTicks == 0) {
            mc.options.keyUp.setDown(false);
            player.getInventory().setSelectedSlot(2);
            hold(use);
            return;
        }

        if (enemy != null) {
            float distance = player.distanceTo(enemy);
            boolean arrows = player.getInventory().countItem(Items.ARROW) > 0;
            if (bowTicks > 0 || distance > 8 && arrows && player.hasLineOfSight(enemy)) {
                mc.options.keyUp.setDown(false);
                mc.options.keySprint.setDown(false);
                player.getInventory().setSelectedSlot(1);
                look(player, enemy.position().add(0, enemy.getBbHeight() * 0.6 + distance * distance * 0.006, 0), 20);
                if (bowTicks == 0) {
                    hold(use);
                }
                if (++bowTicks > 22) {
                    use.setDown(false);
                    bowTicks = 0;
                }
                return;
            }
            use.setDown(false);
            player.getInventory().setSelectedSlot(0);
            look(player, enemy.position().add(0, enemy.getBbHeight() * 0.65, 0), 25);
            walk(mc, player, distance > 2.4F, distance > 6);
            if (distance < 3.2F && player.getAttackStrengthScale(0) > 0.92F && mc.hitResult instanceof EntityHitResult) {
                KeyMapping.click(mc.options.keyAttack.getKey());
            }
        } else if (orb != null) {
            use.setDown(false);
            look(player, orb.position(), 15);
            walk(mc, player, true, false);
        } else {
            use.setDown(false);
            look(player, player.getEyePosition().add(Vec3.directionFromRotation(5, player.getYRot() + 25).scale(8)), 3);
            walk(mc, player, true, false);
        }
    }

    private static int best(AbilityScreen screen) {
        List<String> cards = screen.children().stream().filter(c -> c instanceof AbstractWidget)
                .map(c -> ((AbstractWidget) c).getMessage().getString()).toList();
        for (String name : PREFER) {
            for (int i = 0; i < cards.size(); i++) {
                if (cards.get(i).startsWith(name)) {
                    return i;
                }
            }
        }
        return 0;
    }

    private static void hold(KeyMapping key) {
        if (!key.isDown()) {
            KeyMapping.click(key.getKey());
            key.setDown(true);
        }
    }

    private static void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyUse.setDown(false);
        mc.options.keyJump.setDown(false);
        bowTicks = 0;
    }

    private static void walk(Minecraft mc, LocalPlayer player, boolean forward, boolean sprint) {
        mc.options.keyUp.setDown(forward);
        mc.options.keySprint.setDown(forward && sprint);
        if (age % 20 == 0) {
            if (forward && player.position().distanceTo(lastPos) < 0.6) {
                strafeTicks = 18;
                strafeLeft = !strafeLeft;
            }
            lastPos = player.position();
        }
        boolean strafing = strafeTicks > 0 && strafeTicks-- > 0;
        mc.options.keyLeft.setDown(strafing && strafeLeft);
        mc.options.keyRight.setDown(strafing && !strafeLeft);
        mc.options.keyJump.setDown(player.horizontalCollision || strafing || player.isInWater());
    }

    /** 視点を少しずつ向けて、映像がカクつかないようにする。 */
    private static void look(LocalPlayer player, Vec3 target, float maxStep) {
        Vec3 d = target.subtract(player.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.hypot(d.x, d.z)) * Mth.RAD_TO_DEG);
        player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * 0.5F, -maxStep, maxStep));
        player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp((pitch - player.getXRot()) * 0.5F, -maxStep, maxStep), -60, 60));
    }
}
