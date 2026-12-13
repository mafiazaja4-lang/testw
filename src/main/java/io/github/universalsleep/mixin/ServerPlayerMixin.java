package io.github.universalsleep.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.util.Either;
import io.github.universalsleep.Config;
import io.github.universalsleep.Detection;
import io.github.universalsleep.SleepOverride;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** Tier 3: wraps the whole method, so denials injected by other mods' mixins are seen too. */
@Mixin(value = ServerPlayer.class, priority = 1500)
public abstract class ServerPlayerMixin {
    @WrapMethod(method = "startSleepInBed")
    private Either<Player.BedSleepingProblem, Unit> universalSleepOverride$startSleep(
            BlockPos pos, Operation<Either<Player.BedSleepingProblem, Unit>> original) {
        return SleepOverride.aroundStartSleep((ServerPlayer) (Object) this, pos, p -> original.call(p));
    }

    @WrapMethod(method = "stopSleepInBed")
    private void universalSleepOverride$stopSleep(boolean wakeImmediately, boolean updateLevel,
                                                  Operation<Void> original) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (Config.get(Config.BLOCK_FORCED_WAKE)
                && SleepOverride.shouldBlockWakeUp(self, Detection.wakeUpCaller(ServerPlayer.class))) {
            return;
        }
        original.call(wakeImmediately, updateLevel);
    }
}
