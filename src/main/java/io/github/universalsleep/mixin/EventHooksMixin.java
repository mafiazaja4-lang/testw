package io.github.universalsleep.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.universalsleep.SleepOverride;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Runs after every CanContinueSleepingEvent listener, whatever its priority. */
@Mixin(EventHooks.class)
public abstract class EventHooksMixin {
    @ModifyReturnValue(method = "canEntityContinueSleeping", at = @At("RETURN"))
    private static boolean universalSleepOverride$keepSleeping(
            boolean original, LivingEntity sleeper, Player.BedSleepingProblem problem) {
        return SleepOverride.keepSleeping(sleeper, problem, original);
    }
}
