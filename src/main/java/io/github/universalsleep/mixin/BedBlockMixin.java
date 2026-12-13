package io.github.universalsleep.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.universalsleep.SleepOverride;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BedBlock.class, priority = 1500)
public abstract class BedBlockMixin {
    @WrapMethod(method = "useWithoutItem")
    private InteractionResult universalSleepOverride$useBed(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
            Operation<InteractionResult> original) {
        return SleepOverride.aroundBedUse(state, level, pos, player,
                () -> original.call(state, level, pos, player, hit));
    }
}
