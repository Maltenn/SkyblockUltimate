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
 *
 * <p>Input follows design-language.md 6.1: one layout for drawing and hit testing, the frontmost
 * child first, a consumed event never reaches its parent, a drag stays captured until release.
 * One popup layer (a dropdown's menu) sits over everything: it is hit first, a click outside it
 * closes it without reaching what is under it, Escape closes it first, and focus then returns to
 * the control that opened it.
 */
public final class UiRoot {
    private final Component.RootHolder holder;
    private final DrawList drawList = new DrawList();
    private UiContext context;
    private Rect viewport = Rect.EMPTY;
    private boolean needsLayout = true;
    private boolean needsPaint = true;
    private Component focused;
    private boolean focusVisible = true;
    private Component hovered;
    /** The last key was a Space that pressed something. */
    private boolean spaceUsed;
    private Component captured;
    private Component popupOpener;
    private int paints;
    private float pointerX = Float.NaN;
    private float pointerY = Float.NaN;

    private java.util.function.Consumer<UiSound> sounds = sound -> { };

    public UiRoot(Component content, UiContext context) {
        this.holder = new Component.RootHolder(this, content);
        this.context = context;
    }

    /** Who plays the screen's sounds; nobody by default. */
    public void onSound(java.util.function.Consumer<UiSound> value) {
        sounds = java.util.Objects.requireNonNull(value);
    }

    void sound(UiSound sound) {
        sounds.accept(sound);
    }

    public void setContext(UiContext value) {
        context = value;
        markLayout();
    }

    public UiContext context() {
        return context;
    }

    /** The area the screen fills, in UI space. */
    public Rect viewport() {
        return viewport;
    }

    /** Sets the area the screen fills, in UI space (on resize and GUI-scale change). */
    public void resize(Rect value) {
        if (!value.equals(viewport)) {
            viewport = value;
            closePopup();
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

    /** Lays out now if something asked for it, so bounds are current before a hit test. */
    public void layout() {
        if (needsLayout) {
            needsLayout = false;
            holder.setBounds(viewport, context);
        }
    }

    /** Draws the screen, recording again only if something changed. */
    public void render(Painter painter) {
        layout();
        if (needsPaint) {
            refreshHover();
            needsPaint = false;
            drawList.clear();
            holder.paint(drawList, context);
            paints++;
        }
        drawList.replay(painter);
    }

    /** Rows move and are made again under a pointer that rests: what is under it now is hovered. */
    private void refreshHover() {
        if (captured == null && !Float.isNaN(pointerX)) {
            hover(hit(pointerX, pointerY));
        }
    }

    private void hover(Component now) {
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

    /** How often the draw list was recorded, for tests and the profiler. */
    public int paintCount() {
        return paints;
    }

    public Component focused() {
        return focused;
    }

    /** The component under the pointer, or {@code null}. */
    public Component hovered() {
        return hovered;
    }

    public void focus(Component component) {
        if (focused == component) {
            return;
        }
        Component before = focused;
        if (before != null) {
            before.focused = false;
        }
        focused = component;
        if (component != null) {
            component.focused = true;
        }
        markPaint();
        if (before != null) {
            before.onBlur();
        }
    }

    // ---- popup layer ----------------------------------------------------------------------------

    /**
     * Shows {@code popup} over everything, at the bounds it already has (the opener places it).
     * Focus moves into it; closing it returns focus to {@code opener}.
     */
    public void openPopup(Component popup, Component opener) {
        closePopup();
        holder.setPopup(popup);
        popupOpener = opener;
        focus(popup.focusable() ? popup : focused);
        markPaint();
    }

    public Component popup() {
        return holder.popup;
    }

    /** Closes the popup, if one is open, and gives focus back to the control that opened it. */
    public void closePopup() {
        if (holder.popup == null) {
            return;
        }
        Component opener = popupOpener;
        Component popup = holder.popup;
        boolean focusInside = false;
        for (Component c = focused; c != null; c = c.parent()) {
            focusInside |= c == popup;
        }
        boolean hoverInside = false;
        for (Component c = hovered; c != null; c = c.parent()) {
            hoverInside |= c == popup;
        }
        if (hoverInside) {
            hovered.hovered = false;
            hovered = null;
        }
        if (captured != null && isInside(captured, popup)) {
            captured = null;
        }
        holder.setPopup(null);
        popupOpener = null;
        if (focusInside) {
            focus(opener);
        }
        markPaint();
    }

    private static boolean isInside(Component c, Component ancestor) {
        for (Component at = c; at != null; at = at.parent()) {
            if (at == ancestor) {
                return true;
            }
        }
        return false;
    }

    /** Focusable components in tree order. */
    public List<Component> focusOrder() {
        List<Component> out = new ArrayList<>();
        collectFocusable(holder.popup != null ? holder.popup : holder, out);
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
        layout();
        return hit(holder, x, y);
    }

    private static Component hit(Component c, float x, float y) {
        if (!c.bounds().contains(x, y)) {
            return null;
        }
        if (c.claimsPoint(x, y)) {
            return c;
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
        pointerX = event.x();
        pointerY = event.y();
        if (captured != null) {
            captured.onPointerDrag(event);
            return;
        }
        Component now = hit(event.x(), event.y());
        hover(now);
        if (now != null) {
            now.onHover(event);
        }
    }

    /** Whether focus rings show: true after keyboard input, false after a click. */
    public boolean focusVisible() {
        return focusVisible;
    }

    private void setFocusVisible(boolean value) {
        if (focusVisible != value) {
            focusVisible = value;
            markPaint();
        }
    }

    public boolean pointerDown(PointerEvent event) {
        setFocusVisible(false);
        Component target = hit(event.x(), event.y());
        Component popup = holder.popup;
        if (popup != null && (target == null || !isInside(target, popup))) {
            // A click outside the popup only closes it; it never reaches what lies under it.
            closePopup();
            return true;
        }
        for (Component c = target; c != null; c = c.parent()) {
            if (c.onPointerDown(event)) {
                if (c.root() == this) {
                    captured = c; // not when the click closed the popup it was in
                }
                // A menu that opened under the press keeps the keys, so the arrows walk through it.
                if (c.focusable() && c.root() == this && holder.popup == popup) {
                    focus(c);
                }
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
            markPaint();
        }
    }

    /** Whether a control holds the pointer since a press. What moves now would slip away under the click. */
    public boolean pressed() {
        return captured != null;
    }

    public boolean scroll(float x, float y, float amount) {
        if (holder.popup != null) {
            Component target = hit(x, y);
            if (target == null || !isInside(target, holder.popup)) {
                return true; // the page under an open popup does not scroll
            }
        }
        for (Component c = hit(x, y); c != null; c = c.parent()) {
            if (c.onScroll(x, y, amount)) {
                return true;
            }
        }
        return false;
    }

    public boolean key(KeyEvent event) {
        boolean used = pass(event);
        spaceUsed = used && event.key() == Key.SPACE;
        return used;
    }

    private boolean pass(KeyEvent event) {
        setFocusVisible(true);
        if (holder.popup != null && event.key() == Key.ESCAPE) {
            closePopup();
            return true;
        }
        Component start = focused != null ? focused : holder.popup != null ? holder.popup : holder.content;
        for (Component c = start; c != null; c = c.parent()) {
            if (c.onKey(event)) {
                return true;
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

    /**
     * Whether a key that is still down must not count again: a held Enter would run on from the button that opened a
     * question into the button that answers it. The same goes for a Space that a component took as a press, also after
     * the press moved the focus. A Space that nobody took is typed, and repeats.
     */
    public boolean heldPress(Key key) {
        return key == Key.ENTER || key == Key.SPACE && (spaceUsed || focused instanceof Button);
    }

    /** A typed character: the focused component first, then its parents, then the page. */
    public boolean typed(int codePoint) {
        Component start = focused != null ? focused : holder.content;
        for (Component c = start; c != null; c = c.parent()) {
            if (c.onChar(codePoint)) {
                return true;
            }
        }
        return false;
    }
}
