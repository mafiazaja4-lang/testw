package io.github.universalsleep.mixin;

import io.github.universalsleep.Config;
import io.github.universalsleep.Detection;
import io.github.universalsleep.SleepOverride;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Detection only: remembers which class denied sleep through the event. */
@Mixin(CanPlayerSleepEvent.class)
public abstract class CanPlayerSleepEventMixin {
    @Inject(method = "setProblem", at = @At("HEAD"))
    private void universalSleepOverride$recordSource(Player.BedSleepingProblem problem, CallbackInfo ci) {
        if (problem != null && Config.get(Config.DETECTION)) {
            Class<?> caller = Detection.problemSetter(CanPlayerSleepEvent.class);
            if (caller != null) {
                SleepOverride.recordEventDenier(caller);
            }
        }
    }
}
