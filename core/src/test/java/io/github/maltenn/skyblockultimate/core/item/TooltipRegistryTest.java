package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class TooltipRegistryTest {
    @Test
    void idlessMenuInsertionsRejectBadIndicesAndCloseWithOwner() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var icon = new MenuItem(5, "minecraft:paper", Optional.empty(), 1, "Event", List.of("Starts in: 44h"));
        var menu = new Menu("calendar", "Calendar and Events", Optional.empty(), 54, List.of(icon));
        var line = new TooltipLine("about Fri 9 PM", TooltipLine.GRAY);
        var bad = registry.addMenu(Id.of("test.bad"), (m, i) -> List.of(new Tooltips.MenuLine(1, line)));
        var expected = List.of(new Tooltips.MenuLine(0, line));
        var good = registry.addMenu(Id.of("test.good"), (m, i) -> expected);
        assertFalse(registry.isEmpty());
        assertSame(expected, registry.menuLines(menu, icon));
        assertEquals(List.of(Id.of("test.bad")), errors);
        good.close();
        bad.close();
        assertTrue(registry.isEmpty());
    }

    @Test
    void theFirstComparisonWithAnAnswerCountsAndABrokenOneIsReportedOnce() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        assertEquals(List.of(), registry.comparison(item));
        var expected = List.of(LoreLine.of(new LoreSpan("Health: 300 +20", TooltipLine.GREEN, false)));
        var broken = registry.compare(Id.of("test.broken"), i -> { throw new IllegalStateException("test"); });
        var silent = registry.compare(Id.of("test.silent"), i -> List.of());
        var good = registry.compare(Id.of("test.good"), i -> expected);
        assertFalse(registry.isEmpty());
        assertEquals(expected, registry.comparison(item));
        assertEquals(expected, registry.comparison(item));
        assertEquals(List.of(Id.of("test.broken")), errors);
        good.close();
        assertEquals(List.of(), registry.comparison(item));
        silent.close();
        broken.close();
        assertTrue(registry.isEmpty());
    }

    @Test
    void menuLoreFiltersAddUpAndRejectBadIndices() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var icon = new MenuItem(5, "minecraft:wheat", Optional.empty(), 1, "BUY Wheat", List.of("a", "b", "c"));
        var menu = new Menu("orders", "Your Bazaar Orders", Optional.empty(), 54, List.of(icon));
        var first = registry.hideMenuLore(Id.of("test.first"), (m, i) -> BitSet.valueOf(new long[] {1}));
        var second = registry.hideMenuLore(Id.of("test.second"), (m, i) -> BitSet.valueOf(new long[] {4}));
        var bad = registry.hideMenuLore(Id.of("test.bad"), (m, i) -> BitSet.valueOf(new long[] {8}));
        assertFalse(registry.isEmpty());
        assertEquals(BitSet.valueOf(new long[] {5}), registry.hiddenLore(menu, icon));
        assertEquals(List.of(Id.of("test.bad")), errors);
        first.close();
        second.close();
        bad.close();
        assertTrue(registry.isEmpty());
    }

    @Test
    void menuWritersShareAnIconInLoreOrder() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> fail(error));
        var icon = new MenuItem(5, "minecraft:paper", Optional.empty(), 1, "Event", List.of("Starts in: 44h", "Lasts 1h"));
        var menu = new Menu("calendar", "Calendar and Events", Optional.empty(), 54, List.of(icon));
        var end = new Tooltips.MenuLine(1, new TooltipLine("Lion", TooltipLine.GOLD));
        var time = new Tooltips.MenuLine(0, new TooltipLine("Fri 9 PM", TooltipLine.GRAY));
        var last = new Tooltips.MenuLine(1, new TooltipLine("Last", TooltipLine.GRAY));
        registry.addMenu(Id.of("test.pet"), (m, i) -> List.of(end));
        registry.addMenu(Id.of("test.time"), (m, i) -> List.of(time, last));
        assertEquals(List.of(time, end, last), registry.menuLines(menu, icon));
    }

    @Test
    void menuWriterSwitchedOffByItsOwnErrorLeavesTheOthers() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var open = new ArrayList<io.github.maltenn.skyblockultimate.api.event.Subscription>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> open.getFirst().close());
        var icon = new MenuItem(5, "minecraft:paper", Optional.empty(), 1, "Event", List.of("Starts in: 44h"));
        var menu = new Menu("calendar", "Calendar and Events", Optional.empty(), 54, List.of(icon));
        open.add(registry.addMenu(Id.of("test.bad"), (m, i) -> { throw new IllegalStateException(); }));
        assertEquals(List.of(), registry.menuLines(menu, icon));
        assertTrue(registry.isEmpty());
    }

    @Test
    void colouredWritersShareRegistrationOrderAndFailureIsolation() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var first = new LoreEdit(0, 1, List.of());
        var both = new LoreEdit(0, 2, List.of());
        var color = registry.rewriteColored(Id.of("test.color"), (i, rgb, shift) -> {
            assertEquals(0, rgb);
            assertTrue(shift);
            return Optional.of(first);
        });
        assertFalse(registry.isEmpty());
        assertTrue(registry.ownedEdits(item, false).isEmpty());
        color.close();
        assertTrue(registry.isEmpty());
        registry.rewriteColored(Id.of("test.fail"), (i, rgb, shift) -> { throw new AssertionError(); });
        registry.rewriteColored(Id.of("test.black"), (i, rgb, shift) ->
                rgb == 0 && shift ? Optional.of(first) : Optional.empty());
        registry.rewriteLore(Id.of("test.plain"), (i, shift) -> Optional.of(both));
        assertEquals(List.of(both), registry.loreEdits(item, true));
        assertTrue(errors.isEmpty());
        assertEquals(List.of(first), registry.loreEdits(item, true, OptionalInt.of(0)));
        assertEquals(List.of(Id.of("test.fail"), Id.of("test.plain")), errors);
    }

    @Test
    void registrationWinsBeforeSortingAndBadWritersAreIsolated() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var item = new SkyblockItem("TEST", Optional.empty(), "", List.of("a", "b", "c"), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of());
        assertTrue(registry.isEmpty());
        var second = new LoreEdit(1, 3, List.of(LoreLine.original(2)));
        var first = new LoreEdit(0, 1, List.of());
        var sub = registry.rewriteLore(Id.of("test.good"), (i, shift) -> Optional.of(second));
        assertFalse(registry.isEmpty());
        sub.close();
        assertTrue(registry.isEmpty());
        registry.rewriteLore(Id.of("test.good"), (i, shift) -> Optional.of(second));
        registry.rewriteLore(Id.of("test.overlap"), (i, shift) -> Optional.of(new LoreEdit(0, 2, List.of())));
        registry.rewriteLore(Id.of("test.range"), (i, shift) -> Optional.of(new LoreEdit(3, 4, List.of())));
        registry.rewriteLore(Id.of("test.large"), (i, shift) -> Optional.of(
                new LoreEdit(0, 1, Collections.nCopies(81, LoreLine.original(0)))));
        var bad = registry.rewriteLore(Id.of("test.throw"), (i, shift) -> { throw new AssertionError(); });
        registry.rewriteLore(Id.of("test.first"), (i, shift) -> shift ? Optional.of(first) : Optional.empty());
        assertEquals(List.of(first, second), registry.loreEdits(item, true));
        bad.close();
        assertEquals(List.of(second), registry.loreEdits(item, false));
        assertEquals(List.of(Id.of("test.overlap"), Id.of("test.range"), Id.of("test.large"),
                Id.of("test.throw")), errors);
        assertThrows(IllegalArgumentException.class, () -> LoreLine.of());
        assertThrows(IllegalArgumentException.class, () -> new LoreEdit(2, 1, List.of()));
    }

    private final SkyblockItem item = new SkyblockItem("TEST", Optional.empty(), "", List.of("a", "b"), 1,
            Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
            List.of(), Optional.empty(), Map.of());

    @Test
    void onlyAcceptedWritersKeepTheirOwnersInLoreOrder() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> errors.add(owner));
        var first = new LoreEdit(0, 1, List.of());
        var last = new LoreEdit(1, 2, List.of());
        registry.rewriteLore(Id.of("test.last"), (i, shift) -> Optional.of(last));
        registry.rewriteLore(Id.of("test.overlap"), (i, shift) -> Optional.of(last));
        registry.rewriteLore(Id.of("test.range"), (i, shift) -> Optional.of(new LoreEdit(2, 3, List.of())));
        registry.rewriteLore(Id.of("test.throw"), (i, shift) -> { throw new AssertionError(); });
        registry.rewriteLore(Id.of("test.first"), (i, shift) -> Optional.of(first));
        assertEquals(List.of(new TooltipRegistry.OwnedEdit(Id.of("test.first"), first),
                new TooltipRegistry.OwnedEdit(Id.of("test.last"), last)), registry.ownedEdits(item, true));
        assertEquals(List.of(first, last), registry.loreEdits(item, true));
        assertEquals(List.of(Id.of("test.overlap"), Id.of("test.range"), Id.of("test.throw")), errors);
    }

    @Test
    void cappedPerProviderEvenBesideCardsAndOnIcons() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new TooltipRegistry(thread, (owner, during, error) -> fail(error));
        var a = Id.of("test.a");
        var b = Id.of("test.b");
        var line = new TooltipLine("text", 0);
        var provider = new Tooltips.ShiftProvider() {
            public List<TooltipLine> lines(SkyblockItem i, boolean shift) {
                return iconLines(i.lore(), shift);
            }
            public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
                return Collections.nCopies(shift ? 13 : 1, line);
            }
        };
        registry.addWithShift(a, provider);
        registry.addWithShift(b, provider);
        registry.addPrice(a, i -> Optional.empty());
        var owned = registry.ownedLines(item, true);
        assertEquals(24, owned.size());
        assertEquals(Collections.nCopies(12, new TooltipRegistry.OwnedLine(a, line)), owned.subList(0, 12));
        assertEquals(Collections.nCopies(12, new TooltipRegistry.OwnedLine(b, line)), owned.subList(12, 24));
        assertEquals(owned.subList(12, 24), registry.ownedLinesBesideCard(item, true));
        assertEquals(owned, registry.ownedIconLines(item.lore(), true));
        assertEquals(owned.stream().map(TooltipRegistry.OwnedLine::line).toList(), registry.lines(item, true));
        assertEquals(List.of(line, line), registry.iconLines(item.lore(), false));
    }
}
