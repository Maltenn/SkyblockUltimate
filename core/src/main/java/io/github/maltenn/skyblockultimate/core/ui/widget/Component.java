package io.github.maltenn.skyblockultimate.core.ui.widget;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.List;

/**
 * An interactive element of a screen (settings, HUD editor panels). Components are retained: they
 * keep their state between frames, and the screen re-records its draw list only after something
 * called {@link #repaint()} or {@link #relayout()}.
 *
 * <p>Bounds are absolute, in UI space. Input handlers return whether they used the event.
 */
public abstract class Component {
    private Component parent;
    private Rect bounds = Rect.EMPTY;
    private boolean enabled = true;
    boolean focused;
    boolean hovered;

    /** The size this component wants within the constraints. */
    public abstract Size measure(UiContext ctx, Constraints constraints);

    /** Records how the component looks now. */
    public abstract void paint(DrawList out, UiContext ctx);

    public Role role() {
        return Role.GROUP;
    }

    /** Short name for narration, for example a button's text. */
    public String label() {
        return "";
    }

    /** Current value for narration, for example "on" or "42". */
    public String valueText() {
        return "";
    }

    public List<Component> children() {
        return List.of();
    }

    public boolean focusable() {
        return false;
    }

    /** Sets bounds and places children. Containers override {@link #arrange(UiContext)}. */
    public final void setBounds(Rect value, UiContext ctx) {
        bounds = value;
        arrange(ctx);
    }

    protected void arrange(UiContext ctx) {
    }

    public Rect bounds() {
        return bounds;
    }

    public Component parent() {
        return parent;
    }

    protected <C extends Component> C adopt(C child) {
        ((Component) child).parent = this;
        return child;
    }

    public boolean enabled() {
        return enabled && (parent == null || parent.enabled());
    }

    public void setEnabled(boolean value) {
        if (enabled != value) {
            enabled = value;
            repaint();
        }
    }

    public boolean isFocused() {
        return focused;
    }

    /**
     * Whether to draw the focus ring: focused, and the last input was the keyboard (6.2: a click
     * focuses without a ring; Tab, arrows or a shortcut show it).
     */
    public boolean focusVisible() {
        UiRoot root = uiRoot();
        return focused && (root == null || root.focusVisible());
    }

    public boolean isHovered() {
        return hovered;
    }

    public boolean onPointerDown(PointerEvent event) {
        return false;
    }

    /**
     * Whether this component takes the point before its children, for example a list's scroll
     * thumb, which lies over the rows (design-language.md 6.2, scrollbar).
     */
    protected boolean claimsPoint(float x, float y) {
        return false;
    }

    /** Whether the pointer is over this component or one of its children. */
    public boolean hoverWithin() {
        UiRoot root = root();
        if (root == null) {
            return hovered;
        }
        for (Component c = root.hovered(); c != null; c = c.parent) {
            if (c == this) {
                return true;
            }
        }
        return false;
    }

    /** Whether the keyboard focus is on this component or one of its children. */
    public boolean focusWithin() {
        UiRoot root = root();
        if (root == null) {
            return focused;
        }
        for (Component c = root.focused(); c != null; c = c.parent) {
            if (c == this) {
                return true;
            }
        }
        return false;
    }

    /** Moves the keyboard focus here. */
    public void requestFocus() {
        UiRoot root = root();
        if (root != null) {
            root.focus(this);
        }
    }

    /** The screen this component is on, or {@code null} while it is not attached. */
    public UiRoot uiRoot() {
        return root();
    }

    /** Tells the screen what the player just did here; silent until the platform listens. */
    protected final void sound(UiSound sound) {
        UiRoot root = root();
        if (root != null) {
            root.sound(sound);
        }
    }

    /** Called when the pointer moves over this component (it is the deepest one under it). */
    public void onHover(PointerEvent event) {
    }

    /** Called while the pointer is held after a down event this component used. */
    public void onPointerDrag(PointerEvent event) {
    }

    public void onPointerUp(PointerEvent event) {
    }

    public boolean onScroll(float x, float y, float amount) {
        return false;
    }

    public boolean onKey(KeyEvent event) {
        return false;
    }

    public boolean onChar(int codePoint) {
        return false;
    }

    /** Called after the keyboard focus moved from here to somewhere else. */
    protected void onBlur() {
    }

    /** Asks the screen to record its draw list again. */
    public void repaint() {
        UiRoot root = root();
        if (root != null) {
            root.markPaint();
        }
    }

    /** Asks the screen to lay out again, for example after a size change. */
    public void relayout() {
        UiRoot root = root();
        if (root != null) {
            root.markLayout();
        }
    }

    UiRoot root() {
        Component c = this;
        while (c.parent != null) {
            c = c.parent;
        }
        return c instanceof RootHolder holder ? holder.owner : null;
    }

    /** Invisible top component that links a tree to its {@link UiRoot}. */
    static final class RootHolder extends Component {
        final UiRoot owner;
        final Component content;
        Component popup;

        RootHolder(UiRoot owner, Component content) {
            this.owner = owner;
            this.content = adopt(content);
        }

        void setPopup(Component value) {
            if (popup != null) {
                popup.parent = null;
            }
            popup = value == null ? null : adopt(value);
        }

        @Override
        public Size measure(UiContext ctx, Constraints constraints) {
            return content.measure(ctx, constraints);
        }

        @Override
        protected void arrange(UiContext ctx) {
            content.setBounds(bounds(), ctx);
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            content.paint(out, ctx);
            if (popup != null) {
                popup.paint(out, ctx);
            }
        }

        @Override
        public List<Component> children() {
            return popup == null ? List.of(content) : List.of(content, popup);
        }
    }
}
