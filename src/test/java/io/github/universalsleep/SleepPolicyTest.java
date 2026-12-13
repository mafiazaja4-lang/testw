package io.github.universalsleep;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.universalsleep.SleepPolicy.Check;
import io.github.universalsleep.SleepPolicy.Settings;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class SleepPolicyTest {
    private static final Settings DEFAULT = new Settings(true, true, EnumSet.noneOf(Check.class));
    private static final Settings OFF = new Settings(false, true, EnumSet.noneOf(Check.class));
    private static final Settings DAY = new Settings(true, false, EnumSet.of(Check.DAYTIME));

    @Test
    void overrideDecision() {
        assertTrue(SleepPolicy.shouldOverride(DEFAULT, false));
        assertFalse(SleepPolicy.shouldOverride(OFF, true));
        assertFalse(SleepPolicy.shouldOverride(DAY, false));
        assertTrue(SleepPolicy.shouldOverride(DAY, true));
    }

    @Test
    void modWakeAtNightIsUndone() {
        assertTrue(SleepPolicy.shouldKeepSleeping(DEFAULT, false, true, false, false));
    }

    @Test
    void vanillaWakeUpStillWorks() {
        assertFalse(SleepPolicy.shouldKeepSleeping(DEFAULT, false, true, true, true));
        assertFalse(SleepPolicy.shouldKeepSleeping(DEFAULT, false, false, false, true));
        assertFalse(SleepPolicy.shouldKeepSleeping(OFF, false, true, false, false));
    }

    @Test
    void daytimeBypass() {
        assertTrue(SleepPolicy.shouldKeepSleeping(DAY, false, true, true, true));
        assertFalse(SleepPolicy.shouldKeepSleeping(DAY, false, true, false, false));
    }

    @Test
    void hardCheckCannotBeIgnored() {
        assertFalse(new Settings(true, true, EnumSet.of(Check.HARD)).ignored().contains(Check.HARD));
    }
}
