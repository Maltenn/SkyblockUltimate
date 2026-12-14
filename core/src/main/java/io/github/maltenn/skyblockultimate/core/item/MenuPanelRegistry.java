package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The {@link MenuPanels} service. The platform hands it the open menu's contents every frame; the
 * panels are rebuilt into one cached draw list only when the contents or the theme change, or once
 * a second ({@link #tick}), so an open chest costs a replay per frame.
 */
public final class MenuPanelRegistry implements MenuPanels {
    static final int REFRESH_EVERY_TICKS = 20;
    /** Space between stacked panels, in GUI pixels. */
    static final float GAP = 4;

    private record Entry(Id owner, Provider provider) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> providers = new ArrayList<>();
    private final DrawList drawList = new DrawList();
    private MenuContents built;
    private Theme builtTheme;
    private Size size = Size.ZERO;
    private boolean dirty = true;
    private int ticks;

    public MenuPanelRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription add(Id owner, Provider provider) {
        thread.check("MenuPanels.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(provider));
        providers.add(entry);
        dirty = true;
        return () -> {
            providers.remove(entry);
            dirty = true;
        };
    }

    /** Call once per client tick. */
    public void tick() {
        if (++ticks % REFRESH_EVERY_TICKS == 0) {
            dirty = true;
        }
    }

    public boolean isEmpty() {
        return providers.isEmpty();
    }

    /**
     * Brings the cached panels up to date for these contents and returns their size; {@link Size#ZERO}
     * when nothing is shown. Call on the client thread, then replay {@link #drawList()}.
     */
    public Size update(MenuContents contents, Theme theme, ElementLayout layout) {
        if (!dirty && contents.equals(built) && theme == builtTheme) {
            return size;
        }
        dirty = false;
        built = contents;
        builtTheme = theme;
        List<Element> panels = new ArrayList<>();
        for (Entry entry : List.copyOf(providers)) {
            try {
                Element panel = entry.provider().panel(contents);
                if (panel != null && !(panel instanceof Element.Empty)) {
                    panels.add(panel);
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "menu panel", e);
            }
        }
        drawList.clear();
        if (panels.isEmpty()) {
            size = Size.ZERO;
            return size;
        }
        LayoutNode node = layout.layout(Element.column(GAP, panels), Constraints.UNBOUNDED);
        layout.paint(node, 0, 0, theme, drawList);
        size = new Size(node.width(), node.height());
        return size;
    }

    public DrawList drawList() {
        return drawList;
    }
}
