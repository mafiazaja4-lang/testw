package io.github.universalsleep;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

/** Best-effort identification of whoever is interfering with sleep. */
public final class Detection {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static boolean reportedMixins;

    private Detection() {}

    /** Who called setProblem on the given event class; null when it was this mod itself. */
    public static Class<?> problemSetter(Class<?> event) {
        Class<?> caller = WALKER.walk(frames -> frames
                .<Class<?>>map(StackWalker.StackFrame::getDeclaringClass)
                .filter(c -> c != event && c != Detection.class && !c.getName().contains(".universalsleep.mixin."))
                .findFirst()
                .orElse(null));
        return caller == null || caller.getName().startsWith("io.github.universalsleep.Sleep") ? null : caller;
    }

    /** The direct caller of stopSleepInBed, ignoring the wrapper frames mixins add to the player class. */
    public static Class<?> wakeUpCaller(Class<?> player) {
        return WALKER.walk(frames -> frames
                .filter(f -> f.getDeclaringClass() != Detection.class)
                .filter(f -> !(f.getDeclaringClass() == player && (f.getMethodName().contains("stopSleepInBed")
                        || f.getMethodName().contains("universalSleepOverride"))))
                .<Class<?>>map(StackWalker.StackFrame::getDeclaringClass)
                .findFirst()
                .orElse(null));
    }

    public static boolean isGameOrLoaderClass(Class<?> c) {
        String n = c.getName();
        return n.startsWith("net.minecraft.") || n.startsWith("net.neoforged.")
                || n.startsWith("com.mojang.") || n.startsWith("java.");
    }

    public static String describe(Class<?> c) {
        if (c == null) {
            return "unknown source";
        }
        String module = c.getModule().getName();
        return c.getName() + (module == null ? "" : " (mod/module: " + module + ")");
    }

    /** Lists, once per session, other mods' mixins on sleep related classes. These are suspects, not proof. */
    public static synchronized void reportMixinSuspects() {
        if (reportedMixins) {
            return;
        }
        reportedMixins = true;
        Set<String> suspects = new TreeSet<>();
        for (Class<?> target : new Class<?>[] {ServerPlayer.class, Player.class, LivingEntity.class, BedBlock.class}) {
            try {
                for (Method method : target.getDeclaredMethods()) {
                    MixinMerged merged = method.getAnnotation(MixinMerged.class);
                    if (merged == null || merged.mixin().startsWith("io.github.universalsleep.")) {
                        continue;
                    }
                    String text = (merged.mixin() + " " + method.getName()).toLowerCase(Locale.ROOT);
                    if (text.contains("sleep") || text.contains("bed")) {
                        suspects.add(merged.mixin() + " -> " + target.getSimpleName());
                    }
                }
            } catch (Throwable t) {
                Log.debug("Could not inspect " + target.getName() + ": " + t);
            }
        }
        Log.info(suspects.isEmpty()
                ? "No sleep-related mixins from other mods were recognised by name."
                : "Other mixins that may affect sleep: " + String.join(", ", suspects));
    }
}
