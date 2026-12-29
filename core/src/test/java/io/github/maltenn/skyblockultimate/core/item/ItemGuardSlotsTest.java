package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry.Slotted;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ItemGuardSlotsTest {
    private final ClientThread thread = new ClientThread();
    private final List<String> errors = new ArrayList<>();

    ItemGuardSlotsTest() {
        thread.bindToCurrentThread();
    }

    @Test
    void legacyGuardsAndConfirmations() {
        var registry = new ItemGuardRegistry(thread, (id, where, error) -> errors.add(where),
                InstantSource.fixed(Instant.EPOCH));
        var seen = new ArrayList<Action>();
        registry.add(Id.of("legacy"), (item, action) -> {
            seen.add(action);
            return Optional.empty();
        });
        registry.add(Id.of("slots"), new ItemGuard.Guard() {
            public Optional<String> reason(SkyblockItem item, Action action) {
                return Optional.empty();
            }

            public Optional<String> reason(SkyblockItem item, Action action, int slot) {
                return slot < 3 ? Optional.empty() : Optional.of("slot " + slot);
            }
        });
        String id = "STONE";
        var stack = new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        for (Action action : Action.values()) {
            assertEquals(Optional.of("slot 3"), registry.check(stack, action, 3));
        }
        assertEquals(List.of(Action.values()), seen);
        assertEquals(Optional.of("slot 4"), registry.check(stack, Action.DROP, 4));
        assertTrue(registry.check(stack, Action.DROP, 4).isEmpty());
        var batch = List.of(new Slotted(stack, 2), new Slotted(stack, 3));
        assertEquals(1, registry.checkAll(batch, Action.SELL).orElseThrow().protectedStacks());
        assertTrue(registry.checkAll(batch, Action.SELL).isEmpty());
        assertTrue(errors.isEmpty());
    }

    @Test
    void anotherPressIsAnotherAction() {
        var registry = new ItemGuardRegistry(thread, (id, where, error) -> errors.add(where),
                InstantSource.fixed(Instant.EPOCH));
        registry.add(Id.of("left"), new ItemGuard.Guard() {
            public Optional<String> reason(SkyblockItem item, Action action) { return Optional.empty(); }

            public Optional<String> reason(SkyblockItem item, Action action, int slot, ItemGuard.Press press) {
                return press == ItemGuard.Press.RIGHT ? Optional.empty() : Optional.of(press.name());
            }
        });
        var stack = new SkyblockItem("STONE", Optional.empty(), "Stone", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        assertEquals(Optional.of("LEFT"), registry.check(stack, Action.MENU));
        assertTrue(registry.check(stack, Action.MENU, ItemGuard.NO_SLOT, ItemGuard.Press.RIGHT).isEmpty());
        assertEquals(Optional.of("SHIFT"), registry.check(stack, Action.MENU, ItemGuard.NO_SLOT, ItemGuard.Press.SHIFT));
        assertTrue(registry.check(stack, Action.MENU, ItemGuard.NO_SLOT, ItemGuard.Press.SHIFT).isEmpty());
        assertTrue(errors.isEmpty());
    }

    @Test
    void uncachedPlayerMarksRespectOrderAndRemoval() {
        var overlays = new SlotOverlayRegistry(thread, (id, where, error) -> errors.add(where));
        var bad = overlays.addPlayerSlots(Id.of("bad"), (s, i, surface) -> { throw new AssertionError(); });
        var first = overlays.addPlayerSlots(Id.of("first"), (s, i, surface) -> Optional.of(SlotDecoration.highlight(s)));
        var last = overlays.addPlayerSlots(Id.of("last"), (s, i, surface) -> Optional.of(SlotDecoration.highlight(8)));
        assertTrue(overlays.hasPlayerSlotProviders() && !overlays.isEmpty());
        assertEquals(SlotDecoration.highlight(3), overlays.playerSlotDecoration(3, Optional.empty(),
                SlotSurface.HOTBAR).orElseThrow());
        assertEquals(1, errors.size());
        bad.close();
        first.close();
        assertEquals(SlotDecoration.highlight(8), overlays.playerSlotDecoration(3, Optional.empty(),
                SlotSurface.HOTBAR).orElseThrow());
        last.close();
        assertTrue(overlays.isEmpty());
    }

    @Test
    void aFailingNoteDoesNotLetTheItemGo() {
        var registry = new ItemGuardRegistry(thread, (id, where, error) -> errors.add(where),
                InstantSource.fixed(Instant.EPOCH));
        registry.add(Id.of("broken"), new ItemGuard.Guard() {
            public Optional<String> reason(SkyblockItem item, Action action) {
                return Optional.of("kept");
            }

            public Runnable blocked(List<SkyblockItem> items, Action action) {
                throw new IllegalStateException();
            }
        });
        String id = "STONE";
        var stack = new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        assertEquals(Optional.of("kept"), registry.check(stack, Action.DROP));
        assertEquals(List.of("item block"), errors);
        assertTrue(registry.check(stack, Action.DROP).isEmpty(), "the same input again confirms");
    }

    /** An item worth keeping in a locked slot, shift-clicked in a shop: sold and moved with one click. */
    @Test
    void oneClickAsksOnce() {
        var registry = new ItemGuardRegistry(thread, (id, where, error) -> errors.add(where),
                InstantSource.fixed(Instant.EPOCH));
        registry.add(Id.of("everything"), (item, action) -> Optional.of(action.name()));
        String id = "STONE";
        var stack = new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        var click = List.of(Action.SELL, Action.MOVE);
        var asked = registry.checkClick(stack, click, 3).orElseThrow();
        assertEquals(Action.SELL, asked.action());
        assertEquals("SELL", asked.warning().reason());
        assertTrue(registry.checkClick(stack, click, 4).isPresent(), "another slot is another click");
        assertTrue(registry.checkClick(stack, click, 4).isEmpty(), "the same click again is the answer");
        assertTrue(registry.checkClick(stack, click, 4).isEmpty(), "and holds for a while");
        assertTrue(registry.checkClick(stack, click, 5).isPresent(), "but not for the same kind elsewhere");
        assertTrue(registry.checkAll(List.of(new Slotted(stack, ItemGuard.NO_SLOT)), Action.SELL).isEmpty(),
                "the button that completes it does not ask again");
        assertTrue(registry.checkAll(List.of(new Slotted(stack, ItemGuard.NO_SLOT)), Action.TRADE).isPresent());
    }

    /** SkyBlock asks twice before a drop itself: our question may add one press, never double them. */
    @Test
    void aYesToADropCoversSkyBlocksOwnQuestion() {
        Instant[] now = {Instant.EPOCH};
        var registry = new ItemGuardRegistry(thread, (id, where, error) -> errors.add(where), () -> now[0]);
        registry.add(Id.of("everything"), (item, action) -> Optional.of("kept"));
        var many = stack(64);
        assertTrue(registry.check(many, Action.DROP, 3).isPresent(), "ours");
        assertTrue(registry.check(many, Action.DROP, 3).isEmpty(), "goes to SkyBlock, which asks");
        now[0] = now[0].plusSeconds(2);
        assertTrue(registry.check(many, Action.DROP, 3).isEmpty(), "drops it");
        now[0] = now[0].plusSeconds(2);
        assertTrue(registry.check(stack(63), Action.DROP, 3).isEmpty(), "the rest of the stack too");
        now[0] = now[0].plusSeconds(4);
        assertTrue(registry.check(stack(62), Action.DROP, 3).isPresent(), "later it is a new question");
    }

    private static SkyblockItem stack(int count) {
        return new SkyblockItem("STONE", Optional.empty(), "Stone", List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }
}
