package io.github.maltenn.skyblockultimate.platform.world;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.function.BooleanSupplier;
import net.minecraft.client.renderer.LevelRenderer;
import org.slf4j.LoggerFactory;

/**
 * Keeps marks that show through walls visible with an Iris shader pack. The game draws them last, after emptying the
 * world's depth, or, while a screen effect still needs that depth, against an empty depth of their own. Packs need it too,
 * so Iris stops the emptying, and then walls hide the marks. With a pack in use the game is told to take its second
 * way. Iris is only asked through its public API; when that fails once, everything stays as the game and Iris do it.
 */
public final class ThroughWalls {
    public interface Applied {}

    private static final String IRIS = "net.irisshaders.iris.api.v0.IrisApi";
    private static final BooleanSupplier NO_PACK = () -> false;

    /** Null until the first frame of a world, when every mod has started. */
    private static BooleanSupplier packInUse;
    private static boolean failed;
    private static boolean own;

    private ThroughWalls() {
    }

    /** @param needed whether the game itself wants to keep the world's depth this frame */
    public static boolean ownDepth(boolean needed) {
        own = false;
        if (needed || failed) return needed;
        try {
            if (packInUse == null) packInUse = question(IRIS);
            return own = packInUse.getAsBoolean();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            LoggerFactory.getLogger("skyblockultimate").warn("Iris did not answer, walls may hide marks with a shader pack", e);
            return false;
        }
    }

    /** Whether a pack is in use, asked of this API; never without Iris. The lookup happens once. */
    static BooleanSupplier question(String api) throws ReflectiveOperationException {
        Class<?> type;
        try {
            type = Class.forName(api);
        } catch (ClassNotFoundException noIris) {
            return NO_PACK;
        }
        Object iris = type.getMethod("getInstance").invoke(null);
        Method inUse = type.getMethod("isShaderPackInUse");
        if (inUse.getReturnType() != boolean.class) throw new NoSuchMethodException("isShaderPackInUse has changed");
        return () -> {
            try {
                return (boolean) inUse.invoke(iris);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new UndeclaredThrowableException(e);
            }
        };
    }

    public static String status() {
        return !Applied.class.isAssignableFrom(LevelRenderer.class) ? "hook missing, walls hide them with a shader pack"
                : failed ? "Iris did not answer, walls may hide them with a shader pack"
                : own ? "kept visible with the shader pack" : "drawn by the game";
    }

    /** For the tests: another answer than Iris's, or null to ask Iris again. */
    public static void ask(BooleanSupplier instead) {
        packInUse = instead;
        failed = false;
        own = false;
    }
}
