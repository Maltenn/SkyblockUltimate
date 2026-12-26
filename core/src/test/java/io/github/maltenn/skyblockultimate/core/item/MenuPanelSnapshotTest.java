package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuPanelSnapshotTest {
    private Subscription remove;

    @Test
    void removingACardDuringRebuildOnlyChangesTheNextPicture() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var panels = new MenuPanelRegistry(thread, (id, during, error) -> fail(error));
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var contents = new MenuContents(Optional.empty(), List.of());
        var owner = Id.of("items.test");
        panels.add(owner, menu -> {
            if (remove != null) remove.close();
            return Element.EMPTY;
        });
        assertEquals(Size.ZERO, panels.update(contents, Themes.MODERN, layout));
        var card = panels.add(owner, menu -> Ui.card("Test", Ui.row("Left", "3")));
        panels.update(contents, Themes.MODERN, layout);
        var first = new RecordingPainter();
        panels.drawList().replay(first);
        assertFalse(first.calls.isEmpty());

        remove = card;
        panels.refresh();
        panels.update(contents, Themes.MODERN, layout);
        var second = new RecordingPainter();
        panels.drawList().replay(second);
        assertEquals(first.calls, second.calls);
        assertEquals(Size.ZERO, panels.update(contents, Themes.MODERN, layout));
        assertTrue(panels.drawList().isEmpty());
    }
}
