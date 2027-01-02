package com.example.levelupabilities;

import com.example.levelupabilities.network.ChoosePayload;
import com.example.levelupabilities.network.OfferPayload;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@Mod(LevelUpAbilities.MOD_ID)
public class LevelUpAbilities {
    public static final String MOD_ID = "levelupabilities";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);

    /** copyOnDeathを付けていないので、死亡すると能力も記録も消える。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AbilityData>> ABILITY_DATA = ATTACHMENTS.register(
            "ability_data", () -> AttachmentType.builder(() -> AbilityData.EMPTY).serialize(AbilityData.CODEC).build());

    public LevelUpAbilities(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener(LevelUpAbilities::registerPayloads);

        NeoForge.EVENT_BUS.addListener(AbilityManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AbilityManager::onLogin);
        NeoForge.EVENT_BUS.addListener(AbilityManager::onRespawn);
        NeoForge.EVENT_BUS.addListener(AbilityManager::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(CombatAbilities::onEntityJoin);
        NeoForge.EVENT_BUS.addListener(CombatAbilities::onLevelTick);
        NeoForge.EVENT_BUS.addListener(CombatAbilities::onDamaged);
        NeoForge.EVENT_BUS.addListener(CombatAbilities::onServerStopped);
        LOGGER.info("Level Up Abilities を読み込みました");
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // 能力の並びを変えたら番号を上げる。版の違うサーバーとクライアントは接続できなくなる
        event.registrar("3")
                .playToClient(OfferPayload.TYPE, OfferPayload.STREAM_CODEC)
                .playToServer(ChoosePayload.TYPE, ChoosePayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        AbilityManager.choose(player, payload.index());
                    }
                });
    }
}
