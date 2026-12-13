package io.github.universalsleep;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Independent copy of the checks in vanilla ServerPlayer#startSleepInBed. We do not call the game's private
 * helpers, so restrictions that another mod mixed into them do not leak into this result.
 */
public final class VanillaRules {
    private VanillaRules() {}

    /** Returns the first failing vanilla check that is not ignored, or null when the player may sleep. */
    @Nullable
    public static Player.BedSleepingProblem firstProblem(ServerPlayer player, BlockPos pos,
                                                         Set<SleepPolicy.Check> ignored) {
        var level = player.level();
        BlockState state = level.getBlockState(pos);
        if (player.isSleeping() || !player.isAlive() || player.isSpectator() || !state.isBed(level, pos, player)) {
            return Player.BedSleepingProblem.OTHER_PROBLEM;
        }
        if (!ignored.contains(SleepPolicy.Check.DIMENSION) && !level.dimensionType().natural()) {
            return Player.BedSleepingProblem.NOT_POSSIBLE_HERE;
        }
        Direction direction = state.hasProperty(HorizontalDirectionalBlock.FACING)
                ? state.getValue(HorizontalDirectionalBlock.FACING) : null;
        if (direction != null) {
            if (!ignored.contains(SleepPolicy.Check.DISTANCE)
                    && !reachable(player, pos) && !reachable(player, pos.relative(direction.getOpposite()))) {
                return Player.BedSleepingProblem.TOO_FAR_AWAY;
            }
            if (!ignored.contains(SleepPolicy.Check.OBSTRUCTION)
                    && (suffocating(player, pos.above())
                    || suffocating(player, pos.above().relative(direction.getOpposite())))) {
                return Player.BedSleepingProblem.OBSTRUCTED;
            }
        }
        if (!ignored.contains(SleepPolicy.Check.DAYTIME) && level.isDay()) {
            return Player.BedSleepingProblem.NOT_POSSIBLE_NOW;
        }
        if (!ignored.contains(SleepPolicy.Check.MONSTERS) && !player.isCreative()) {
            Vec3 c = Vec3.atBottomCenterOf(pos);
            AABB area = new AABB(c.x() - 8.0, c.y() - 5.0, c.z() - 8.0, c.x() + 8.0, c.y() + 5.0, c.z() + 8.0);
            if (!level.getEntitiesOfClass(Monster.class, area, m -> m.isPreventingPlayerRest(player)).isEmpty()) {
                return Player.BedSleepingProblem.NOT_SAFE;
            }
        }
        return null;
    }

    private static boolean reachable(ServerPlayer player, BlockPos pos) {
        Vec3 c = Vec3.atBottomCenterOf(pos);
        return Math.abs(player.getX() - c.x()) <= 3.0
                && Math.abs(player.getY() - c.y()) <= 2.0
                && Math.abs(player.getZ() - c.z()) <= 3.0;
    }

    private static boolean suffocating(ServerPlayer player, BlockPos pos) {
        return player.level().getBlockState(pos).isSuffocating(player.level(), pos);
    }

    /** Whether the given denial is the message of a check the user chose to ignore. */
    public static boolean isIgnored(@Nullable Player.BedSleepingProblem problem, Set<SleepPolicy.Check> ignored) {
        if (problem == Player.BedSleepingProblem.NOT_POSSIBLE_HERE) return ignored.contains(SleepPolicy.Check.DIMENSION);
        if (problem == Player.BedSleepingProblem.TOO_FAR_AWAY) return ignored.contains(SleepPolicy.Check.DISTANCE);
        if (problem == Player.BedSleepingProblem.OBSTRUCTED) return ignored.contains(SleepPolicy.Check.OBSTRUCTION);
        if (problem == Player.BedSleepingProblem.NOT_POSSIBLE_NOW) return ignored.contains(SleepPolicy.Check.DAYTIME);
        if (problem == Player.BedSleepingProblem.NOT_SAFE) return ignored.contains(SleepPolicy.Check.MONSTERS);
        return false;
    }
}
