package com.example.levelupabilities;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(LevelUpAbilities.MOD_ID)
public class LevelUpAbilities {
    public static final String MOD_ID = "levelupabilities";
    public static final Logger LOGGER = LogUtils.getLogger();

    public LevelUpAbilities(IEventBus modBus) {
        LOGGER.info("Level Up Abilities を読み込みました");
    }
}
