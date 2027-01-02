package com.example.levelupabilities.client;

import com.example.levelupabilities.LevelUpAbilities;
import com.example.levelupabilities.network.OfferPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** クライアント専用の入口。サーバーから届いた候補を覚えておき、選択画面を開く。 */
@Mod(value = LevelUpAbilities.MOD_ID, dist = Dist.CLIENT)
public class LevelUpAbilitiesClient {
    static final KeyMapping OPEN_KEY = new KeyMapping(
            "key.levelupabilities.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.GAMEPLAY);

    private static @Nullable OfferPayload offer;
    private static boolean openWhenFree;

    public LevelUpAbilitiesClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(OPEN_KEY));
        modBus.addListener((RegisterClientPayloadHandlersEvent event) ->
                event.register(OfferPayload.TYPE, LevelUpAbilitiesClient::onOffer));
        NeoForge.EVENT_BUS.addListener(LevelUpAbilitiesClient::onClientTick);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clear());
    }

    private static void clear() {
        offer = null;
        openWhenFree = false;
        AbilityScreen.forgetRevealed();
    }

    private static void onOffer(OfferPayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean screenOpen = minecraft.screen instanceof AbilityScreen;

        if (payload.choices().isEmpty()) {
            clear();
            if (screenOpen) {
                minecraft.setScreen(null);
            }
            return;
        }

        offer = payload;
        if (screenOpen) {
            minecraft.setScreen(new AbilityScreen(payload));
        } else if (canPause(minecraft)) {
            openWhenFree = true;
        } else if (minecraft.player != null) {
            // マルチでは時間を止められないので、勝手に開かずキーで開いてもらう
            minecraft.player.sendOverlayMessage(Component.translatable(
                    "message.levelupabilities.ready", OPEN_KEY.getTranslatedKeyMessage(), payload.pendingPicks()));
        }
    }

    private static boolean canPause(Minecraft minecraft) {
        return minecraft.getSingleplayerServer() != null && !minecraft.getSingleplayerServer().isPublished();
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean keyPressed = false;
        while (OPEN_KEY.consumeClick()) {
            keyPressed = true;
        }
        if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.screen != null || minecraft.getOverlay() != null) {
            return;
        }

        if (offer != null && (keyPressed || openWhenFree)) {
            openWhenFree = false;
            minecraft.setScreen(new AbilityScreen(offer));
        } else if (keyPressed) {
            minecraft.player.sendOverlayMessage(Component.translatable("message.levelupabilities.none"));
        }
    }
}
