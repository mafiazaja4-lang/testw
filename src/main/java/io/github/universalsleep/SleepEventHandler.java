package io.github.universalsleep;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Tier 1: NeoForge events, at the lowest priority so we run after most other listeners. */
public final class SleepEventHandler {
    private SleepEventHandler() {}

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, false, CanPlayerSleepEvent.class, SleepEventHandler::onCanSleep);
        bus.addListener(EventPriority.LOWEST, false, CanContinueSleepingEvent.class, SleepEventHandler::onCanContinue);
        bus.addListener(EventPriority.LOWEST, true, PlayerInteractEvent.RightClickBlock.class,
                SleepEventHandler::onRightClickBed);
    }

    private static void onCanSleep(CanPlayerSleepEvent event) {
        Player.BedSleepingProblem problem = event.getProblem();
        if (problem == null) {
            return; // allowed, either by vanilla or by another mod relaxing the rules
        }
        ServerPlayer player = event.getEntity();
        SleepPolicy.Settings settings = Config.settings();
        if (!SleepPolicy.shouldOverride(settings, VanillaRules.isIgnored(problem, settings.ignored()))) {
            return;
        }
        // Vanilla denials stay unless ignored; only a change made by a mod is undone here.
        if (problem == event.getVanillaProblem() && !VanillaRules.isIgnored(problem, settings.ignored())) {
            return; // if a mod mixin caused this "vanilla" result, the method wrapper handles it
        }
        Player.BedSleepingProblem replacement = VanillaRules.firstProblem(player, event.getPos(), settings.ignored());
        if (replacement != problem) {
            Log.once("event:" + player.getUUID() + ":" + problem,
                    "Sleep restriction detected on CanPlayerSleepEvent (" + problem + "). Applying sleep override.");
            event.setProblem(replacement);
        }
    }

    private static void onCanContinue(CanContinueSleepingEvent event) {
        if (SleepOverride.keepSleeping(event.getEntity(), event.getProblem(), event.mayContinueSleeping())) {
            event.setContinueSleeping(true);
        }
    }

    private static void onRightClickBed(PlayerInteractEvent.RightClickBlock event) {
        boolean blocked = event.isCanceled() || event.getUseBlock() == TriState.FALSE;
        Player player = event.getEntity();
        if (!blocked || player.isSpectator()
                || !Config.get(Config.ENABLE) || !Config.get(Config.BYPASS_MODS)
                || !Config.get(Config.BYPASS_INTERACTION)
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof BedBlock)) {
            return;
        }
        // Sneaking with an item means "use the item", not "use the bed".
        if (player.isSecondaryUseActive()
                && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return;
        }
        Log.once("click:" + player.getUUID(), "Sleep restriction detected: a mod blocked the bed click. Applying sleep override.");
        event.setCanceled(false);
        event.setUseBlock(TriState.DEFAULT);
        event.setUseItem(TriState.DEFAULT);
    }
}
