package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import java.util.ArrayList;
import java.util.List;

/**
 * Lays out {@link Element} trees with box constraints and paints the result into a
 * {@link DrawList}. Pure Java and deterministic, so layouts are unit-tested without the game.
 */
public final class ElementLayout {
    private final TextMeasurer measurer;

    public ElementLayout(TextMeasurer measurer) {
        this.measurer = measurer;
    }

    public LayoutNode layout(Element element, Constraints c) {
        return switch (element) {
            case Element.Empty e -> LayoutNode.leaf(e, c.minWidth(), c.minHeight());
            case Element.Text t -> {
                float w = 0;
                for (Span span : t.spans()) {
                    w += measurer.width(span.text(), span.bold());
                }
                yield LayoutNode.leaf(t, c.clampWidth(w * t.scale()), c.clampHeight(measurer.lineHeight() * t.scale()));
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

    private LayoutNode box(Element.Box box, Constraints c) {
        BoxStyle s = box.style();
        float border = s.border() != null ? s.borderWidth() : 0;
        float padX = s.padding().horizontal() + 2 * border;
        float padY = s.padding().vertical() + 2 * border;
        Constraints inner = c.deflate(padX, padY);
        LayoutNode child = layout(box.child(), inner);
        float w = c.clampWidth(Math.max(s.minWidth(), child.width() + padX));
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
        switch (node.element()) {
            case Element.Text t -> {
                float cx = x;
                int base = theme.color(t.color());
                for (Span span : t.spans()) {
                    int color = span.color() != null ? theme.color(span.color()) : base;
                    out.text(span.text(), cx, y, t.scale(), color, span.bold(), t.shadow());
                    cx += measurer.width(span.text(), span.bold()) * t.scale();
                }
            }
            case Element.Box b -> {
                BoxStyle s = b.style();
                if (s.background() != null) {
                    out.fillRect(x, y, node.width(), node.height(), s.radius(), theme.color(s.background()));
                }
                if (s.border() != null) {
                    out.strokeRect(x, y, node.width(), node.height(), s.borderWidth(), s.radius(), theme.color(s.border()));
                }
            }
            case Element.Bar b -> {
                out.fillRect(x, y, node.width(), node.height(), 0, theme.color(b.track()));
                out.fillRect(x, y, node.width() * b.progress(), node.height(), 0, theme.color(b.fill()));
            }
            case Element.ItemIcon i -> out.item(i.itemId(), x, y, node.width());
            default -> {
            }
        }
        List<LayoutNode> children = node.children();
        for (int i = 0; i < children.size(); i++) {
            paint(children.get(i), x + node.childX()[i], y + node.childY()[i], theme, out);
        }
    }
}
