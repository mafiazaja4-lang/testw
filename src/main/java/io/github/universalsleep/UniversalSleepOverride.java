package io.github.universalsleep;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(UniversalSleepOverride.MOD_ID)
public final class UniversalSleepOverride {
    public static final String MOD_ID = "universal_sleep_override";

    public UniversalSleepOverride(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC, MOD_ID + ".toml");
        SleepEventHandler.register(NeoForge.EVENT_BUS);
        Log.info("Mod initialized.");
    }
}
