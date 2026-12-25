package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SlotNettingTest {
    private final SlotNetting watch = new SlotNetting();
    private final SkyblockItem[] slots = new SkyblockItem[41];
    private final List<Event> events = new ArrayList<>();

    private static SkyblockItem stack(String id, int n) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), n, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void tick() {
        watch.update(this, slots, SkyblockItem::id, false, events::add);
    }

    @Test void movesSplitsAndEquipmentSwapsAreSilent() {
        slots[0] = stack("A", 5);
        slots[38] = stack("B", 1);
        slots[40] = stack("C", 1);
        tick();
        slots[1] = slots[0];
        slots[0] = null;
        tick();
        slots[1] = stack("A", 4);
        slots[0] = stack("A", 1);
        tick();
        Collections.swap(Arrays.asList(slots), 0, 38);
        tick();
        Collections.swap(Arrays.asList(slots), 0, 40);
        tick();
        assertEquals(List.of(), events);
        watch.update(this, slots, SkyblockItem::id, true, events::add);
        assertEquals(List.of(new InventorySnapshot(Map.of(0, slots[0], 1, slots[1]))), events);
    }

    @Test void wornChangesHaveTheirOwnBaselineAndNeverEnterStorage() {
        Runnable read = () -> watch.update(this, slots, SkyblockItem::id, true, true, events::add);
        read.run();
        assertEquals(List.of(), events);
        slots[8] = stack("MENU", 1);
        slots[36] = stack("BOOTS", 1);
        slots[40] = stack("OFFHAND", 1);
        read.run();
        assertEquals(new InventorySnapshot(Map.of(8, slots[8])), events.getFirst());
        assertEquals(new WornSnapshot(Map.of(36, slots[36], 40, slots[40])), events.get(1));
        events.clear();
        slots[36] = stack("BOOTS", 1);
        read.run();
        assertEquals(List.of(), events);
        slots[36] = null;
        read.run();
        assertEquals(new WornSnapshot(Map.of(40, slots[40])), events.getFirst());
        events.clear();
        watch.pause();
        read.run();
        assertEquals(List.of(new InventorySnapshot(Map.of(8, slots[8]))), events);
    }

    @Test void aSecondWornListenerGetsItsFirstReading() {
        slots[8] = stack("MENU", 1);
        slots[36] = stack("BOOTS", 1);
        Runnable read = () -> watch.update(this, slots, SkyblockItem::id, true, true, events::add);
        watch.wornListeners(1);
        read.run();
        events.clear();
        watch.wornListeners(1);
        read.run();
        assertEquals(List.of(), events);
        watch.wornListeners(2);
        read.run();
        assertEquals(new WornSnapshot(Map.of(36, slots[36])), events.getLast());
    }

    @Test void stackDeltaAndDrop() {
        slots[2] = stack("A", 5);
        tick();
        slots[2] = stack("A", 8);
        tick();
        slots[2] = null;
        tick();
        assertEquals(List.of(new ItemGained("A", "A", "A", 3), new ItemLost("A", "A", "A", 8)), events);
    }

    @Test void pauseOnlyReportsShiftAndNewPlayerStartsFresh() {
        slots[0] = stack("A", 2);
        tick();
        watch.pause();
        slots[0] = stack("B", 3);
        tick();
        watch.pause();
        slots[0] = null;
        watch.update(new Object(), slots, SkyblockItem::id, false, events::add);
        assertEquals(List.of(new InventoryShifted(Map.of("A", -2, "B", 3))), events);
    }

    @Test void emptySlotsAfterAServerSwitchAreNotAnInventory() {
        watch.update(this, slots, SkyblockItem::id, true, events::add);
        assertEquals(List.of(), events);
        slots[0] = stack("A", 2);
        watch.update(this, slots, SkyblockItem::id, true, events::add);
        assertEquals(new InventorySnapshot(Map.of(0, slots[0])), events.getFirst());
    }
}
