package io.github.maltenn.skyblockultimate.core.pictures;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Area;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Pixels;
import io.github.maltenn.skyblockultimate.core.pictures.PictureEdit.Tool;
import io.github.maltenn.skyblockultimate.core.pictures.PictureFolder.Picture;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.*;
import io.github.maltenn.skyblockultimate.core.ui.widget.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PicturesTest {
    private final List<String> calls = new ArrayList<>();
    private PicturesPage page;
    private UiRoot root;

    @BeforeEach
    void open() {
        page = new PicturesPage(new PicturesPage.Host() {
            public void copy(Picture picture) { calls.add("copy " + picture.name()); }
            public void save(Picture picture, PictureEdit edit) { calls.add("save " + edit.crop() + edit.hidden().size()); }
            public void delete(Picture picture) { calls.add("delete " + picture.name()); }
            public void folder() { calls.add("folder"); }
        }, "24h");
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
    }

    private static List<Picture> pictures(int count) {
        return IntStream.range(0, count).mapToObj(i -> new Picture(Path.of("p" + i + ".png"), 1000L * i)).toList();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private void press(String button) {
        draw();
        var b = page.children().stream().filter(c -> c.label().equals(button)).findFirst().orElseThrow().bounds();
        click(b.x() + 3, b.y() + 3);
    }

    private void click(float x, float y) {
        root.pointerDown(new PointerEvent(x, y, PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent(x, y, PointerEvent.LEFT, 0));
    }

    private void drag(double x1, double y1, double x2, double y2) {
        draw();
        Rect r = page.largeRect();
        root.pointerDown(new PointerEvent((float) (r.x() + x1 * r.width()), (float) (r.y() + y1 * r.height()), PointerEvent.LEFT, 0));
        root.pointerMove(new PointerEvent((float) (r.x() + x2 * r.width()), (float) (r.y() + y2 * r.height()), PointerEvent.LEFT, 0));
        root.pointerUp(new PointerEvent((float) (r.x() + x2 * r.width()), (float) (r.y() + y2 * r.height()), PointerEvent.LEFT, 0));
    }

    @Test
    void gridFitsScrollsAndOpens() {
        assertTrue(draw().stream().anyMatch(s -> s.contains("Loading")));
        page.show(List.of());
        assertTrue(draw().stream().anyMatch(s -> s.contains("None yet")));
        assertFalse(root.key(new KeyEvent(Key.ENTER, 0)));
        page.show(pictures(40));
        draw();
        var tiles = page.tiles();
        assertEquals(8, tiles.size(), "four across and two down at the smallest usual size");
        for (var tile : tiles) assertTrue(tile.rect().right() <= 472 && tile.rect().bottom() <= 264, tile.toString());
        root.scroll(100, 100, -1);
        draw();
        assertEquals("p4.png", page.tiles().getFirst().picture().name());
        var second = page.tiles().get(1);
        click(second.rect().x() + 4, second.rect().y() + 4);
        draw();
        assertEquals("p5.png", page.large().name());
        assertTrue(page.tiles().isEmpty());
        root.key(new KeyEvent(Key.LEFT, 0));
        assertEquals("p4.png", page.large().name());
        press("Copy");
        press("Folder");
        assertEquals(List.of("copy p4.png", "folder"), calls);
        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertNull(page.large());
        assertFalse(root.key(new KeyEvent(Key.ESCAPE, 0)), "closes the screen");
        for (int i = 0; i < 30; i++) root.key(new KeyEvent(Key.DOWN, 0));
        draw();
        assertEquals("p39.png", page.tiles().getLast().picture().name());
    }

    @Test
    void deleteAsksAndTheNextOneTakesItsPlace() {
        page.show(pictures(3));
        assertTrue(page.open(Path.of("p1.png")));
        assertFalse(page.open(Path.of("gone.png")));
        press("Delete");
        assertTrue(calls.isEmpty());
        press("Newer");
        press("Delete");
        assertTrue(calls.isEmpty(), "asked again for another picture");
        press("Sure?");
        assertEquals(List.of("delete p0.png"), calls);
        page.show(pictures(3).subList(1, 3));
        assertEquals("p1.png", page.large().name());
        page.show(List.of());
        assertNull(page.large());
    }

    @Test
    void anImpatientThirdPressNeverAsksForTheNextPicture() {
        page.show(pictures(3));
        page.open(Path.of("p1.png"));
        press("Delete");
        press("Sure?");
        press("Delete");
        page.show(List.of(pictures(3).get(0), pictures(3).get(2)));
        assertEquals("p2.png", page.large().name());
        press("Delete");
        assertEquals(List.of("delete p1.png"), calls, "p2 was never confirmed");
    }

    @Test
    void aCopyThatIsDoneDoesNotTakeOverTheNextEdit() {
        page.show(pictures(2));
        page.open(Path.of("p0.png"));
        page.size(1920, 1080);
        press("Edit");
        drag(0, 0, 0.5, 1);
        page.show(pictures(3));
        assertFalse(page.open(Path.of("p2.png")));
        assertEquals("p0.png", page.large().name());
        assertTrue(page.editing().changed());
    }

    @Test
    void editingKeepsTheOriginalAndGivesTheChangesOnce() {
        page.show(pictures(2));
        page.open(Path.of("p0.png"));
        draw();
        assertEquals(Rect.EMPTY, page.largeRect());
        page.size(1920, 1080);
        assertEquals(1920.0 / 1080, page.largeRect().width() / page.largeRect().height(), 0.02);
        press("Edit");
        drag(0.25, 0.25, 0.75, 0.75);
        assertEquals(0.5, page.editing().crop().right() - page.editing().crop().left(), 0.01);
        ((Segmented) page.children().getFirst()).choose(1);
        drag(0.5, 0.5, 0.3, 0.3);
        drag(0.5, 0.5, 0.5, 0.5);
        assertEquals(1, page.editing().hidden().size(), "a click hides nothing");
        root.key(new KeyEvent(Key.Z, Modifiers.CTRL));
        assertTrue(page.editing().hidden().isEmpty());
        press("Undo");
        assertFalse(page.editing().changed());
        press("Save copy");
        assertTrue(calls.isEmpty(), "nothing to save");
        drag(0, 0, 0.5, 1);
        press("Save copy");
        assertEquals(1, calls.size());
        assertNull(page.editing());
        press("Edit");
        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertNull(page.editing());
        assertNotNull(page.large());
    }

    @Test
    void pixels() {
        int[] argb = new int[200];
        for (int i = 0; i < argb.length; i++) argb[i] = 0xFF000000 | i;
        var from = new Pixels(20, 10, argb);
        var edit = new PictureEdit();
        assertArrayEquals(argb, edit.apply(from).argb());
        assertTrue(edit.add(Tool.HIDE, Area.between(0.5, 0.5, 0, 0)));
        assertTrue(edit.add(Tool.CROP, Area.between(-3, 0.4, 0.55, 9)));
        var made = edit.apply(from);
        assertEquals(11, made.width());
        assertEquals(6, made.height());
        assertEquals(PictureEdit.COVER, made.argb()[0]);
        assertEquals(PictureEdit.COVER, made.argb()[9]);
        assertEquals(0xFF000000 | 90, made.argb()[10]);
        assertEquals(0xFF000000 | 100, made.argb()[11]);
        assertEquals(0xFF000000, argb[0], "the source stays");
    }

    @Test
    void folder(@TempDir Path folder) throws Exception {
        assertEquals(List.of(), PictureFolder.list(folder.resolve("none")));
        for (String name : List.of("a.png", "b.PNG", "notes.txt")) Files.writeString(folder.resolve(name), "x");
        Files.createDirectory(folder.resolve("sub.png"));
        Files.setLastModifiedTime(folder.resolve("a.png"), FileTime.fromMillis(9_000_000_000_000L));
        assertEquals(List.of("a.png", "b.PNG"), PictureFolder.list(folder).stream().map(Picture::name).toList());
        Path edit = PictureFolder.editOf(folder.resolve("a.png"));
        assertEquals("a_edit.png", edit.getFileName().toString());
        Files.writeString(edit, "x");
        assertEquals("a_edit2.png", PictureFolder.editOf(edit).getFileName().toString());
    }
}
