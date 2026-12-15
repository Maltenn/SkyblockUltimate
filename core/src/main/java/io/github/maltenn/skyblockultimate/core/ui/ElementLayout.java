package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/**
 * Lays out {@link Element} trees with box constraints and paints the result into a
 * {@link DrawList}. Pure Java and deterministic, so layouts are unit-tested without the game.
 */
public final class ElementLayout {
    private final TextMeasurer measurer;
    private final int maxCardLines;

    public ElementLayout(TextMeasurer measurer) {
        this(measurer, 0);
    }

    /**
     * @param maxCardLines most lines a HUD card ({@link BoxStyle#HUD_PANEL} around a column)
     *     shows before the rest fold into one "+n more" line (design-language.md 9.11); 0 shows
     *     every line, as the HUD editor does
     */
    public ElementLayout(TextMeasurer measurer, int maxCardLines) {
        this.measurer = measurer;
        this.maxCardLines = maxCardLines;
    }

    /**
     * A HUD card's column with its lines past {@code max} folded: the first {@code max - 1} lines,
     * then "+n more" in the label colour; meters stay. Anything else is returned as it is.
     */
    static Element.Box fold(Element.Box box, int max) {
        if (max <= 0 || !BoxStyle.HUD_PANEL.equals(box.style()) || !(box.child() instanceof Element.Flow flow)
                || flow.horizontal()) {
            return box;
        }
        int lines = 0;
        for (Element e : flow.children()) {
            if (isLine(e)) {
                lines++;
            }
        }
        if (lines <= max) {
            return box;
        }
        List<Element> kept = new ArrayList<>(max + 2);
        int shown = 0;
        boolean folded = false;
        for (Element e : flow.children()) {
            if (!isLine(e)) {
                kept.add(e);
            } else if (shown < max - 1) {
                kept.add(e);
                shown++;
            } else if (!folded) {
                kept.add(Ui.hint("+" + (lines - shown) + " more"));
                folded = true;
            }
        }
        return new Element.Box(new Element.Flow(false, kept, flow.gap(), flow.cross()), box.style());
    }

    /** A line of a card: anything but a meter (bare or in its spacing box) or a spacer. */
    private static boolean isLine(Element e) {
        if (e instanceof Element.Bar || e instanceof Element.Spacer || e instanceof Element.Empty) {
            return false;
        }
        return !(e instanceof Element.Box b && b.style().background() == null && b.child() instanceof Element.Bar);
    }

    public LayoutNode layout(Element element, Constraints c) {
        return switch (element) {
            case Element.Empty e -> LayoutNode.leaf(e, c.minWidth(), c.minHeight());
            case Element.Text t -> {
                float w = 0;
                for (Span span : t.spans()) {
                    w += measurer.width(span.text(), TextStyle.of(t.scale(), span.bold()));
                }
                yield LayoutNode.leaf(t, c.clampWidth(w), c.clampHeight(measurer.lineHeight(TextStyle.of(t.scale(), false))));
            }
            case Element.Spacer s -> LayoutNode.leaf(s, c.clampWidth(s.width()), c.clampHeight(s.height()));
            case Element.ItemIcon i -> LayoutNode.leaf(i, c.clampWidth(i.size()), c.clampHeight(i.size()));
            case Element.Bar b -> {
                float w = b.width() > 0 ? b.width() : Float.isFinite(c.maxWidth()) ? c.maxWidth() : 0;
                yield LayoutNode.leaf(b, c.clampWidth(w), c.clampHeight(b.height()));
            }
            case Element.Flex f -> wrap(f, layout(f.child(), c));
            case Element.Box b -> box(b, c);
            case Element.Flow f -> flow(f, c);
            case Element.Stack s -> stack(s, c);
        };
    }

    private LayoutNode wrap(Element element, LayoutNode child) {
        return new LayoutNode(element, child.width(), child.height(), List.of(child), new float[] {0}, new float[] {0});
    }

    private LayoutNode box(Element.Box original, Constraints c) {
        Element.Box box = fold(original, maxCardLines);
        BoxStyle s = box.style();
        float border = s.border() != null ? s.borderWidth() : 0;
        float padX = s.padding().horizontal() + 2 * border;
        float padY = s.padding().vertical() + 2 * border;
        Constraints inner = c.deflate(padX, padY);
        LayoutNode child = layout(box.child(), inner);
        float w = c.clampWidth(Math.max(s.minWidth(), child.width() + padX));
        if (w - padX > child.width()) {
            // A minimum width (or a tight parent) made the box wider than its content: lay the
            // content out again at the full inner width, so a card's values still reach its edge.
            float innerWidth = w - padX;
            child = layout(box.child(), new Constraints(innerWidth, innerWidth, inner.minHeight(), inner.maxHeight()));
        }
        float h = c.clampHeight(Math.max(s.minHeight(), child.height() + padY));
        return new LayoutNode(box, w, h, List.of(child),
                new float[] {s.padding().left() + border}, new float[] {s.padding().top() + border});
    }

    private LayoutNode flow(Element.Flow flow, Constraints c) {
        boolean h = flow.horizontal();
        List<Element> kids = flow.children();
        int n = kids.size();
        float maxMain = h ? c.maxWidth() : c.maxHeight();
        float maxCross = h ? c.maxHeight() : c.maxWidth();
        float gaps = n > 1 ? flow.gap() * (n - 1) : 0;
        LayoutNode[] nodes = new LayoutNode[n];
        float used = gaps;
        float weights = 0;
        // Fixed children first, each with what is left of the main axis.
        for (int i = 0; i < n; i++) {
            if (kids.get(i) instanceof Element.Flex flex) {
                weights += flex.weight();
                continue;
            }
            float left = Math.max(0, maxMain - used);
            nodes[i] = layout(kids.get(i), h ? Constraints.loose(left, maxCross) : Constraints.loose(maxCross, left));
            used += h ? nodes[i].width() : nodes[i].height();
        }
        // Flexible children share the rest, or take their natural size when the axis is unbounded.
        float free = Float.isFinite(maxMain) ? Math.max(0, maxMain - used) : 0;
        for (int i = 0; i < n; i++) {
            if (kids.get(i) instanceof Element.Flex flex) {
                if (Float.isFinite(maxMain)) {
                    float share = free * flex.weight() / weights;
                    nodes[i] = layout(flex, h ? new Constraints(share, share, 0, maxCross)
                            : new Constraints(0, maxCross, share, share));
                } else {
                    nodes[i] = layout(flex, h ? Constraints.loose(Float.POSITIVE_INFINITY, maxCross)
                            : Constraints.loose(maxCross, Float.POSITIVE_INFINITY));
                }
                used += h ? nodes[i].width() : nodes[i].height();
            }
        }
        float cross = 0;
        for (LayoutNode node : nodes) {
            cross = Math.max(cross, h ? node.height() : node.width());
        }
        cross = h ? c.clampHeight(cross) : c.clampWidth(cross);
        if (flow.cross() == Align.STRETCH) {
            for (int i = 0; i < n; i++) {
                float main = h ? nodes[i].width() : nodes[i].height();
                nodes[i] = layout(kids.get(i), h ? Constraints.tight(main, cross) : Constraints.tight(cross, main));
            }
        }
        float[] xs = new float[n];
        float[] ys = new float[n];
        float pos = 0;
        for (int i = 0; i < n; i++) {
            float childCross = h ? nodes[i].height() : nodes[i].width();
            float crossPos = switch (flow.cross()) {
                case START, STRETCH -> 0;
                case CENTER -> (cross - childCross) / 2;
                case END -> cross - childCross;
            };
            if (h) {
                xs[i] = pos;
                ys[i] = crossPos;
                pos += nodes[i].width() + flow.gap();
            } else {
                xs[i] = crossPos;
                ys[i] = pos;
                pos += nodes[i].height() + flow.gap();
            }
        }
        float main = h ? c.clampWidth(used) : c.clampHeight(used);
        return new LayoutNode(flow, h ? main : cross, h ? cross : main, List.of(nodes), xs, ys);
    }

    private LayoutNode stack(Element.Stack stack, Constraints c) {
        List<LayoutNode> nodes = new ArrayList<>(stack.children().size());
        float w = 0;
        float h = 0;
        for (Element child : stack.children()) {
            LayoutNode node = layout(child, c.loosen());
            nodes.add(node);
            w = Math.max(w, node.width());
            h = Math.max(h, node.height());
        }
        w = c.clampWidth(w);
        h = c.clampHeight(h);
        float[] xs = new float[nodes.size()];
        float[] ys = new float[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            xs[i] = (w - nodes.get(i).width()) * stack.alignment().fx();
            ys[i] = (h - nodes.get(i).height()) * stack.alignment().fy();
        }
        return new LayoutNode(stack, w, h, nodes, xs, ys);
    }

    /** Records the laid-out tree with its top-left corner at x, y. */
    public void paint(LayoutNode node, float x, float y, Theme theme, DrawList out) {
        paint(node, x, y, theme, out, false);
    }

    /** A box's corner radius in pixels: its own, or the theme's when it asks for a theme radius. */
    public static float radius(BoxStyle style, Theme theme) {
        float r = style.radius();
        if (r >= 0) {
            return r;
        }
        if (r == BoxStyle.RADIUS_THEME_SMALL) {
            return theme.number(ThemeTokens.RADIUS_SMALL, 0);
        }
        if (r == BoxStyle.RADIUS_THEME_LARGE) {
            return theme.number(ThemeTokens.RADIUS_LARGE, 0);
        }
        if (r == BoxStyle.RADIUS_THEME_HUD) {
            return theme.number(ThemeTokens.RADIUS_HUD, theme.number(ThemeTokens.RADIUS, 0));
        }
        return theme.number(ThemeTokens.RADIUS, 0);
    }

    private void paint(LayoutNode node, float x, float y, Theme theme, DrawList out, boolean onSurface) {
        boolean surface = onSurface;
        switch (node.element()) {
            case Element.Text t -> {
                float cx = x;
                int base = theme.color(t.color());
                TextShadow shadow = t.shadow() == TextShadow.SHADOW && onSurface
                        && theme.number(ThemeTokens.SURFACE_TEXT_SHADOW, 1) == 0 ? TextShadow.NONE : t.shadow();
                for (Span span : t.spans()) {
                    int color = span.color() != null ? theme.color(span.color()) : base;
                    TextStyle style = TextStyle.of(t.scale(), span.bold());
                    out.text(span.text(), cx, y, style, color, shadow);
                    cx += measurer.width(span.text(), style);
                }
            }
            case Element.Box b -> {
                BoxStyle s = b.style();
                float w = node.width();
                float h = node.height();
                float r = Math.min(radius(s, theme), Math.min(w, h) / 2);
                Surfaces.Kind kind = s.background() == null ? null : Surfaces.kindOf(s.background());
                // Raised boxes get the floating shadow on screens; HUD cards never do (section 4.5.5).
                if (s.elevation() > 0 && kind != Surfaces.Kind.HUD) {
                    Surfaces.floatShadow(out, theme, x, y, w, h, r);
                }
                if (s.background() != null) {
                    int fill = theme.color(s.background());
                    if (fill >>> 24 != 0) {
                        if (kind != null) {
                            Surfaces.fill(out, theme, kind, x, y, w, h, r, fill);
                        } else {
                            out.fillRect(x, y, w, h, r, fill);
                        }
                        surface = true;
                    }
                }
                if (s.border() != null && s.borderWidth() > 0) {
                    int line = theme.color(s.border());
                    if (line >>> 24 != 0) {
                        if (kind == Surfaces.Kind.HUD && s.borderWidth() == 1) {
                            Surfaces.hudEdge(out, theme, x, y, w, h, r, line);
                        } else if (ThemeTokens.BORDER.equals(s.border()) && s.borderWidth() == 1) {
                            Surfaces.glassEdge(out, theme, x, y, w, h, r);
                        } else {
                            out.strokeRect(x, y, w, h, s.borderWidth(), r, line);
                        }
                    }
                }
            }
            case Element.Bar b -> {
                // Both ends fully rounded (section 9.11); the track is a small well, with a shade
                // half a pixel deep along its top (one device pixel at GUI scale 2).
                float r = theme.number(ThemeTokens.RADIUS_SMALL, 0) > 0 ? node.height() / 2 : 0;
                out.fillRect(x, y, node.width(), node.height(), r, theme.color(b.track()));
                int shade = theme.color(ThemeTokens.INNER_SHADOW);
                if (shade >>> 24 != 0 && node.width() > 2 * r) {
                    out.fillRect(x + r, y, node.width() - 2 * r, 0.5f, 0, Colors.withAlpha(shade, (shade >>> 24) / 2));
                }
                float filled = node.width() * b.progress();
                if (filled > 0) {
                    float fr = Math.min(r, filled / 2);
                    // The default meter (accent) is the signature gradient across its fill, drifting
                    // on the ambient clock (sections 2.3 and 7.1); a status meter stays flat.
                    if (ThemeTokens.ACCENT.equals(b.fill())) {
                        Surfaces.signatureFill(out, theme, x, y, filled, node.height(), fr);
                    } else {
                        out.fillRect(x, y, filled, node.height(), fr, theme.color(b.fill()));
                    }
                }
            }
            case Element.ItemIcon i -> out.item(i.itemId(), x, y, node.width());
            default -> {
            }
        }
        List<LayoutNode> children = node.children();
        for (int i = 0; i < children.size(); i++) {
            paint(children.get(i), x + node.childX()[i], y + node.childY()[i], theme, out, surface);
        }
    }
}
