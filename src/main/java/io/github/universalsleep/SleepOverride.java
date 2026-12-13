package io.github.universalsleep;

import com.mojang.datafixers.util.Either;
import io.github.universalsleep.mixin.PlayerAccessor;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

/** Behaviour shared by the event handlers and the mixins. Server thread only. */
public final class SleepOverride {
    /** Counts startSleepInBed calls, so the bed block wrapper knows whether the attempt got that far. */
    private static final ThreadLocal<int[]> ATTEMPTS = ThreadLocal.withInitial(() -> new int[1]);
    /** Class that last set a problem on CanPlayerSleepEvent during the current attempt. */
    private static final ThreadLocal<Class<?>> EVENT_DENIER = new ThreadLocal<>();

    private SleepOverride() {}

    public static void recordEventDenier(Class<?> source) {
        EVENT_DENIER.set(source);
    }

    // ---------------------------------------------------------------- starting to sleep

    public static Either<Player.BedSleepingProblem, Unit> aroundStartSleep(
            ServerPlayer player, BlockPos pos,
            Function<BlockPos, Either<Player.BedSleepingProblem, Unit>> original) {
        ATTEMPTS.get()[0]++;
        EVENT_DENIER.remove();
        Log.debug("Sleep attempt detected: " + player.getScoreboardName() + " at " + pos.toShortString());

        Either<Player.BedSleepingProblem, Unit> result = original.apply(pos);
        try {
            if (result.right().isPresent()) {
                if (Config.get(Config.ENABLE) && Config.get(Config.BYPASS_MODS)) {
                    ensureSleeping(player, pos);
                }
                if (player.isSleeping()) {
                    Log.debug("Player successfully entered sleeping state.");
                }
                return result;
            }
            if (player.isSleeping()) {
                return result;
            }
            Player.BedSleepingProblem denial = result.left().orElse(null);
            SleepPolicy.Settings settings = Config.settings();
            if (!SleepPolicy.shouldOverride(settings, VanillaRules.isIgnored(denial, settings.ignored()))) {
                return result;
            }
            // With mod bypass off, only proceed when the denial really is vanilla's own.
            if (!settings.bypassMods()
                    && VanillaRules.firstProblem(player, pos, java.util.Set.of()) != denial) {
                return result;
            }
            Player.BedSleepingProblem vanilla = VanillaRules.firstProblem(player, pos, settings.ignored());
            if (vanilla != null) {
                Log.debug("Sleep stays denied by vanilla rules: " + vanilla);
                // Vanilla sets the spawn point before these two checks, so keep that behaviour.
                if (vanilla != denial && (vanilla == Player.BedSleepingProblem.NOT_POSSIBLE_NOW
                        || vanilla == Player.BedSleepingProblem.NOT_SAFE)) {
                    player.setRespawnPosition(player.level().dimension(), pos, player.getYRot(), false, true);
                }
                return Either.left(vanilla);
            }
            report(player, denial, EVENT_DENIER.get());
            forceSleep(player, pos);
            return player.isSleeping() ? Either.right(Unit.INSTANCE) : result;
        } catch (RuntimeException e) {
            Log.warn("Sleep override failed, keeping the original result.", e);
            return result;
        } finally {
            EVENT_DENIER.remove();
        }
    }

    private static void report(ServerPlayer player, @Nullable Player.BedSleepingProblem denial,
                               @Nullable Class<?> source) {
        if (Config.get(Config.DETECTION)) {
            Log.once("deny:" + player.getUUID() + ":" + denial + ":" + source,
                    "Sleep restriction detected (result: " + denial + ", source: "
                            + (source == null ? "not from CanPlayerSleepEvent, probably a mixin" : Detection.describe(source))
                            + "). Applying sleep override.");
            if (source == null) {
                Detection.reportMixinSuspects();
            }
        } else {
            Log.once("apply:" + player.getUUID(), "Applying sleep override.");
        }
        if (Config.get(Config.NOTIFY)) {
            player.displayClientMessage(Component.literal("[Sleep Override] A mod's sleep restriction was ignored."), true);
        }
    }

    /** Reproduces what a successful vanilla attempt does after all checks passed. */
    private static void forceSleep(ServerPlayer player, BlockPos pos) {
        player.setRespawnPosition(player.level().dimension(), pos, player.getYRot(), false, true);
        player.startSleeping(pos);
        ensureSleeping(player, pos);
        if (!player.isSleeping()) {
            return;
        }
        ((PlayerAccessor) player).universalSleepOverride$setSleepCounter(0);
        player.awardStat(Stats.SLEEP_IN_BED);
        CriteriaTriggers.SLEPT_IN_BED.trigger(player);
        player.serverLevel().updateSleepingPlayerList();
        Log.once("slept:" + player.getUUID(), "Player successfully entered sleeping state.");
    }

    /** If something cancelled startSleeping, apply the sleeping state directly. */
    private static void ensureSleeping(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        BlockState state = level.getBlockState(pos);
        if (player.isSleeping() || !player.isAlive() || !state.isBed(level, pos, player)) {
            return;
        }
        if (player.isPassenger()) {
            player.stopRiding();
        }
        state.setBedOccupied(level, pos, player, true);
        player.setPose(Pose.SLEEPING);
        player.setPos(pos.getX() + 0.5, pos.getY() + 0.6875, pos.getZ() + 0.5);
        player.setSleepingPos(pos);
        player.setDeltaMovement(Vec3.ZERO);
        player.hasImpulse = true;
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        player.serverLevel().updateSleepingPlayerList();
        Log.once("direct:" + player.getUUID(), "Sleeping state was blocked; applied it directly.");
    }

    // ---------------------------------------------------------------- staying asleep

    public static boolean keepSleeping(LivingEntity sleeper, @Nullable Player.BedSleepingProblem problem,
                                       boolean current) {
        if (current || !(sleeper instanceof ServerPlayer player)) {
            return current;
        }
        BlockPos pos = player.getSleepingPos().orElse(null);
        if (pos == null) {
            return current;
        }
        var level = player.level();
        boolean result = SleepPolicy.shouldKeepSleeping(Config.settings(), current,
                level.getBlockState(pos).isBed(level, pos, player), level.isDay(), problem != null);
        if (result) {
            Log.once("keep:" + player.getUUID(), "Sleep restriction detected while sleeping. Applying sleep override.");
        }
        return result;
    }

    /** Only used when blockModForcedWakeUp is on. */
    public static boolean shouldBlockWakeUp(ServerPlayer player, @Nullable Class<?> caller) {
        if (!Config.get(Config.ENABLE) || !Config.get(Config.BLOCK_FORCED_WAKE)) {
            return false;
        }
        if (caller == null || Detection.isGameOrLoaderClass(caller)
                || !player.isAlive() || !player.isSleeping() || player.level().isDay()) {
            return false;
        }
        Log.once("wake:" + player.getUUID() + ":" + caller.getName(),
                "Blocked forced wake-up from " + Detection.describe(caller));
        return true;
    }

    // ---------------------------------------------------------------- clicking the bed

    /** Rescues the case where a mod swallows the bed click before startSleepInBed is reached. */
    public static InteractionResult aroundBedUse(BlockState state, net.minecraft.world.level.Level level,
                                                 BlockPos pos, Player player,
                                                 java.util.function.Supplier<InteractionResult> original) {
        int before = ATTEMPTS.get()[0];
        InteractionResult result = original.get();
        if (!(player instanceof ServerPlayer serverPlayer)
                || ATTEMPTS.get()[0] != before
                || !Config.get(Config.ENABLE) || !Config.get(Config.BYPASS_MODS)
                || !Config.get(Config.BYPASS_INTERACTION)
                || player.isSleeping() || player.isSpectator()
                || !BedBlock.canSetSpawn(level)
                || state.getValue(BedBlock.OCCUPIED)) {
            return result;
        }
        BlockPos head = state.getValue(BedBlock.PART) == BedPart.HEAD
                ? pos : pos.relative(state.getValue(BedBlock.FACING));
        if (!(level.getBlockState(head).getBlock() instanceof BedBlock)) {
            return result;
        }
        Log.once("use:" + player.getUUID(), "Bed click was intercepted before the sleep attempt. Applying sleep override.");
        if (Config.get(Config.DETECTION)) {
            Detection.reportMixinSuspects();
        }
        serverPlayer.startSleepInBed(head).ifLeft(problem -> {
            if (problem.getMessage() != null) {
                serverPlayer.displayClientMessage(problem.getMessage(), true);
            }
        });
        return InteractionResult.SUCCESS;
    }
}
