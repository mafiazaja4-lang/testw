package io.github.universalsleep;

import java.util.EnumSet;
import java.util.Set;

/** Pure decision logic without any Minecraft types, so it can be unit tested. */
public final class SleepPolicy {
    /** Vanilla sleep checks, in the order vanilla evaluates them. */
    public enum Check {
        /** Dead, already sleeping, or not a bed. Never bypassable. */
        HARD,
        DIMENSION,
        DISTANCE,
        OBSTRUCTION,
        DAYTIME,
        MONSTERS
    }

    public record Settings(boolean enabled, boolean bypassMods, Set<Check> ignored) {
        public Settings {
            ignored = ignored.isEmpty() ? EnumSet.noneOf(Check.class) : EnumSet.copyOf(ignored);
            ignored.remove(Check.HARD);
        }
    }

    private SleepPolicy() {}

    /**
     * Should a denied sleep attempt be re-evaluated against our own copy of the vanilla rules?
     *
     * @param denialMatchesIgnoredCheck the denial is the message of a vanilla check the user chose to ignore
     */
    public static boolean shouldOverride(Settings settings, boolean denialMatchesIgnoredCheck) {
        return settings.enabled() && (settings.bypassMods() || denialMatchesIgnoredCheck);
    }

    /**
     * Should a sleeping player stay asleep?
     *
     * @param current     the decision made by the game and other mods
     * @param bedExists   the sleeping position still holds a bed
     * @param isDay       it is daytime
     * @param vanillaWake the event carries a vanilla reason (no bed, or day)
     */
    public static boolean shouldKeepSleeping(Settings settings, boolean current, boolean bedExists,
                                             boolean isDay, boolean vanillaWake) {
        if (current || !settings.enabled() || !bedExists) {
            return current;
        }
        if (isDay) {
            return settings.ignored().contains(Check.DAYTIME);
        }
        // Night and the bed is there: vanilla would keep sleeping, so a mod is waking the player.
        return settings.bypassMods() || (vanillaWake && settings.ignored().contains(Check.DAYTIME));
    }
}
