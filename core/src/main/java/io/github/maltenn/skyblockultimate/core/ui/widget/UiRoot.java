package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs one screen's component tree: layout, cached painting, hit testing, pointer capture,
 * hover and keyboard focus (Tab and Shift+Tab move through focusable components in tree order).
 *
 * <p>The platform's screen forwards input and calls {@link #render(Painter)} each frame. The draw
 * list is recorded again only when a component asked for it.
 */
public final class UiRoot {
    private final Component.RootHolder holder;
    private final DrawList drawList = new DrawList();
    private UiContext context;
    private Rect viewport = Rect.EMPTY;
    private boolean needsLayout = true;
    private boolean needsPaint = true;
    private Component focused;
    private Component hovered;
    private Component captured;
    private int paints;

    public UiRoot(Component content, UiContext context) {
        this.holder = new Component.RootHolder(this, content);
        this.context = context;
    }

    public void setContext(UiContext value) {
        context = value;
        markLayout();
    }

    public UiContext context() {
        return context;
    }

    /** Sets the area the screen fills, in UI space (on resize and GUI-scale change). */
    public void resize(Rect value) {
        if (!value.equals(viewport)) {
            viewport = value;
            markLayout();
        }
    }

    void markLayout() {
        needsLayout = true;
        needsPaint = true;
    }

    void markPaint() {
        needsPaint = true;
    }

    /** Draws the screen, recording again only if something changed. */
    public void render(Painter painter) {
        if (needsLayout) {
            needsLayout = false;
            holder.setBounds(viewport, context);
        }
        if (needsPaint) {
            needsPaint = false;
            drawList.clear();
            holder.paint(drawList, context);
            paints++;
        }
        drawList.replay(painter);
    }

    /** How often the draw list was recorded, for tests and the profiler. */
    public int paintCount() {
        return paints;
    }

    public Component focused() {
        return focused;
    }

    public void focus(Component component) {
        if (focused == component) {
            return;
        }
        if (focused != null) {
            focused.focused = false;
        }
        focused = component;
        if (component != null) {
            component.focused = true;
        }
        markPaint();
    }

    /** Focusable components in tree order. */
    public List<Component> focusOrder() {
        List<Component> out = new ArrayList<>();
        collectFocusable(holder, out);
        return out;
    }

    private static void collectFocusable(Component c, List<Component> out) {
        if (c.focusable()) {
            out.add(c);
        }
        for (Component child : c.children()) {
            collectFocusable(child, out);
        }
    }

    /** Deepest component under the point, last-painted first. */
    public Component hit(float x, float y) {
        return hit(holder, x, y);
    }

    private static Component hit(Component c, float x, float y) {
        if (!c.bounds().contains(x, y)) {
            return null;
        }
        List<Component> kids = c.children();
        for (int i = kids.size() - 1; i >= 0; i--) {
            Component found = hit(kids.get(i), x, y);
            if (found != null) {
                return found;
            }
        }
        return c;
    }

    public void pointerMove(PointerEvent event) {
        if (captured != null) {
            captured.onPointerDrag(event);
            return;
        }
        Component now = hit(event.x(), event.y());
        if (now != hovered) {
            if (hovered != null) {
                hovered.hovered = false;
            }
            hovered = now;
            if (now != null) {
                now.hovered = true;
            }
            markPaint();
        }
    }

    public boolean pointerDown(PointerEvent event) {
        for (Component c = hit(event.x(), event.y()); c != null; c = c.parent()) {
            if (c.onPointerDown(event)) {
                captured = c;
                focus(c.focusable() ? c : focused);
                return true;
            }
        }
        focus(null);
        return false;
    }

    public void pointerUp(PointerEvent event) {
        if (captured != null) {
            Component c = captured;
            captured = null;
            c.onPointerUp(event);
        }
    }

    public boolean scroll(float x, float y, float amount) {
        for (Component c = hit(x, y); c != null; c = c.parent()) {
            if (c.onScroll(x, y, amount)) {
                return true;
            }
        }
        return false;
    }

    public boolean key(KeyEvent event) {
        if (focused != null) {
            for (Component c = focused; c != null; c = c.parent()) {
                if (c.onKey(event)) {
                    return true;
                }
            }
        }
        if (event.key() == Key.TAB) {
            List<Component> order = focusOrder();
            if (!order.isEmpty()) {
                int at = order.indexOf(focused);
                int next = event.shift() ? (at <= 0 ? order.size() - 1 : at - 1) : (at + 1) % order.size();
                focus(order.get(next));
            }
            return true;
        }
        return false;
    }

    public boolean typed(int codePoint) {
        return focused != null && focused.onChar(codePoint);
    }
}
