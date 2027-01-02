package com.example.levelupabilities.gametest;

import com.example.levelupabilities.Ability;
import com.example.levelupabilities.AbilityData;
import com.example.levelupabilities.AbilityManager;
import com.example.levelupabilities.LevelUpAbilities;
import com.mojang.serialization.JsonOps;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = LevelUpAbilities.MOD_ID)
public final class AbilityGameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.of(
            "level_up_grants_picks", AbilityGameTests::levelUpGrantsPicks,
            "spending_levels_gives_no_extra", AbilityGameTests::spendingLevelsGivesNoExtra,
            "choosing_applies_stats", AbilityGameTests::choosingAppliesStats,
            "invalid_choice_is_ignored", AbilityGameTests::invalidChoiceIsIgnored,
            "maxed_abilities_stop_appearing", AbilityGameTests::maxedAbilitiesStopAppearing,
            "death_resets", AbilityGameTests::deathResets,
            "end_return_keeps", AbilityGameTests::endReturnKeeps,
            "data_survives_save", AbilityGameTests::dataSurvivesSave);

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

    private static void choosingAppliesStats(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        levelTo(player, 20);
        for (int i = 0; i < 20; i++) {
            AbilityManager.choose(player, 0);
        }
        AbilityData data = AbilityManager.get(player);
        check(helper, 0, data.pendingPicks(), "picks left");
        check(helper, Map.of(Ability.SWIFTNESS, 5, Ability.STRENGTH, 5, Ability.VITALITY, 10), data.levels(), "levels");
        check(helper, 40.0F, player.getMaxHealth(), "max health");
        check(helper, 40.0F, player.getHealth(), "health");
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.25) < 1e-6, "speed +25%");
        helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + 5)) < 1e-6, "damage +5");
        finish(helper, player);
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
        levelTo(player, 25);
        for (int i = 0; i < 25; i++) {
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
        levelTo(player, 20);
        for (int i = 0; i < 20; i++) {
            AbilityManager.choose(player, 0);
        }
        ServerPlayer respawned = helper.getLevel().getServer().getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
        AbilityManager.update(respawned);
        AbilityData data = AbilityManager.get(respawned);
        check(helper, Map.of(), data.levels(), "levels after death");
        check(helper, 0, data.pendingPicks(), "picks after death");
        check(helper, 20.0F, respawned.getMaxHealth(), "max health after death");
        int level = respawned.experienceLevel;
        check(helper, level, data.highestLevel(), "new baseline");
        levelTo(respawned, level + 1);
        check(helper, 1, AbilityManager.get(respawned).pendingPicks(), "picks for first level after death");
        finish(helper, respawned);
    }

    private static void endReturnKeeps(GameTestHelper helper) {
        ServerPlayer player = player(helper, 0);
        levelTo(player, 21);
        for (int i = 0; i < 20; i++) {
            AbilityManager.choose(player, 0);
        }
        AbilityData before = AbilityManager.get(player);
        ServerPlayer returned = helper.getLevel().getServer().getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
        AbilityManager.update(returned);
        check(helper, before, AbilityManager.get(returned), "data after End return");
        check(helper, 40.0F, returned.getMaxHealth(), "max health after End return");
        finish(helper, returned);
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
