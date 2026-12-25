package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.render.BreakCracks.Pace;
import io.github.maltenn.skyblockultimate.core.render.BreakCrackRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.slf4j.LoggerFactory;

/**
 * Times the block under the crosshair while the mining key is down. The cracks of that block, which the server sends in
 * jumps, are drawn by that time. Only the number the picture is made from changes.
 */
public final class BreakCrackHook {
    public interface Applied {}

    private static Pace pace = Pace.NONE;
    private static BlockPos digging;
    private static BlockState state;
    private static Block known;
    private static String id = "";
    private static long since;
    private static boolean failed;
    private static int drawn = -1;

    private BreakCrackHook() {}

    public static boolean available() {
        return !failed && Applied.class.isAssignableFrom(LevelExtractor.class);
    }

    public static void tick(Minecraft client, BreakCrackRegistry service, boolean skyblock) {
        service.report(available());
        // The time spent on the block stays when the pace changes, such as with an ability that starts.
        pace = skyblock && !failed ? service.current() : Pace.NONE;
        if (pace.ticks() == 0 || client.level == null || client.gameMode == null || !client.gameMode.isDestroying()
                || !(client.hitResult instanceof BlockHitResult hit)) {
            digging = null;
            return;
        }
        BlockPos at = hit.getBlockPos();
        BlockState now = client.level.getBlockState(at);
        if (now.getBlock() != known) {
            known = now.getBlock();
            id = BuiltInRegistries.BLOCK.getKey(known).toString();
        }
        if (!at.equals(digging) || now != state) {
            digging = at.immutable();
            state = now;
            since = System.nanoTime();
        }
    }

    /** The crack to draw at this place, 0 to 9. */
    public static int stage(BlockPos at, int server) {
        return drawn = paced(at, server);
    }

    /** For the tests: the last crack that was drawn. The game empties its own list with every frame. */
    public static int drawn() {
        return drawn;
    }

    private static int paced(BlockPos at, int server) {
        if (digging == null || !digging.equals(at) || !id.equals(pace.block())) return server;
        try {
            return pace.stage((System.nanoTime() - since) / 1_000_000, server);
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            digging = null;
            LoggerFactory.getLogger(BreakCrackHook.class).warn("Using the server's block cracks", error);
            return server;
        }
    }
}
