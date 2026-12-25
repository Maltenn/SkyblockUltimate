package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemPages.Item;
import io.github.maltenn.skyblockultimate.api.item.ItemPages.Page;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ItemPagesPageTest {
    private final List<String> asked = new ArrayList<>();
    private final AnimationClock clock = new AnimationClock();
    private ItemPagesPage page;
    private UiRoot root;
    private long time;

    private void open(float width, float height, ItemPages pages) {
        clock.setReducedMotion(true);
        page = new ItemPagesPage(new ItemPagesPage.Source() {
            @Override public void press(int slot) { asked.add("press " + slot); }
            @Override public void search(String words) { asked.add("search " + words); }
            @Override public Optional<ItemTip> tip(int at, int place) {
                return Optional.of(new ItemTip("DIAMOND", "§bItem " + at + "/" + place, List.of()));
            }
        }, pages, "");
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock,
                new Clipboard.Memory()));
        root.resize(new Rect(0, 0, width, height));
        draw();
        root.focus(page.field());
        wait(1000);
    }

    private void wait(int millis) {
        for (int i = 0; i <= millis / 50; i++) clock.advanceTo(time += 50_000_000);
    }

    private static Page full(int slot, Optional<Set<Integer>> found) {
        return new Page(slot, "Page " + slot, "Full · 2h", Tone.NEUTRAL, 45,
                IntStream.range(0, 45).mapToObj(i -> new Item(i, "ITEM_" + slot, 64)).toList(), found, "");
    }

    private static Page unseen(int slot) {
        return new Page(slot, "Page " + slot, "Never opened", Tone.NEUTRAL, 0, List.of(), Optional.empty(), "");
    }

    private static ItemPages pages(List<Page> pages) {
        return new ItemPages(pages.size() + " pages", "Nothing", pages, Optional.of(new ItemPages.Action(99, "List")));
    }

    private static ItemPages storage(int count) {
        return pages(IntStream.range(0, count).mapToObj(slot -> full(slot, Optional.empty())).toList());
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private void point(Rect at, float x, float y) {
        root.pointerMove(new PointerEvent(at.x() + x, at.y() + y, -1, 0));
        draw();
    }

    private void click(Rect at, float x, float y) {
        var event = new PointerEvent(at.x() + x, at.y() + y, PointerEvent.LEFT, 0);
        root.pointerDown(event);
        root.pointerUp(event);
    }

    private void key(Key key) {
        root.key(new KeyEvent(key, 0));
        draw();
    }

    private long icons() {
        return draw().stream().filter(call -> call.contains("ITEM_")).count();
    }

    @Test
    void everyPageFitsAndNoneOverlapsOnEveryScreen() {
        for (float[] size : new float[][] {{480, 270}, {640, 360}, {960, 540}, {1920, 1080}, {320, 240}}) {
            var list = new ArrayList<>(IntStream.range(0, 27).mapToObj(slot -> full(slot, Optional.empty())).toList());
            list.add(unseen(27));
            list.add(unseen(28));
            open(size[0], size[1], pages(list));
            for (int i = 0; i < list.size(); i++) {
                Rect at = page.pageRect(i);
                assertTrue(at.x() >= 0 && at.right() <= size[0], size[0] + " " + at);
                for (int j = 0; j < i; j++) assertFalse(page.pageRect(j).intersects(at), i + " on " + j);
            }
        }
    }

    @Test
    void threePagesSideBySideAt480By270AndOnlyThoseInViewAreDrawn() {
        open(480, 270, storage(27));
        assertEquals(page.pageRect(0).y(), page.pageRect(2).y());
        assertTrue(page.pageRect(3).y() > page.pageRect(0).y());
        assertTrue(icons() >= 7 * 45 - 9 * 9 && icons() <= 9 * 45, icons() + " icons");
        assertEquals(0, draw().stream().filter(call -> call.contains("ITEM_26")).count());
        root.scroll(240, 150, -1000);
        assertTrue(draw().stream().anyMatch(call -> call.contains("ITEM_26")));
        assertTrue(page.pageRect(26).bottom() <= 270);
    }

    @Test
    void aStillScreenIsNotRecordedAgain() {
        open(960, 540, storage(27));
        int paints = root.paintCount();
        for (int i = 0; i < 10; i++) draw();
        point(page.pageRect(0), 20, 20);
        int hovered = root.paintCount();
        point(page.pageRect(0), 21, 21);
        assertEquals(hovered, root.paintCount(), "the same slot");
        assertTrue(hovered <= paints + 2, paints + " to " + hovered);
    }

    @Test
    void pointingShowsTheTipAndAPressOpensThePage() {
        open(480, 270, storage(5));
        point(page.pageRect(1), 16 * 2 + 5, 12 + 16 + 5);
        assertEquals("§bItem 1/11", page.tip().orElseThrow().name());
        assertTrue(page.keyRect().isEmpty());
        assertEquals("Page 1, Full, 2h. Slot 12, 64 Item 1/11. Enter opens the page", page.label());
        assertTrue(asked.isEmpty(), "nothing by itself");
        click(page.pageRect(1), 40, 40);
        assertEquals(List.of("press 1"), asked);
        point(page.pageRect(0), 3, 3);
        assertTrue(page.tip().isEmpty(), "the title line has no item");
    }

    @Test
    void theTipGoesWhenThePointerIsOnTheSearchBox() {
        open(480, 270, storage(5));
        point(page.pageRect(1), 20, 20);
        assertTrue(page.tip().isPresent());
        point(page.field().bounds(), 5, 5);
        assertTrue(page.tip().isEmpty());
        point(page.pageRect(1), 20, 20);
        assertTrue(page.tip().isPresent());
    }

    @Test
    void theSecondPressOfADoubleClickThatOpenedTheScreenOpensNoPage() {
        open(480, 270, storage(5));
        page = new ItemPagesPage(new ItemPagesPage.Source() {
            @Override public void press(int slot) { asked.add("press " + slot); }
            @Override public void search(String words) { }
            @Override public Optional<ItemTip> tip(int at, int place) { return Optional.empty(); }
        }, storage(5), "");
        root = new UiRoot(page, root.context());
        root.resize(new Rect(0, 0, 480, 270));
        click(new Rect(0, 0, 480, 270), 60, 100);
        draw();
        wait(150);
        click(page.pageRect(1), 40, 40);
        assertTrue(asked.isEmpty(), asked.toString());
        wait(150);
        click(page.pageRect(1), 40, 40);
        assertEquals(List.of("press 1"), asked);
    }

    @Test
    void newerPagesLeaveTheSheetWhereTheWheelPutIt() {
        open(480, 270, storage(27));
        key(Key.TAB);
        key(Key.TAB);
        root.scroll(240, 150, -5);
        draw();
        float at = page.scroll();
        assertTrue(at > 0);
        page.show(storage(27)); // once a minute, for the ages
        draw();
        assertEquals(at, page.scroll());
    }

    @Test
    void aKeyInTheSameFrameAsTheWordsThatFoundNothing() {
        open(480, 270, storage(27));
        for (Key next : new Key[] {Key.TAB, Key.DOWN, Key.END, Key.ENTER, Key.RIGHT}) {
            page.show(storage(27));
            draw();
            page.show(pages(List.of()));
            root.key(new KeyEvent(next, 0));
        }
        page.show(storage(27));
        draw();
        key(Key.END);
        page.show(pages(List.of(unseen(26))));
        root.key(new KeyEvent(Key.UP, 0));
        root.key(new KeyEvent(Key.END, 0));
        draw();
    }

    @Test
    void aLargerWindowLeavesNoRoomForWhatWasNarrow() {
        open(480, 1080, storage(12));
        float narrow = page.pageRect(11).bottom();
        root.resize(new Rect(0, 0, 1920, 1080));
        draw();
        float top = page.pageRect(0).y(), below = 1080 - page.pageRect(11).bottom();
        assertTrue(page.pageRect(11).bottom() < narrow);
        assertEquals(top, below, 40, "in the middle, without an empty rest");
    }

    /** The panel's own height: the first and largest thing drawn. */
    private float bottom() {
        draw();
        return page.sheet().bottom();
    }

    @Test
    void theSheetEndsWhereWhatWasFoundEndsAndTheSearchBoxStays() {
        open(960, 540, storage(27));
        Rect box = page.field().bounds();
        float all = bottom();
        page.show(pages(List.of(unseen(3))));
        assertTrue(bottom() < all / 3, "one title line, not an empty window");
        assertEquals(box, page.field().bounds(), "typing goes on in the same place");
        page.show(storage(27));
        assertEquals(all, bottom());
    }

    @Test
    void theLineForNothingLiesOnThePanel() {
        open(480, 270, pages(List.of()));
        assertTrue(page.sheet().height() >= ItemPagesPage.HEAD + ItemPagesPage.EMPTY, page.sheet().toString());
        assertTrue(draw().stream().anyMatch(call -> call.contains("Nothing")));
    }

    @Test
    void theHeaderDropsWholePartsAndAPageKeepsItsName() {
        var bag = new Page(0, "Accessory Bag of mine", "12 pages unopened", Tone.NEUTRAL, 0, List.of(), Optional.empty(), "");
        open(320, 240, new ItemPages("20 pages · 310 free · 1 never opened", "Nothing", List.of(bag), Optional.empty()));
        String all = String.join("\n", draw());
        assertTrue(all.contains("20 pages") && !all.contains("1 never"), all);
        assertFalse(all.contains("310 f…") || all.contains("fr…"), all);
        assertTrue(all.contains("Accessory Bag of mine"), all);
    }

    @Test
    void aPageThatCannotOpenIgnoresThePress() {
        var closed = new Page(3, "Rift Storage 1", "44 free · 1d", Tone.WARNING, 45, List.of(new Item(0, "DIAMOND", 1)),
                Optional.empty(), "Opens in the Rift");
        open(480, 270, pages(List.of(closed)));
        click(page.pageRect(0), 5, 20);
        assertTrue(asked.isEmpty());
        point(page.pageRect(0), 5, 20);
        assertTrue(draw().stream().anyMatch(call -> call.contains("Opens in the Rift")));
    }

    @Test
    void theKeysReachEverySlotTheSearchAndTheButton() {
        open(480, 270, storage(27));
        root.typed('a');
        assertEquals(List.of("search a"), asked);
        key(Key.TAB);
        assertEquals("§bItem 0/0", page.tip().orElseThrow().name());
        assertTrue(page.keyRect().isPresent());
        key(Key.DOWN);
        key(Key.RIGHT);
        assertEquals("§bItem 0/10", page.tip().orElseThrow().name());
        for (int i = 0; i < 8; i++) key(Key.RIGHT);
        assertEquals("§bItem 1/9", page.tip().orElseThrow().name(), "over the edge into the next page");
        for (int i = 0; i < 4; i++) key(Key.DOWN);
        assertEquals("§bItem 4/0", page.tip().orElseThrow().name(), "and into the one below");
        key(Key.UP);
        assertEquals("§bItem 1/36", page.tip().orElseThrow().name());
        key(Key.END);
        assertTrue(page.scroll() > 0, "it stays in view");
        assertTrue(page.pageRect(26).bottom() <= 270);
        key(Key.ENTER);
        assertEquals("press 26", asked.getLast());
        root.typed('b');
        assertEquals("search ab", asked.getLast());
        root.key(new KeyEvent(Key.TAB, Modifiers.SHIFT));
        key(Key.ENTER);
        assertEquals("press 99", asked.getLast());
    }

    @Test
    void searchingDimsTheRestAndTheKeysStartAtTheMatch() {
        open(480, 270, storage(27));
        long veils = draw().stream().filter(call -> call.matches("fill .* 16x16 #C0.*")).count();
        page.show(pages(List.of(full(4, Optional.of(Set.of(7, 20))), unseen(9))));
        assertEquals(43, draw().stream().filter(call -> call.matches("fill .* 16x16 #C0.*")).count() - veils);
        key(Key.ENTER);
        assertEquals("§bItem 4/7", page.tip().orElseThrow().name());
        page.show(storage(27));
        draw();
        assertEquals("§bItem 4/7", page.tip().orElseThrow().name(), "the same page, wherever it is now");
        page.show(pages(List.of()));
        assertTrue(draw().stream().anyMatch(call -> call.contains("Nothing")));
        key(Key.DOWN);
        key(Key.TAB);
    }

    @Test
    void recordingAFullScreenIsCheap() {
        open(1920, 1080, storage(27));
        assertEquals(27 * 45, icons());
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 60; i++) {
            page.repaint();
            long begin = System.nanoTime();
            root.render(new RecordingPainter());
            best = Math.min(best, System.nanoTime() - begin);
        }
        assertTrue(best < 8_000_000, best / 1000 + " µs");
    }

    private static Page list(int slot, int rows, boolean opens) {
        return Page.list(slot, "Place " + slot, "×" + rows, Tone.NEUTRAL, IntStream.range(0, rows).mapToObj(i ->
                new ItemPages.Row(slot * 100 + i, "ROW_" + slot, "Thing " + i, "×64", "Spot " + i, "3h", Tone.WARNING,
                        opens ? "Open place" : "")).toList(), opens ? "" : "You have it", "outline");
    }

    @Test
    void aPlaceWithoutSlotsIsAListWhoseLinesArePressedOneByOne() {
        open(480, 270, pages(List.of(list(1, 2, false), list(2, 4, true), full(3, Optional.of(Set.of(7))), unseen(4))));
        assertEquals(page.pageRect(0).y(), page.pageRect(1).y(), "lists side by side");
        assertTrue(page.pageRect(2).y() >= page.pageRect(1).bottom(), "pages of slots below them");
        assertTrue(draw().stream().anyMatch(call -> call.contains("Spot 3")));
        point(page.pageRect(1), 30, 12 + 20 + 5);
        assertEquals("§bItem 2/1", page.tip().orElseThrow().name());
        assertEquals("Click · Open place", page.hint());
        assertEquals("Place 2, ×4. Thing 1 ×64, Spot 1, 3h. Enter: Open place", page.label());
        click(page.pageRect(1), 140, 12 + 20 + 5);
        click(page.pageRect(0), 30, 15);
        click(page.pageRect(1), 30, 4);
        assertEquals(List.of("press 201", "press 2"), asked, "the line, nothing, the title");
        point(page.pageRect(1), 30, 4);
        assertTrue(draw().stream().anyMatch(call -> call.contains("Click to outline")));
        point(page.pageRect(0), 30, 15);
        assertEquals("You have it", page.hint());
    }

    @Test
    void theKeysGoLineByLineAndUpToATitleThatDoesSomething() {
        open(480, 270, pages(List.of(list(1, 2, false), list(2, 40, true), full(3, Optional.of(Set.of(7))))));
        key(Key.TAB);
        assertEquals("§bItem 1/0", page.tip().orElseThrow().name());
        key(Key.DOWN);
        key(Key.RIGHT);
        assertEquals("§bItem 2/1", page.tip().orElseThrow().name(), "the line beside it");
        key(Key.UP);
        key(Key.UP);
        assertTrue(page.tip().isEmpty());
        assertEquals("Place 2, ×40. Enter to outline", page.label());
        key(Key.ENTER);
        for (int i = 0; i < 40; i++) key(Key.DOWN);
        assertEquals("§bItem 2/39", page.tip().orElseThrow().name());
        Rect ring = page.keyRect().orElseThrow();
        assertTrue(ring.y() > 24 && ring.bottom() <= 270, "a list longer than the view follows its line " + ring);
        assertTrue(draw().stream().filter(call -> call.contains("ROW_2")).count() <= 13, "only lines in view");
        key(Key.ENTER);
        assertEquals(List.of("press 2", "press 239"), asked);
        key(Key.DOWN);
        assertEquals("§bItem 3/0", page.tip().orElseThrow().name());
        key(Key.UP);
        assertEquals("§bItem 1/1", page.tip().orElseThrow().name(), "the last line of the list above");
        key(Key.UP);
        key(Key.UP);
        assertTrue(page.field().isFocused(), "a title that does nothing is no stop");
    }

    private Rect bar() {
        return draw().stream().filter(c -> c.matches("fill \\S+ 3x\\S+ .*")).map(c -> c.split(" ")).map(c -> {
            String[] at = c[1].split(","), size = c[2].split("x");
            return new Rect(Float.parseFloat(at[0]), Float.parseFloat(at[1]), 3, Float.parseFloat(size[1]));
        }).filter(r -> r.x() > page.pageRect(2).right()).findFirst().orElseThrow();
    }

    @Test
    void theScrollbarIsDraggedAndOpensNoPage() {
        open(480, 270, storage(27));
        Rect bar = bar();
        float x = bar.centerX(), y = bar.y() + 2;
        root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        assertEquals(0, page.scroll(), "taking it moves nothing");
        root.pointerMove(new PointerEvent(x - 200, y + 40, -1, 0));
        float part = page.scroll();
        assertTrue(part > 0);
        assertEquals(y + 40, bar().y() + 2, 1, "it follows the pointer, also beside the bar");
        assertTrue(page.tip().isEmpty(), "no tooltip on the way");
        root.pointerMove(new PointerEvent(x, 5000, -1, 0));
        root.pointerUp(new PointerEvent(x, 5000, PointerEvent.LEFT, 0));
        float end = page.scroll();
        assertTrue(end > part);
        root.pointerMove(new PointerEvent(x, y, -1, 0));
        assertEquals(end, page.scroll(), "let go");
        root.pointerDown(new PointerEvent(x, bar.y() + 1, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(x, bar.y() + 1, PointerEvent.LEFT, 0));
        assertEquals(0, page.scroll(), "a click above it goes there");
        assertTrue(asked.isEmpty(), asked.toString());
    }

    @Test
    void thePageKeysAndHomeAndTheSearchKey() {
        open(480, 270, storage(27));
        key(Key.PAGE_DOWN);
        float once = page.scroll();
        assertTrue(once > 100 && once < 270, once + "");
        key(Key.TAB);
        assertTrue(page.pageRect(0).bottom() < page.keyRect().orElseThrow().y(), "Tab starts at what is in view");
        key(Key.HOME);
        assertEquals("§bItem 0/0", page.tip().orElseThrow().name());
        assertEquals(0, page.scroll());
        key(Key.LEFT);
        assertEquals("§bItem 0/0", page.tip().orElseThrow().name(), "nothing before the first");
        key(Key.RIGHT);
        key(Key.LEFT);
        assertEquals("§bItem 0/0", page.tip().orElseThrow().name());
        root.key(new KeyEvent(Key.TAB, Modifiers.SHIFT));
        assertTrue(page.field().isFocused());
        key(Key.TAB);
        root.key(new KeyEvent(Key.F, Modifiers.CTRL));
        assertTrue(page.field().isFocused());
        root.typed('a');
        key(Key.TAB);
        root.typed('b');
        key(Key.TAB);
        key(Key.BACKSPACE);
        assertEquals("search a", asked.getLast(), "Backspace on a slot goes on with the words");
        key(Key.PAGE_UP);
        assertEquals(0, page.scroll());
    }

    @Test
    void theWheelGlidesToWhereItWasTurned() {
        open(480, 270, storage(27));
        clock.setReducedMotion(false);
        float top = page.pageRect(0).y();
        draw();
        root.scroll(240, 150, -2);
        assertEquals(80, page.scroll());
        draw();
        clock.advanceTo(time += 30_000_000);
        draw();
        float between = page.pageRect(0).y();
        assertTrue(between < top && between > top - 80, "on its way: " + between);
        for (int i = 0; i < 40; i++) {
            clock.advanceTo(time += 30_000_000);
            draw();
        }
        assertEquals(top - 80, page.pageRect(0).y(), 0.5);
    }
}
