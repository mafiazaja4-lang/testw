package io.github.universalsleep;

import java.util.EnumSet;
import net.neoforged.neoforge.common.ModConfigSpec;

/** config/universal_sleep_override.toml */
public final class Config {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE = B
            .comment("Master switch.")
            .define("enableSleepOverride", true);
    public static final ModConfigSpec.BooleanValue BYPASS_MODS = B
            .comment("Ignore sleep restrictions added by other mods.")
            .define("bypassModSleepRestrictions", true);
    public static final ModConfigSpec.BooleanValue BYPASS_VANILLA = B
            .comment("Also ignore the vanilla checks selected by the ignore* options below.")
            .define("bypassVanillaSleepRestrictions", false);
    public static final ModConfigSpec.BooleanValue IGNORE_DAYTIME = B
            .comment("Needs bypassVanillaSleepRestrictions.")
            .define("ignoreDaytimeCheck", true);
    public static final ModConfigSpec.BooleanValue IGNORE_MONSTERS = B
            .comment("Needs bypassVanillaSleepRestrictions.")
            .define("ignoreMonsterCheck", true);
    public static final ModConfigSpec.BooleanValue IGNORE_DISTANCE = B
            .comment("Needs bypassVanillaSleepRestrictions.")
            .define("ignoreDistanceCheck", true);
    public static final ModConfigSpec.BooleanValue IGNORE_OBSTRUCTION = B
            .comment("Needs bypassVanillaSleepRestrictions.")
            .define("ignoreObstructionCheck", true);
    public static final ModConfigSpec.BooleanValue IGNORE_DIMENSION = B
            .comment("Needs bypassVanillaSleepRestrictions. Beds still explode in the Nether and End.")
            .define("ignoreDimensionCheck", false);
    public static final ModConfigSpec.BooleanValue BYPASS_INTERACTION = B
            .comment("Re-allow right-clicking a bed when another mod cancels or swallows the click.",
                    "Turn off if this conflicts with claim/protection mods or mods that add their own bed menu.")
            .define("bypassBedInteractionBlock", true);
    public static final ModConfigSpec.BooleanValue BLOCK_FORCED_WAKE = B
            .comment("Stop other mods from calling stopSleepInBed at night. Off by default because",
                    "it can also block legitimate wake-ups triggered by mods.")
            .define("blockModForcedWakeUp", false);
    public static final ModConfigSpec.BooleanValue DETECTION = B
            .comment("Log which mod or class denied sleep, when it can be identified.")
            .define("enableCompatibilityDetection", true);
    public static final ModConfigSpec.BooleanValue NOTIFY = B
            .comment("Tell the player (action bar) when a restriction was overridden.")
            .define("notifyPlayer", true);
    public static final ModConfigSpec.BooleanValue DEBUG = B
            .comment("Log every sleep attempt and decision.")
            .define("enableDebugLog", false);

    public static final ModConfigSpec SPEC = B.build();

    private Config() {}

    /** Config values throw before the file is loaded, so fall back to the default. */
    public static boolean get(ModConfigSpec.BooleanValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public static SleepPolicy.Settings settings() {
        EnumSet<SleepPolicy.Check> ignored = EnumSet.noneOf(SleepPolicy.Check.class);
        if (get(BYPASS_VANILLA)) {
            if (get(IGNORE_DAYTIME)) ignored.add(SleepPolicy.Check.DAYTIME);
            if (get(IGNORE_MONSTERS)) ignored.add(SleepPolicy.Check.MONSTERS);
            if (get(IGNORE_DISTANCE)) ignored.add(SleepPolicy.Check.DISTANCE);
            if (get(IGNORE_OBSTRUCTION)) ignored.add(SleepPolicy.Check.OBSTRUCTION);
            if (get(IGNORE_DIMENSION)) ignored.add(SleepPolicy.Check.DIMENSION);
        }
        return new SleepPolicy.Settings(get(ENABLE), get(BYPASS_MODS), ignored);
    }
}
