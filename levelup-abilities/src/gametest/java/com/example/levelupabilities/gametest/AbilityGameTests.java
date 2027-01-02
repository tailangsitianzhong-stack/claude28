package com.example.levelupabilities.gametest;

import com.example.levelupabilities.Ability;
import com.example.levelupabilities.AbilityData;
import com.example.levelupabilities.AbilityManager;
import com.example.levelupabilities.LevelUpAbilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.minecraft.util.RandomSource;
import com.example.levelupabilities.Rarity;
import com.example.levelupabilities.Config;
import com.mojang.serialization.JsonOps;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = LevelUpAbilities.MOD_ID)
public final class AbilityGameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("level_up_grants_picks", AbilityGameTests::levelUpGrantsPicks),
            Map.entry("spending_levels_gives_no_extra", AbilityGameTests::spendingLevelsGivesNoExtra),
            Map.entry("choosing_applies_abilities", AbilityGameTests::choosingAppliesAbilities),
            Map.entry("invalid_choice_is_ignored", AbilityGameTests::invalidChoiceIsIgnored),
            Map.entry("maxed_abilities_stop_appearing", AbilityGameTests::maxedAbilitiesStopAppearing),
            Map.entry("death_resets", AbilityGameTests::deathResets),
            Map.entry("end_return_keeps", AbilityGameTests::endReturnKeeps),
            Map.entry("data_survives_save", AbilityGameTests::dataSurvivesSave),
            Map.entry("effects_come_back", AbilityGameTests::effectsComeBack),
            Map.entry("protection_reduces_damage", AbilityGameTests::protectionReducesDamage),
            Map.entry("arrows_multiply_once", AbilityGameTests::arrowsMultiplyOnce),
            Map.entry("arrows_unchanged_without_abilities", AbilityGameTests::arrowsUnchangedWithoutAbilities),
            Map.entry("arrow_hits_apply_effects", AbilityGameTests::arrowHitsApplyEffects),
            Map.entry("damage_dealt_heals", AbilityGameTests::damageDealtHeals),
            Map.entry("attackers_take_damage", AbilityGameTests::attackersTakeDamage),
            Map.entry("rarity_changes_odds", AbilityGameTests::rarityChangesOdds),
            Map.entry("disabled_ability_stops", AbilityGameTests::disabledAbilityStops),
            Map.entry("config_limits_apply", AbilityGameTests::configLimitsApply),
            Map.entry("death_keeps_when_configured", AbilityGameTests::deathKeepsWhenConfigured));

    /** 全能力を上限まで取るのに必要な回数。 */
    private static final int ALL_PICKS = Arrays.stream(Ability.values()).mapToInt(Ability::maxLevel).sum();

    private static final List<Holder<MobEffect>> EFFECTS =
            List.of(MobEffects.NIGHT_VISION, MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING);

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(LevelUpAbilities.MOD_ID, name);
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach((name, test) -> helper.register(id(name), test)));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        for (String name : TESTS.keySet()) {
            event.registerTest(id(name), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true)));
        }
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, int level) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setExperienceLevels(level);
        // ログイン時の記録を消して、このレベルを出発点にする
        player.setData(LevelUpAbilities.ABILITY_DATA, AbilityData.EMPTY);
        AbilityManager.update(player);
        return player;
    }

    private static void levelTo(ServerPlayer player, int level) {
        player.setExperienceLevels(level);
        AbilityManager.update(player);
    }

    private static void finish(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void check(GameTestHelper helper, Object expected, Object actual, String what) {
        helper.assertTrue(expected.equals(actual), what + ": expected " + expected + " but was " + actual);
    }

    private static void levelUpGrantsPicks(GameTestHelper helper) {
        ServerPlayer player = player(helper, 7);
        check(helper, 0, AbilityManager.get(player).pendingPicks(), "picks at baseline");
        levelTo(player, 10);
        AbilityData data = AbilityManager.get(player);
        check(helper, 3, data.pendingPicks(), "picks after +3 levels");
        check(helper, 3, data.offer().size(), "offer size");
        check(helper, 3, new HashSet<>(data.offer()).size(), "distinct offers");
        AbilityManager.update(player);
        check(helper, data, AbilityManager.get(player), "data without level change");
        finish(helper, player);
    }

    private static void spendingLevelsGivesNoExtra(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        levelTo(player, 5);
        levelTo(player, 2);
        levelTo(player, 5);
        check(helper, 5, AbilityManager.get(player).pendingPicks(), "picks after spend and regain");
        levelTo(player, 6);
        check(helper, 6, AbilityManager.get(player).pendingPicks(), "picks after new record");
        finish(helper, player);
    }

    /** 全能力を上限まで取る。 */
    private static void takeEverything(ServerPlayer player) {
        levelTo(player, ALL_PICKS);
        for (int i = 0; i < ALL_PICKS; i++) {
            AbilityManager.choose(player, 0);
        }
    }

    private static void checkValue(GameTestHelper helper, double expected, ServerPlayer player, Holder<Attribute> attribute) {
        double actual = player.getAttributeValue(attribute);
        helper.assertTrue(Math.abs(actual - expected) < 1e-6,
                attribute.getRegisteredName() + ": expected " + expected + " but was " + actual);
    }

    private static void choosingAppliesAbilities(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double attackSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);
        double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        double safeFall = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        double mining = player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED);
        takeEverything(player);
        AbilityData data = AbilityManager.get(player);
        check(helper, 0, data.pendingPicks(), "picks left");
        for (Ability ability : Ability.values()) {
            check(helper, ability.maxLevel(), data.levelOf(ability), ability.getSerializedName() + " level");
        }
        check(helper, 40.0F, player.getMaxHealth(), "max health");
        check(helper, 40.0F, player.getHealth(), "health");
        checkValue(helper, speed * 1.25, player, Attributes.MOVEMENT_SPEED);
        checkValue(helper, damage + 5, player, Attributes.ATTACK_DAMAGE);
        checkValue(helper, attackSpeed * 1.4, player, Attributes.ATTACK_SPEED);
        checkValue(helper, jump * 1.3, player, Attributes.JUMP_STRENGTH);
        checkValue(helper, safeFall + 10, player, Attributes.SAFE_FALL_DISTANCE);
        checkValue(helper, mining * 1.75, player, Attributes.BLOCK_BREAK_SPEED);
        for (Holder<MobEffect> effect : EFFECTS) {
            helper.assertTrue(player.hasEffect(effect) && player.getEffect(effect).isInfiniteDuration(),
                    effect.getRegisteredName() + " is not permanent");
        }
        finish(helper, player);
    }

    private static void effectsComeBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        takeEverything(player);
        player.removeAllEffects();
        // 疑似プレイヤーは自分ではtickしないので、直接呼ぶ
        AbilityManager.tick(player);
        for (Holder<MobEffect> effect : EFFECTS) {
            helper.assertTrue(player.hasEffect(effect), effect.getRegisteredName() + " did not come back");
        }
        finish(helper, player);
    }

    private static void protectionReducesDamage(GameTestHelper helper) {
        var sources = helper.getLevel().damageSources();
        check(helper, 20.0F, AbilityManager.damageAfterProtection(0, sources.generic(), 20.0F), "level 0");
        check(helper, 16.0F, AbilityManager.damageAfterProtection(5, sources.generic(), 20.0F), "level 5");
        check(helper, 20.0F, AbilityManager.damageAfterProtection(5, sources.genericKill(), 20.0F), "kill command");
        check(helper, 20.0F, AbilityManager.damageAfterProtection(5, sources.starve(), 20.0F), "starving");
        helper.succeed();
    }

    private static void invalidChoiceIsIgnored(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        AbilityManager.choose(player, 0);
        check(helper, Map.of(), AbilityManager.get(player).levels(), "levels without picks");
        levelTo(player, 1);
        AbilityData before = AbilityManager.get(player);
        AbilityManager.choose(player, -1);
        AbilityManager.choose(player, 3);
        check(helper, before, AbilityManager.get(player), "data after invalid index");
        AbilityManager.choose(player, 1);
        AbilityManager.choose(player, 1);
        check(helper, Map.of(before.offer().get(1), 1), AbilityManager.get(player).levels(), "levels after double send");
        finish(helper, player);
    }

    private static void maxedAbilitiesStopAppearing(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        levelTo(player, ALL_PICKS + 5);
        for (int i = 0; i < ALL_PICKS + 5; i++) {
            AbilityData data = AbilityManager.get(player);
            for (Ability ability : data.offer()) {
                helper.assertTrue(data.levelOf(ability) < ability.maxLevel(), "maxed ability offered");
            }
            AbilityManager.choose(player, 0);
        }
        AbilityData data = AbilityManager.get(player);
        check(helper, List.of(), data.offer(), "offer when everything is maxed");
        check(helper, 5, data.pendingPicks(), "unused picks are kept");
        finish(helper, player);
    }

    private static void deathResets(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        takeEverything(player);
        ServerPlayer respawned = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        AbilityManager.update(respawned);
        AbilityData data = AbilityManager.get(respawned);
        check(helper, Map.of(), data.levels(), "levels after death");
        check(helper, 0, data.pendingPicks(), "picks after death");
        check(helper, 20.0F, respawned.getMaxHealth(), "max health after death");
        checkValue(helper, jump, respawned, Attributes.JUMP_STRENGTH);
        for (Holder<MobEffect> effect : EFFECTS) {
            helper.assertTrue(!respawned.hasEffect(effect), effect.getRegisteredName() + " stayed after death");
        }
        int level = respawned.experienceLevel;
        check(helper, level, data.highestLevel(), "new baseline");
        levelTo(respawned, level + 1);
        check(helper, 1, AbilityManager.get(respawned).pendingPicks(), "picks for first level after death");
        finish(helper, respawned);
    }

    private static void endReturnKeeps(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        takeEverything(player);
        levelTo(player, ALL_PICKS + 1);
        AbilityData before = AbilityManager.get(player);
        ServerPlayer returned = helper.getLevel().getServer().getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        AbilityManager.update(returned);
        check(helper, before, AbilityManager.get(returned), "data after End return");
        check(helper, 40.0F, returned.getMaxHealth(), "max health after End return");
        finish(helper, returned);
    }

    /** 抽選に頼らず、指定した能力だけを持たせる。 */
    private static void grant(ServerPlayer player, Map<Ability, Integer> levels) {
        player.setData(LevelUpAbilities.ABILITY_DATA, new AbilityData(player.experienceLevel, 0, levels, List.of()));
    }

    /** テスト区画の中で、プレイヤーに真上へ矢を撃たせる。 */
    private static Arrow shootUp(GameTestHelper helper, ServerPlayer player) {
        var pos = helper.absoluteVec(new Vec3(0.5, 2.0, 0.5));
        player.setPos(pos.x, pos.y, pos.z);
        player.setXRot(-90.0F);
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        arrow.shootFromRotation(player, -90.0F, 0.0F, 0.0F, 1.0F, 0.0F);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    private static List<? extends Arrow> arrowsOf(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntities(EntityType.ARROW, arrow -> arrow.getOwner() == player);
    }

    private static void arrowsMultiplyOnce(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        grant(player, Map.of(Ability.MULTISHOT, 2, Ability.FIRE_ARROW, 1));
        Arrow original = shootUp(helper, player);
        // 何tick待っても増え続けないことを確かめる
        helper.runAfterDelay(6, () -> {
            var arrows = arrowsOf(helper, player);
            check(helper, 5, arrows.size(), "arrow count");
            for (Arrow arrow : arrows) {
                helper.assertTrue(arrow.getRemainingFireTicks() > 0, "arrow is not burning");
                check(helper, arrow == original ? AbstractArrow.Pickup.ALLOWED : AbstractArrow.Pickup.CREATIVE_ONLY,
                        arrow.pickup, "pickup");
            }
            long directions = arrows.stream().map(arrow -> arrow.getDeltaMovement().multiply(100, 0, 100))
                    .map(v -> Math.round(v.x) + "," + Math.round(v.z)).distinct().count();
            check(helper, 5L, directions, "distinct directions");
            arrows.forEach(Entity::discard);
            finish(helper, player);
        });
    }

    private static void arrowsUnchangedWithoutAbilities(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        shootUp(helper, player);
        helper.runAfterDelay(6, () -> {
            var arrows = arrowsOf(helper, player);
            check(helper, 1, arrows.size(), "arrow count");
            check(helper, 0, Math.max(0, arrows.getFirst().getRemainingFireTicks()), "fire");
            arrows.forEach(Entity::discard);
            finish(helper, player);
        });
    }

    private static void arrowHitsApplyEffects(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        grant(player, Map.of(Ability.POISON_ARROW, 2, Ability.SLOWNESS_ARROW, 3));
        Pig shot = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 1, 0));
        Pig punched = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 0));
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        var sources = helper.getLevel().damageSources();

        shot.hurtServer(helper.getLevel(), sources.arrow(arrow, player), 2.0F);
        punched.hurtServer(helper.getLevel(), sources.playerAttack(player), 2.0F);

        check(helper, 100, shot.getEffect(MobEffects.POISON).getDuration(), "poison duration");
        check(helper, 2, shot.getEffect(MobEffects.SLOWNESS).getAmplifier(), "slowness amplifier");
        helper.assertTrue(punched.getActiveEffects().isEmpty(), "melee hit applied arrow effects");
        finish(helper, player);
    }

    private static void damageDealtHeals(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        grant(player, Map.of(Ability.VAMPIRISM, 3));
        player.setHealth(10.0F);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 1, 0));
        pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 8.0F);
        helper.assertTrue(Math.abs(player.getHealth() - 11.2F) < 1e-4, "health after hit: " + player.getHealth());

        // とどめの余り分（100ダメージ）は、相手の最大体力10までしか数えない
        Pig weak = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 0));
        weak.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 100.0F);
        helper.assertTrue(Math.abs(player.getHealth() - 12.7F) < 1e-4, "health after overkill: " + player.getHealth());
        finish(helper, player);
    }

    private static void attackersTakeDamage(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        grant(player, Map.of(Ability.THORNS, 3, Ability.VAMPIRISM, 3));
        // テストワールドはクリエイティブなので、クリエイティブと参加直後の無敵を解く
        player.getAbilities().invulnerable = false;
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(0, 1, 0));
        // 難易度で威力が変わらないダメージ源を使う
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().noAggroMobAttack(pig), 4.0F);

        helper.assertTrue(player.getHealth() < 20.0F, "player took no damage");
        check(helper, 4.0F, pig.getHealth(), "attacker health");
        check(helper, 16.0F, player.getHealth(), "no lifesteal from reflected damage");
        finish(helper, player);
    }

    private static void rarityChangesOdds(GameTestHelper helper) {
        RandomSource random = RandomSource.create(1234L);
        int common = 0;
        int epic = 0;
        for (int i = 0; i < 3000; i++) {
            List<Ability> offer = AbilityManager.weightedSample(List.of(Ability.values()),
                    ability -> ability.defaultRarity().defaultWeight(), random, 3);
            check(helper, 3, new HashSet<>(offer).size(), "distinct offers");
            common += offer.contains(Ability.SWIFTNESS) ? 1 : 0;
            epic += offer.contains(Ability.MULTISHOT) ? 1 : 0;
        }
        helper.assertTrue(epic > 0 && common > epic * 3, "common " + common + " vs epic " + epic);
        helper.succeed();
    }

    /** 設定を一時的に変えて処理し、必ず元に戻す。他のテストに影響しないよう、同じtick内で終わらせる。 */
    private static <T> void withConfig(ModConfigSpec.ConfigValue<T> value, T temporary, Runnable action) {
        T original = value.get();
        value.set(temporary);
        try {
            action.run();
        } finally {
            value.set(original);
        }
    }

    private static void disabledAbilityStops(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        grant(player, Map.of(Ability.STRENGTH, 3, Ability.NIGHT_VISION, 1));
        AbilityManager.refresh(player);
        AbilityManager.tick(player);
        checkValue(helper, damage + 3, player, Attributes.ATTACK_DAMAGE);
        player.setData(LevelUpAbilities.ABILITY_DATA, new AbilityData(0, 100, AbilityManager.get(player).levels(),
                List.of(Ability.STRENGTH, Ability.SWIFTNESS, Ability.VITALITY)));

        withConfig(Config.entry(Ability.STRENGTH).enabled(), false, () ->
                withConfig(Config.entry(Ability.NIGHT_VISION).enabled(), false, () -> {
                    AbilityManager.refresh(player);
                    AbilityManager.tick(player);
                    checkValue(helper, damage, player, Attributes.ATTACK_DAMAGE);
                    helper.assertTrue(!player.hasEffect(MobEffects.NIGHT_VISION), "disabled effect stayed");
                    check(helper, false, AbilityManager.get(player).offer().contains(Ability.STRENGTH), "stale offer kept");
                    for (int i = 0; i < 60; i++) {
                        AbilityManager.choose(player, 0);
                        check(helper, false, AbilityManager.get(player).offer().contains(Ability.STRENGTH), "disabled offered");
                    }
                }));

        // 有効に戻せば、取得済みの分がまた効く
        AbilityManager.refresh(player);
        checkValue(helper, damage + 3, player, Attributes.ATTACK_DAMAGE);
        finish(helper, player);
    }

    private static void configLimitsApply(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        grant(player, Map.of(Ability.VITALITY, 10));
        withConfig(Config.entry(Ability.VITALITY).maxLevel(), 2, () -> {
            AbilityManager.refresh(player);
            check(helper, 24.0F, player.getMaxHealth(), "max health with lowered limit");
        });
        withConfig(Config.weightValue(Rarity.COMMON), 0, () -> {
            levelTo(player, 1);
            for (Ability ability : AbilityManager.get(player).offer()) {
                helper.assertTrue(Config.rarity(ability) != Rarity.COMMON, "weight 0 offered: " + ability);
            }
        });
        finish(helper, player);
    }

    private static void deathKeepsWhenConfigured(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        takeEverything(player);
        AbilityData before = AbilityManager.get(player);
        withConfig(Config.KEEP_ON_DEATH, true, () -> {
            ServerPlayer respawned = helper.getLevel().getServer().getPlayerList()
                    .respawn(player, false, Entity.RemovalReason.KILLED);
            AbilityManager.tick(respawned);
            check(helper, before, AbilityManager.get(respawned), "data after death");
            check(helper, 40.0F, respawned.getMaxHealth(), "max health after death");
            check(helper, 40.0F, respawned.getHealth(), "health after death");
            finish(helper, respawned);
        });
    }

    private static void dataSurvivesSave(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        levelTo(player, 4);
        AbilityManager.choose(player, 2);
        AbilityData data = AbilityManager.get(player);
        var json = AbilityData.CODEC.codec().encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        check(helper, data, AbilityData.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow(), "decoded data");
        finish(helper, player);
    }
}
