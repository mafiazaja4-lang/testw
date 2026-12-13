package io.github.universalsleep.gametest;

import io.github.universalsleep.UniversalSleepOverride;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The listeners registered here play the role of "another mod" that forbids sleep. */
@GameTestHolder(UniversalSleepOverride.MOD_ID)
@PrefixGameTestTemplate(false)
public class SleepGameTests {
    private static final BlockPos FOOT = new BlockPos(4, 2, 5);
    private static final BlockPos HEAD = FOOT.north();

    private static ServerPlayer setup(GameTestHelper helper, long time) {
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        helper.setBlock(FOOT.below(), Blocks.STONE);
        helper.setBlock(HEAD.below(), Blocks.STONE);
        helper.setBlock(FOOT, bed.setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(HEAD, bed.setValue(BedBlock.PART, BedPart.HEAD));
        helper.getLevel().setDayTime(time);
        helper.getLevel().updateSkyBrightness();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(FOOT.east()));
        player.moveTo(spot.x, spot.y, spot.z);
        return player;
    }

    private static void finish(GameTestHelper helper, ServerPlayer player) {
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void sleep(GameTestHelper helper, ServerPlayer player) {
        var result = player.startSleepInBed(helper.absolutePos(HEAD));
        helper.assertTrue(result.right().isPresent(), "denied: " + result.left().orElse(null));
        helper.assertTrue(player.isSleeping(), "player is not sleeping");
    }

    @GameTest(template = "empty", batch = "normal")
    public static void normalSleepAndWake(GameTestHelper helper) {
        ServerPlayer player = setup(helper, 18000);
        sleep(helper, player);
        player.stopSleepInBed(true, true);
        helper.assertFalse(player.isSleeping(), "player did not wake up");
        finish(helper, player);
    }

    @GameTest(template = "empty", batch = "day")
    public static void daytimeIsStillDenied(GameTestHelper helper) {
        ServerPlayer player = setup(helper, 6000);
        var result = player.startSleepInBed(helper.absolutePos(HEAD));
        helper.assertTrue(result.left().orElse(null) == Player.BedSleepingProblem.NOT_POSSIBLE_NOW,
                "vanilla daytime rule was lost");
        helper.assertFalse(player.isSleeping(), "slept during the day");
        finish(helper, player);
    }

    private static void denied(GameTestHelper helper, EventPriority priority) {
        Consumer<CanPlayerSleepEvent> mod = e -> e.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        ServerPlayer player = setup(helper, 18000);
        NeoForge.EVENT_BUS.addListener(priority, false, CanPlayerSleepEvent.class, mod);
        try {
            sleep(helper, player);
        } finally {
            NeoForge.EVENT_BUS.unregister(mod);
        }
        finish(helper, player);
    }

    @GameTest(template = "empty", batch = "deny_high")
    public static void overridesEventDenial(GameTestHelper helper) {
        denied(helper, EventPriority.HIGH);
    }

    /** Registered after our listener at the same priority, so only the method wrapper can rescue it. */
    @GameTest(template = "empty", batch = "deny_lowest")
    public static void overridesLateEventDenial(GameTestHelper helper) {
        denied(helper, EventPriority.LOWEST);
    }

    @GameTest(template = "empty", batch = "stay")
    public static void overridesContinueDenial(GameTestHelper helper) {
        Consumer<CanContinueSleepingEvent> mod = e -> e.setContinueSleeping(false);
        ServerPlayer player = setup(helper, 18000);
        sleep(helper, player);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, CanContinueSleepingEvent.class, mod);
        try {
            helper.assertTrue(EventHooks.canEntityContinueSleeping(player, null), "mod woke the player");
        } finally {
            NeoForge.EVENT_BUS.unregister(mod);
        }
        helper.getLevel().setDayTime(6000);
        helper.getLevel().updateSkyBrightness();
        helper.assertFalse(EventHooks.canEntityContinueSleeping(player, Player.BedSleepingProblem.NOT_POSSIBLE_NOW),
                "morning wake-up is broken");
        finish(helper, player);
    }

    @GameTest(template = "empty", batch = "click")
    public static void overridesCanceledBedClick(GameTestHelper helper) {
        Consumer<PlayerInteractEvent.RightClickBlock> mod = e -> e.setCanceled(true);
        ServerPlayer player = setup(helper, 18000);
        BlockPos head = helper.absolutePos(HEAD);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, PlayerInteractEvent.RightClickBlock.class, mod);
        try {
            player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(head), Direction.UP, head, false));
            helper.assertTrue(player.isSleeping(), "bed click stayed blocked");
        } finally {
            NeoForge.EVENT_BUS.unregister(mod);
        }
        finish(helper, player);
    }
}
