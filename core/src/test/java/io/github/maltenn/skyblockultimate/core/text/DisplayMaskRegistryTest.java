package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class DisplayMaskRegistryTest {
    @Test void validatesAndCaches() {
        assertThrows(IllegalArgumentException.class, () -> new Mask(0, 2, "a"));
        assertThrows(IllegalArgumentException.class, () -> new Mask(0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> new Mask(-1, 0, "a"));
        assertThrows(IllegalArgumentException.class, () -> new Mask(1, 1, ""));
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var r = new DisplayMaskRegistry(thread, (id, phase, error) -> errors.add(id));
        assertTrue(r.isEmpty());
        var s = Surface.CHAT;
        assertTrue(r.masks(s, "abc").isEmpty());
        var calls = new AtomicInteger();
        var a = r.add(Id.of("one"), (surface, text) -> {
            calls.incrementAndGet();
            return List.of(new Mask(1, 3, "yy"));
        });
        var b = r.add(Id.of("two"), (surface, text) -> List.of(new Mask(0, 1, "x"), new Mask(0, 2, "ab")));
        var c = r.add(Id.of("bad"), (surface, text) -> { throw new IllegalStateException(); });
        var hit = r.masks(s, "abc");
        assertEquals(List.of(new Mask(0, 1, "x"), new Mask(1, 3, "yy")), hit);
        assertSame(hit, r.masks(s, "abc"));
        assertEquals(1, calls.get());
        r.invalidate();
        assertEquals(hit, r.masks(s, "abc"));
        assertEquals(2, calls.get());
        assertEquals(List.of(Id.of("two"), Id.of("bad")), errors);
        a.close();
        assertEquals(1, r.masks(s, "abc").size());
        b.close();
        c.close();
        assertTrue(r.isEmpty());
        var first = r.block(Id.of("one"), new Blocks(true, "coords", true));
        var last = r.block(Id.of("another"), Blocks.NONE);
        assertEquals(Blocks.NONE, r.blocks());
        assertEquals(Id.of("another"), errors.getLast());
        last.close();
        assertTrue(r.blocks().tabList());
        first.close();
        assertEquals(Blocks.NONE, r.blocks());
    }
}
