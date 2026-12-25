package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.render.CameraZoom.Config;
import io.github.maltenn.skyblockultimate.api.render.ZoomEnded;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ZoomRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final SimpleEventBus events = new SimpleEventBus(thread, (owner, during, error) -> {
        throw new AssertionError(error);
    });
    private final ZoomRegistry zoom = new ZoomRegistry(thread, events);
    private final List<Double> ended = new ArrayList<>();

    ZoomRegistryTest() {
        thread.bindToCurrentThread();
        events.subscribe(Id.of("test"), ZoomEnded.class, EventPriority.NORMAL, event -> ended.add(event.magnification()));
    }

    private Config config(String mode) {
        return new Config(mode, 4, 1.25, 0, "cinematic", true);
    }

    @Test
    void handOnlyWhileEngaged() {
        var handle = zoom.apply(new Config("hold", 4, 1.25, 100, "scaled", true, true));
        assertFalse(zoom.hidesHand());
        zoom.key(true, 0);
        assertTrue(zoom.hidesHand());
        handle.set(config("hold"));
        assertFalse(zoom.hidesHand());
        handle.set(new Config("hold", 4, 1.25, 100, "scaled", true, true).withStart(6));
        assertTrue(zoom.hidesHand());
        zoom.key(false, 5);
        assertFalse(zoom.hidesHand());
    }

    @Test
    void holdAndWheel() {
        zoom.apply(config("hold"));
        assertFalse(zoom.scroll(1));
        zoom.key(true, 0);
        assertTrue(zoom.cinematic());
        assertEquals(4, zoom.frame(0));
        assertEquals(0.25, zoom.sensitivity());
        assertFalse(zoom.scroll(0));
        assertTrue(zoom.scroll(3));
        assertEquals(5, zoom.frame(1));
        zoom.key(false, 2);
        zoom.cancel();
        assertEquals(List.of(5.0), ended);
        assertFalse(zoom.cinematic());
        assertEquals(1, zoom.frame(3));
    }

    @Test
    void reducedMotionIsThereAtOnce() {
        zoom.apply(new Config("hold", 4, 1.25, 300, "cinematic", true));
        zoom.frame(0);
        zoom.key(true, 0);
        assertTrue(zoom.frame(16_000_000) < 2, "it glides otherwise");
        assertEquals(4, zoom.frame(32_000_000, true));
        zoom.key(false, 40_000_000);
        assertEquals(1, zoom.frame(48_000_000, true));
    }

    @Test
    void smartTapThenPressAndLongHold() {
        zoom.apply(config("smart"));
        zoom.key(true, 0);
        zoom.key(true, 100);
        zoom.key(false, 249_999_999);
        assertTrue(zoom.zoomed());
        zoom.key(true, 300_000_000);
        assertFalse(zoom.zoomed());
        zoom.key(false, 310_000_000);
        zoom.key(true, 400_000_000);
        zoom.key(false, 650_000_000);
        assertFalse(zoom.zoomed());
        assertEquals(List.of(4.0, 4.0), ended);
    }

    @Test
    void toggleAndCommand() {
        var handle = zoom.apply(config("toggle"));
        zoom.key(true, 0);
        zoom.key(false, 1);
        assertTrue(zoom.zoomed());
        zoom.key(true, 2);
        zoom.key(true, 3);
        assertFalse(zoom.zoomed());
        zoom.key(false, 4);
        handle.set(new Config("hold", 3, 2, 180, "scaled", false));
        zoom.command();
        zoom.key(false, 5);
        assertTrue(zoom.zoomed());
        assertFalse(zoom.scroll(-1));
        zoom.command();
        zoom.command();
        zoom.cancel();
        zoom.cancel();
        assertEquals(List.of(4.0, 3.0, 3.0), ended);
    }

    @Test
    void ownershipAndThread() throws InterruptedException {
        zoom.cancel();
        zoom.key(true, 0);
        zoom.command();
        assertFalse(zoom.scroll(1));
        assertFalse(zoom.zoomed());
        assertTrue(ended.isEmpty());
        var first = zoom.apply(config("hold"));
        var second = zoom.apply(config("toggle"));
        first.set(config("smart"));
        assertEquals("smart", zoom.config().mode());
        first.close();
        assertEquals("toggle", zoom.config().mode());
        zoom.command();
        second.close();
        assertFalse(zoom.zoomed());
        assertEquals(List.of(4.0), ended);
        var task = new java.util.concurrent.FutureTask<>(() -> assertThrows(IllegalStateException.class, zoom::command));
        Thread.startVirtualThread(task).join();
        assertTrue(task.state() == java.util.concurrent.Future.State.SUCCESS);
    }

    @Test
    void invalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> config("bad"));
        assertThrows(IllegalArgumentException.class, () -> config("smart").withStart(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> config("hold").withStart(17));
        assertThrows(IllegalArgumentException.class, () -> new Config("hold", 2, 1, 0, "scaled", true));
        assertThrows(IllegalArgumentException.class, () -> new Config("hold", 2, 2, -1, "scaled", true));
        assertThrows(IllegalArgumentException.class, () -> new Config("hold", 2, 2, 0, "bad", true));
    }
}
