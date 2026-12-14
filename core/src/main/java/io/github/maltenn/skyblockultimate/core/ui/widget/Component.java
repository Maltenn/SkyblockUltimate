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

    public boolean isHovered() {
        return hovered;
    }

    public boolean onPointerDown(PointerEvent event) {
        return false;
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

        RootHolder(UiRoot owner, Component content) {
            this.owner = owner;
            this.content = adopt(content);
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
        }

        @Override
        public List<Component> children() {
            return List.of(content);
        }
    }
}
