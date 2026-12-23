package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Rows a provider hands over again are not laid out again, and still look as if they were. */
class MenuPanelRowsTest {
    private static final Id OWNER = Id.of("items.test");
    private final List<Element> rows = new ArrayList<>();
    private final Measurer measurer = new Measurer();
    private final ElementLayout layout = new ElementLayout(measurer);
    private final MenuPanelRegistry panels = registry();
    private int page;

    /** Counts how often a text is measured, and can change its font. */
    private static final class Measurer implements TextMeasurer {
        private final TextMeasurer font = new FixedWidthMeasurer();
        private float scale = 1;
        private int asked;

        @Override
        public float width(String text, TextStyle style) {
            asked++;
            return font.width(text, style) * scale;
        }

        @Override
        public float lineHeight() {
            return font.lineHeight();
        }

        @Override
        public float lineHeight(TextStyle style) {
            return font.lineHeight(style);
        }
    }

    private MenuPanelRegistry registry() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var made = new MenuPanelRegistry(thread, (id, during, e) -> fail(e));
        made.add(OWNER, contents -> Ui.card(Ui.header("Rows"), rows), element -> rows.contains(element)
                ? Optional.of(new PanelPart(Optional.empty(), Optional.empty(), Optional.of(() -> { }))) : Optional.empty());
        return made;
    }

    private MenuContents contents() {
        return new MenuContents(Optional.of(new Menu("test", "Page " + page, Optional.empty(), 54, List.of())), List.of());
    }

    private static List<String> paint(MenuPanelRegistry panels) {
        var painter = new RecordingPainter();
        panels.drawList().replay(painter);
        return painter.calls;
    }

    /** Draws the next page and compares it with a registry that knows nothing. */
    private void check(Theme theme, float width) {
        page++;
        var size = panels.update(contents(), theme, layout, width);
        var fresh = registry();
        assertEquals(fresh.update(contents(), theme, new ElementLayout(measurer), width), size);
        assertEquals(paint(fresh), paint(panels));
        for (float y = 0; y < size.height(); y += 3) {
            assertEquals(fresh.partAt(20, y).isPresent(), panels.partAt(20, y).isPresent());
        }
    }

    @Test
    void keptRowsFollowTheirNeighboursTheThemeAndTheWidth() {
        for (int i = 0; i < 12; i++) rows.add(Ui.row("Perk " + i, "1,234/" + i));
        float wide = Float.POSITIVE_INFINITY;
        check(Themes.MODERN, wide);
        check(Themes.MODERN, wide);
        rows.set(3, Ui.row("Perk 3", "a much longer value than all the others have"));
        check(Themes.MODERN, wide);
        rows.set(3, Ui.row("Perk 3", "1"));
        check(Themes.MODERN, wide);
        rows.removeFirst();
        rows.add(rows.get(2)); // the same row twice
        check(Themes.MODERN, wide);
        check(Themes.VANILLA, wide);
        check(Themes.MODERN, 60);
        rows.set(1, Ui.row("Perk with a long name", "2"));
        check(Themes.MODERN, 60);
        check(Themes.MODERN, 45);
        check(Themes.MODERN, wide);
    }

    @Test
    void aRepaintMeasuresOnlyWhatIsNewUntilTheNextRefresh() {
        for (int i = 0; i < 40; i++) rows.add(Ui.row("Perk " + i, "1,234/" + i));
        panels.update(contents(), Themes.MODERN, layout);
        int all = measurer.asked;
        measurer.asked = 0;
        page++;
        rows.set(7, Ui.row("Perk 7", "1,235/7"));
        panels.update(contents(), Themes.MODERN, layout);
        assertTrue(measurer.asked < all / 2, measurer.asked + " of " + all);
        // Another font is seen at the next refresh, which comes once a second.
        var before = paint(panels);
        measurer.scale = 2;
        panels.refresh();
        check(Themes.MODERN, Float.POSITIVE_INFINITY);
        assertNotEquals(before, paint(panels));
    }

    @Test
    void theMeterNamesTheFeatureOfAPanel() {
        rows.add(Ui.row("Perk", "1"));
        var meter = CostMeter.start();
        try {
            panels.update(contents(), Themes.MODERN, layout);
        } finally {
            CostMeter.stop(meter);
        }
        assertEquals(List.of("core.menu_panels", "items.test"),
                meter.costs("").stream().map(cost -> cost.owner().toString()).sorted().toList());
    }
}
