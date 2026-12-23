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
    /** Frames per second, the client thread's processor time and the graphics card's time per frame, in microseconds. */
    record Result(double perSecond, double processor, double card) {
    }

    private static final long LENGTH = 1_000_000_000L;
    private static final int WARMUP = 60;
    /** Frames whose card times may still be on their way. */
    private static final int SLOTS = 8;
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private final Minecraft client;
    private final boolean shown;
    private final Field surfaceField;
    private final GpuSurface surface;
    private final GpuQueryPool times = RenderSystem.getDevice().createTimestampQueryPool(SLOTS * 2);
    private int asked;
    private int frame;
    private long cardTicks;
    private int cardFrames;

    private CrowdFrames(Minecraft client, boolean shown) throws ReflectiveOperationException {
        this.client = client;
        this.shown = shown;
        surfaceField = Minecraft.class.getDeclaredField("windowSurface");
        surfaceField.setAccessible(true);
        surface = (GpuSurface) surfaceField.get(client);
        surfaceField.set(client, Proxy.newProxyInstance(GpuSurface.class.getClassLoader(),
                new Class<?>[] {GpuSurface.class}, (proxy, method, args) -> surface(method, args)));
    }

    static Result of(Minecraft client, boolean shown) throws ReflectiveOperationException {
        var options = client.options;
        boolean vsync = options.enableVsync().get();
        int limit = options.framerateLimit().get();
        var inactive = options.inactivityFpsLimit().get();
        options.enableVsync().set(false);
        options.framerateLimit().set(260);
        // With no real input the game drops to 30, later 10 frames.
        options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        // The changed options reach the window with the next frame.
        client.renderFrame(true);
        try (CrowdFrames frames = new CrowdFrames(client, shown)) {
            return frames.run();
        } finally {
            options.enableVsync().set(vsync);
            options.framerateLimit().set(limit);
            options.inactivityFpsLimit().set(inactive);
        }
    }

    private Result run() {
        for (int i = 0; i < WARMUP; i++) draw();
        cardTicks = 0;
        cardFrames = 0;
        long processor = THREADS.getCurrentThreadCpuTime();
        long start = System.nanoTime();
        long now = start;
        int drawn = 0;
        while (now - start < LENGTH) {
            draw();
            drawn++;
            now = System.nanoTime();
        }
        processor = THREADS.getCurrentThreadCpuTime() - processor;
        double card = cardFrames == 0 ? Double.NaN
                : cardTicks * (double) RenderSystem.getDevice().getDeviceInfo().timestampPeriod() / 1000 / cardFrames;
        return new Result(drawn * 1e9 / (now - start), processor / 1000.0 / drawn, card);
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
        client.renderFrame(true);
        if (asked < 2) throw new IllegalStateException("the game no longer asks for the window where expected");
        frame++;
    }

    private Object surface(Method method, Object[] args) throws Throwable {
        // Asked at the start of a frame, and again when its picture is drawn but not yet handed to the card.
        if (method.getName().equals("isAcquired") && ++asked == 2) {
            RenderSystem.getDevice().createCommandEncoder().writeTimestamp(times, frame % SLOTS * 2 + 1);
        }
        if (!shown) {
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
        try {
            return method.invoke(surface, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Override
    public void close() throws ReflectiveOperationException {
        surfaceField.set(client, surface);
        times.close();
    }
}
