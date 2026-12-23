package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.device.GpuSurface;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.OptionalLong;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;

/**
 * Whole frames of the current scene, one after the other, without vertical sync or a frame limit.
 *
 * <p>At hundreds of frames a second the window system takes pictures at its own pace, and the wait for it swings by
 * more than a crowd costs. So the frames can also be drawn without showing them: then only the processor and the
 * graphics card set the pace. The game itself never lets the card fall more than two frames behind.
 */
final class CrowdFrames implements AutoCloseable {
    /**
     * How the frames are drawn: also handed to the window or not, work of this many microseconds added to each on the
     * client thread, as a fuller world would, and the frame limit ({@link #NO_LIMIT} for none).
     */
    record Way(boolean shown, int added, int limit) {
        Way(boolean shown) {
            this(shown, 0, NO_LIMIT);
        }
    }

    /**
     * Frames per second, and in microseconds per frame: the client thread's processor time, the graphics card's time,
     * the wait inside the window's calls, and the frame that only one in a hundred takes longer than.
     */
    record Result(double perSecond, double processor, double card, double window, double slow) {
    }

    /** The game's own value for "unlimited". */
    static final int NO_LIMIT = 260;

    private static final long LENGTH = 1_000_000_000L;
    /** So many frames first, or for so long. */
    private static final int WARMUP = 60;
    private static final long WARMUP_LENGTH = 300_000_000L;
    /** Frames whose card times may still be on their way. */
    private static final int SLOTS = 8;
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private final Minecraft client;
    private final Way way;
    private final Field surfaceField;
    private final GpuSurface surface;
    private final GpuQueryPool times = RenderSystem.getDevice().createTimestampQueryPool(SLOTS * 2);
    private int asked;
    private int frame;
    private long cardTicks;
    private int cardFrames;
    private long window;

    private CrowdFrames(Minecraft client, Way way) throws ReflectiveOperationException {
        this.client = client;
        this.way = way;
        surfaceField = Minecraft.class.getDeclaredField("windowSurface");
        surfaceField.setAccessible(true);
        surface = (GpuSurface) surfaceField.get(client);
        surfaceField.set(client, Proxy.newProxyInstance(GpuSurface.class.getClassLoader(),
                new Class<?>[] {GpuSurface.class}, (proxy, method, args) -> surface(method, args)));
    }

    static Result of(Minecraft client, Way way) throws ReflectiveOperationException {
        var options = client.options;
        boolean vsync = options.enableVsync().get();
        int limit = options.framerateLimit().get();
        var inactive = options.inactivityFpsLimit().get();
        options.enableVsync().set(false);
        options.framerateLimit().set(way.limit());
        // With no real input the game drops to 30, later 10 frames.
        options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        // The changed options reach the window with the next frame.
        client.renderFrame(true);
        try (CrowdFrames frames = new CrowdFrames(client, way)) {
            return frames.run();
        } finally {
            options.enableVsync().set(vsync);
            options.framerateLimit().set(limit);
            options.inactivityFpsLimit().set(inactive);
        }
    }

    private Result run() {
        long warm = System.nanoTime() + WARMUP_LENGTH;
        for (int i = 0; i < WARMUP && (i < SLOTS || System.nanoTime() < warm); i++) draw();
        cardTicks = 0;
        cardFrames = 0;
        window = 0;
        long[] took = new long[1024];
        long processor = THREADS.getCurrentThreadCpuTime();
        long start = System.nanoTime();
        long now = start;
        int drawn = 0;
        while (now - start < LENGTH) {
            draw();
            long after = System.nanoTime();
            if (drawn == took.length) took = Arrays.copyOf(took, drawn * 2);
            took[drawn++] = after - now;
            now = after;
        }
        processor = THREADS.getCurrentThreadCpuTime() - processor;
        double card = cardFrames == 0 ? Double.NaN
                : cardTicks * (double) RenderSystem.getDevice().getDeviceInfo().timestampPeriod() / 1000 / cardFrames;
        Arrays.sort(took, 0, drawn);
        return new Result(drawn * 1e9 / (now - start), processor / 1000.0 / drawn, card, window / 1000.0 / drawn,
                took[drawn * 99 / 100] / 1000.0);
    }

    private void draw() {
        int slot = frame % SLOTS * 2;
        if (frame >= SLOTS) {
            OptionalLong[] times = this.times.getValues(slot, 2);
            if (times[0].isPresent() && times[1].isPresent()) {
                cardTicks += times[1].getAsLong() - times[0].getAsLong();
                cardFrames++;
            }
        }
        asked = 0;
        RenderSystem.getDevice().createCommandEncoder().writeTimestamp(times, slot);
        long until = System.nanoTime() + way.added() * 1000L;
        while (System.nanoTime() < until) Thread.onSpinWait();
        client.renderFrame(true);
        if (asked < 2) throw new IllegalStateException("the game no longer asks for the window where expected");
        frame++;
    }

    private Object surface(Method method, Object[] args) throws Throwable {
        // Asked at the start of a frame, and again when its picture is drawn but not yet handed to the card.
        if (method.getName().equals("isAcquired") && ++asked == 2) {
            RenderSystem.getDevice().createCommandEncoder().writeTimestamp(times, frame % SLOTS * 2 + 1);
        }
        if (!way.shown()) {
            switch (method.getName()) {
                case "isAcquired" -> {
                    return false;
                }
                case "acquireNextTexture" -> {
                    return null;
                }
                default -> { }
            }
        }
        long start = System.nanoTime();
        try {
            return method.invoke(surface, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        } finally {
            window += System.nanoTime() - start;
        }
    }

    @Override
    public void close() throws ReflectiveOperationException {
        surfaceField.set(client, surface);
        times.close();
    }
}
