package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudLayer.Config;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class HeldLayerTest {
    private final Id garden = Id.of("island.garden");
    private final Id widget = Id.of("test.card");
    private final HudLayout layout = new HudLayout();
    private final ClientThread thread = new ClientThread();
    private final HeldLayerState layer = new HeldLayerState(thread);

    @Test
    void scopesAndFallbacks() {
        Id global = HeldLayer.of(null);
        Id local = HeldLayer.of(garden);
        assertEquals(Id.of("held"), global);
        assertEquals(Id.of("held.island.garden"), local);
        assertSame(local, HeldLayer.of(Id.of("island.garden")));
        assertNull(HeldLayer.parent(global));
        assertEquals(garden, HeldLayer.parent(local));
        assertTrue(HeldLayer.is(local) && HeldLayer.is(global));
        assertFalse(HeldLayer.is(garden) || HeldLayer.is(null) || HeldLayer.is(Id.of("held_item")));
        assertTrue(layout.effectiveHeld(widget, null, true).isEmpty());
        assertTrue(layout.effectiveHeld(widget, garden, false).isEmpty());
        var base = WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 8, 8));
        var island = base.withLocked(true);
        var shared = base.withPlacement(Placement.screen(Anchor.TOP_LEFT, 30, 30));
        var specific = shared.withLocked(true);
        layout.put(null, widget, base);
        assertEquals(base, layout.effectiveHeld(widget, garden, false).orElseThrow());
        layout.put(garden, widget, island);
        assertFalse(HeldLayer.fromHeld(layout, widget, garden));
        assertEquals(island, layout.effectiveHeld(widget, garden, false).orElseThrow());
        assertEquals(island.withHidden(true), layout.effectiveHeld(widget, garden, true).orElseThrow());
        assertEquals(base.withHidden(true), layout.effectiveHeld(widget, null, true).orElseThrow());
        layout.put(global, widget, shared);
        assertEquals(shared, layout.effectiveHeld(widget, garden, true).orElseThrow());
        layout.put(local, widget, specific);
        assertEquals(specific, layout.effectiveHeld(widget, garden, true).orElseThrow());
        assertEquals(shared, layout.effectiveHeld(widget, null, true).orElseThrow());
        assertEquals(island, layout.effective(widget, garden).orElseThrow());
        layout.put(global, widget, null);
        assertTrue(HeldLayer.fromHeld(layout, widget, garden));
        assertFalse(HeldLayer.fromHeld(layout, widget, null));
    }

    @Test
    void tapShorterThanATickTogglesOnce() {
        thread.bindToCurrentThread();
        layer.apply(new Config("toggle", false));
        layer.key(false, true, true, false);
        assertTrue(layer.shown());
        layer.key(false, false, true, false);
        assertTrue(layer.shown());
        layer.key(false, true, true, false);
        assertFalse(layer.shown());
        // A press seen both as down and as a click is one edge, not two.
        layer.key(true, true, true, false);
        assertTrue(layer.shown());
        layer.key(true, false, true, false);
        assertTrue(layer.shown());
    }

    @Test
    void ownershipEdgesAndScreens() {
        assertThrows(IllegalArgumentException.class, () -> new Config("tap", false));
        assertThrows(IllegalStateException.class, () -> layer.key(true, true, false));
        thread.bindToCurrentThread();
        layer.command();
        layer.key(true, true, false);
        assertFalse(layer.shown());
        Config hold = new Config("hold", false);
        var first = layer.apply(hold);
        layer.key(true, true, false);
        assertTrue(layer.shown());
        layer.key(true, false, true);
        assertFalse(layer.shown());
        layer.key(false, true, false);
        layer.command();
        layer.key(false, true, false);
        assertTrue(layer.shown());
        layer.key(true, true, false);
        assertTrue(layer.shown());
        layer.key(false, true, false);
        assertFalse(layer.shown());
        var second = layer.apply(new Config("toggle", true));
        assertTrue(layer.replace());
        first.set(hold);
        assertFalse(layer.replace());
        first.close();
        assertTrue(layer.replace());
        layer.key(true, true, false);
        layer.key(true, true, false);
        assertTrue(layer.shown());
        layer.key(false, false, true);
        assertTrue(layer.shown());
        layer.key(false, false, false);
        assertFalse(layer.shown());
        layer.key(false, true, false);
        assertTrue(layer.shown());
        layer.key(true, true, false);
        assertFalse(layer.shown());
        layer.command();
        layer.key(false, true, false);
        assertTrue(layer.shown());
        layer.cancel();
        layer.key(false, true, false);
        assertFalse(layer.shown());
        layer.key(true, true, false);
        second.close();
        assertFalse(layer.shown() || layer.replace());
    }
}
