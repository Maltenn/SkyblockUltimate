package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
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
    private final boolean foldHint;
    private final boolean narrow;
    private final LayoutMemo memo;
    private boolean gameFont;
    private static final LayoutNode OMIT = LayoutNode.leaf(Element.EMPTY, 0, 0);

    public ElementLayout(TextMeasurer measurer) {
        this(measurer, 0);
    }

    /**
     * @param maxCardLines most lines a HUD card ({@link BoxStyle#HUD_PANEL} around a column)
     *     shows before the rest fold into one "+n more" line (design-language.md 9.11); 0 shows
     *     every line, as the HUD editor does
     */
    public ElementLayout(TextMeasurer measurer, int maxCardLines) {
        this(measurer, maxCardLines, true);
    }

    /**
     * @param foldHint true to end a folded card with "+n more"; false to drop the extra lines
     *     without a word, as the density-first HUD does (the details key shows them)
     */
    public ElementLayout(TextMeasurer measurer, int maxCardLines, boolean foldHint) {
        this(measurer, maxCardLines, foldHint, false, null);
    }

    /**
     * The same layout for a card with less room than it asks for: a name and its value that do not fit on one line
     * take two, and a longer text wraps at its words, so no name is lost to its value ({@link NarrowRows}).
     */
    public ElementLayout forNarrowPanels() {
        return new ElementLayout(measurer, maxCardLines, foldHint, true, null);
    }

    /** The same layout, which takes rows it knows from {@code memo}. A memo serves one layout only. */
    public ElementLayout remembering(LayoutMemo memo) {
        return new ElementLayout(measurer, maxCardLines, foldHint, narrow, memo);
    }

    /** This layout with every text in the game's font, whatever the player picked. */
    public ElementLayout inGameFont() {
        TextMeasurer plain = measurer;
        ElementLayout out = new ElementLayout(new TextMeasurer() {
            @Override
            public float width(String text, TextStyle style) {
                return plain.width(text, style.inGameFont());
            }

            @Override
            public float lineHeight() {
                return plain.lineHeight();
            }

            @Override
            public float baseline(TextStyle style) {
                return plain.baseline(style.inGameFont());
            }
        }, maxCardLines, foldHint, narrow, null);
        out.gameFont = true;
        return out;
    }

    private ElementLayout(TextMeasurer measurer, int maxCardLines, boolean foldHint, boolean narrow, LayoutMemo memo) {
        this.memo = memo;
        this.narrow = narrow;
        this.measurer = measurer;
        this.maxCardLines = maxCardLines;
        this.foldHint = foldHint;
    }

    /**
     * A HUD card's column with its lines past {@code max} folded. With the hint: the first
     * {@code max - 1} lines, then "+n more" in the label colour. Without it: the first {@code max}
     * lines and nothing else. Either way a {@code danger} line is kept first, then a {@code warning} one, ahead of the quiet ones (a
     * warning always shows, design-language.md 9.11), the kept lines keep their order, and meters
     * stay with their line (the card's closing meter always stays). Anything else is returned as it is.
     */
    static Element.Box fold(Element.Box box, int max, boolean hint) {
        if (max <= 0 || !BoxStyle.HUD_PANEL.equals(box.style()) || !(box.child() instanceof Element.Flow flow)
                || flow.horizontal()) {
            return box;
        }
        List<Element> children = flow.children();
        int lines = 0;
        for (Element e : children) {
            if (isLine(e)) {
                lines++;
            }
        }
        if (lines <= max) {
            return box;
        }
        int room = hint ? max - 1 : max;
        boolean[] keep = new boolean[children.size()];
        int kept = 0;
        for (int pass = 0; pass < 3 && kept < room; pass++) {
            for (int i = 0; i < children.size() && kept < room; i++) {
                Element e = children.get(i);
                if (!keep[i] && isLine(e) && (pass == 2 || shows(e, pass == 0 ? ThemeTokens.DANGER : ThemeTokens.WARNING))) {
                    keep[i] = true;
                    kept++;
                }
            }
        }
        List<Element> out = new ArrayList<>(room + 2);
        boolean lastLineKept = false;
        for (int i = 0; i < children.size(); i++) {
            Element e = children.get(i);
            if (isLine(e)) {
                lastLineKept = keep[i];
                if (keep[i]) {
                    out.add(e);
                }
            } else if (e instanceof Element.Columns) {
                int named = 0;
                for (int j = i + 1; j < children.size(); j++) {
                    if (keep[j]) named += columns(children.get(j));
                }
                if (named > 1) {
                    out.add(e); // names over a single row take more room than they explain
                }
            } else if (lastLineKept || i == children.size() - 1) {
                out.add(e); // a meter stays with its line; the card's closing meter always stays
            }
        }
        if (hint) {
            out.add(Ui.hint("+" + (lines - kept) + " more"));
        }
        return new Element.Box(new Element.Flow(false, out, flow.gap(), flow.cross()), box.style());
    }

    /** How many rows of columns a line of a card is, or a group of them has. */
    private static int columns(Element line) {
        if (line instanceof Element.Columns row) return row.names() ? 0 : 1;
        int rows = 0;
        if (line instanceof Element.Flow group && !group.horizontal()) {
            for (Element child : group.children()) rows += columns(child);
        }
        return rows;
    }

    /** {@code card} with only the lines this layout shows, for a caller that rearranges them. */
    public Element.Box folded(Element.Box card) {
        return fold(card, maxCardLines, foldHint);
    }

    /**
     * True when the element shows a {@code warning} value anywhere inside it: such a card stays up. A
     * {@code danger} value does not hold a card, since a loss in a profit list is red for hours.
     */
    public static boolean warns(Element e) {
        return shows(e, ThemeTokens.WARNING);
    }

    private static boolean shows(Element e, ColorRef color) {
        return switch (e) {
            case Element.Text t -> {
                for (int i = 0; i < t.spans().size(); i++) {
                    if (color.equals(t.spans().get(i).color())) {
                        yield true;
                    }
                }
                yield false;
            }
            case Element.Box b -> shows(b.child(), color);
            case Element.Flex f -> shows(f.child(), color);
            case Element.Flow f -> anyShows(f.children(), color);
            case Element.Stack s -> anyShows(s.children(), color);
            case Element.Columns row -> shows(row.label(), color) || anyShows(row.cells(), color);
            default -> false;
        };
    }

    private static boolean anyShows(List<? extends Element> children, ColorRef color) {
        for (int i = 0; i < children.size(); i++) {
            if (shows(children.get(i), color)) {
                return true;
            }
        }
        return false;
    }

    /** A line of a card: anything but a meter (bare or in its spacing box), a spacer or the names of columns. */
    public static boolean isLine(Element e) {
        if (e instanceof Element.Columns row && row.names()) {
            return false;
        }
        if (e instanceof Element.Bar || e instanceof Element.Spacer || e instanceof Element.Empty) {
            return false;
        }
        return !(e instanceof Element.Box b && b.style().background() == null && b.child() instanceof Element.Bar);
    }

    /** How wide a line of text is. */
    public float width(Element.Text text) {
        return NarrowRows.width(measurer, text);
    }

    public LayoutNode layout(Element element, Constraints c) {
        if (narrow && (element instanceof Element.Ring r && r.size() > c.maxWidth()
                || element instanceof Element.ItemIcon i && i.size() > c.maxWidth())) return OMIT;
        return switch (element) {
            case Element.Empty e -> LayoutNode.leaf(e, c.minWidth(), c.minHeight());
            case Element.Text t -> {
                float w = NarrowRows.width(measurer, t);
                if (narrow && w > c.maxWidth() + NarrowRows.SLACK) {
                    LayoutNode wrapped = NarrowRows.wrap(measurer, t, c, false);
                    if (wrapped != null) yield wrapped;
                }
                yield LayoutNode.leaf(t, c.clampWidth(w), c.clampHeight(measurer.lineHeight(TextStyle.of(t.scale(), false))));
            }
            case Element.Spacer s -> LayoutNode.leaf(s, c.clampWidth(s.width()), c.clampHeight(s.height()));
            case Element.ItemIcon i -> LayoutNode.leaf(i, c.clampWidth(i.size()), c.clampHeight(i.size()));
            case Element.WornSet s -> LayoutNode.leaf(s, c.clampWidth(s.width()), c.clampHeight(s.height()));
            case Element.Pixels p -> LayoutNode.leaf(p, c.clampWidth(p.width()), c.clampHeight(p.height()));
            case Element.Reveal r -> LayoutNode.leaf(r, Element.Reveal.WIDTH, Element.Reveal.HEIGHT);
            case Element.Ring r -> LayoutNode.leaf(r, c.clampWidth(r.size()), c.clampHeight(r.size()));
            case Element.Bar b -> {
                float w = b.width() > 0 ? b.width() : Float.isFinite(c.maxWidth()) ? c.maxWidth() : 0;
                yield LayoutNode.leaf(b, c.clampWidth(w), c.clampHeight(b.height()));
            }
            case Element.Flex f -> wrap(f, layout(f.child(), c));
            case Element.Box b -> box(b, c);
            case Element.Flow f -> memo != null && f.horizontal() ? row(f, c) : flow(f, c);
            case Element.Stack s -> stack(s, c);
            case Element.Columns row -> ColumnRows.layout(this, measurer, row, ColumnRows.Grid.of(measurer, this, List.of(row)), c);
        };
    }

    private LayoutNode wrap(Element element, LayoutNode child) {
        return new LayoutNode(element, child.width(), child.height(), List.of(child), LayoutNode.ORIGIN, LayoutNode.ORIGIN);
    }

    private LayoutNode box(Element.Box original, Constraints c) {
        Element.Box box = fold(original, maxCardLines, foldHint);
        BoxStyle s = box.style();
        float border = s.border() != null ? s.borderWidth() : 0;
        float padX = s.padding().horizontal() + 2 * border;
        float padY = s.padding().vertical() + 2 * border;
        Constraints inner = c.deflate(padX, padY);
        if (narrow && padX > c.maxWidth()) return OMIT;
        LayoutNode child = layout(box.child(), inner);
        if (child == OMIT) return OMIT;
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

    private LayoutNode row(Element.Flow row, Constraints c) {
        LayoutNode known = memo.get(row, c);
        if (known == null) {
            known = flow(row, c);
            memo.put(row, c, known);
        }
        return known;
    }

    /**
     * A child's share of the leftover space, 0 for one that takes its own size. A row inside a row stretches to all
     * it is given, so before other children it waits for them; else it would push them out of the card.
     */
    private static float weight(Element.Flow flow, int i, float maxMain) {
        Element kid = flow.children().get(i);
        if (kid instanceof Element.Flex flex) return flex.weight();
        if (!flow.horizontal() || i == flow.children().size() - 1 || !Float.isFinite(maxMain)
                || !(kid instanceof Element.Flow inner) || !inner.horizontal()) return 0;
        for (Element part : inner.children()) {
            if (part instanceof Element.Flex) return 1;
        }
        return 0;
    }

    /** A row of small buttons that does not fit goes on below, under the first button; null for any other row. */
    private LayoutNode buttonLines(Element.Flow flow, Constraints c) {
        List<Element> kids = flow.children();
        boolean buttons = false;
        for (Element kid : kids) {
            if (kid instanceof Element.Box box && box.child() instanceof Element.Stack) buttons = true;
            else if (!(kid instanceof Element.ItemIcon || kid instanceof Element.Spacer)) return null;
        }
        if (!buttons) return null;
        var widths = new float[kids.size()];
        float all = flow.gap() * (kids.size() - 1);
        for (int i = 0; i < widths.length; i++) all += widths[i] = layout(kids.get(i), Constraints.UNBOUNDED).width();
        float max = c.maxWidth() + NarrowRows.SLACK;
        if (all <= max) return null;
        // What leads the row, an icon or the room for one, is kept free on the lines below.
        boolean lead = !(kids.getFirst() instanceof Element.Box);
        float indent = lead ? widths[0] + flow.gap() : 0;
        for (int i = lead ? 1 : 0; i < widths.length; i++) {
            if (indent + widths[i] > max) return null;
        }
        List<Element> lines = new ArrayList<>();
        List<Element> line = new ArrayList<>();
        float used = 0;
        for (int i = 0; i < widths.length; i++) {
            if (!line.isEmpty() && used + widths[i] > max) {
                lines.add(new Element.Flow(true, line, flow.gap(), flow.cross()));
                line = new ArrayList<>();
                used = indent;
                if (lead) line.add(new Element.Spacer(widths[0], 0));
            }
            line.add(kids.get(i));
            used += widths[i] + flow.gap();
        }
        // Added up in another order it may fit after all: the same row again would never end.
        if (lines.isEmpty()) return null;
        lines.add(new Element.Flow(true, line, flow.gap(), flow.cross()));
        return flow(new Element.Flow(false, lines, flow.gap(), Align.START), c);
    }

    private LayoutNode flow(Element.Flow flow, Constraints c) {
        return flow(flow, c, flow.horizontal() ? null : ColumnRows.Grid.of(measurer, this, flow.children()));
    }

    /** A child of a flow. Rows of columns and the groups they stand in share the widths of the whole card. */
    private LayoutNode child(Element kid, Constraints c, ColumnRows.Grid grid) {
        if (grid != null) {
            if (kid instanceof Element.Columns row) return ColumnRows.layout(this, measurer, row, grid, c);
            if (kid instanceof Element.Flow inner && !inner.horizontal()) return flow(inner, c, grid);
        }
        return layout(kid, c);
    }

    private LayoutNode flow(Element.Flow flow, Constraints c, ColumnRows.Grid grid) {
        boolean h = flow.horizontal();
        List<Element> kids = flow.children();
        int n = kids.size();
        float maxMain = h ? c.maxWidth() : c.maxHeight();
        float maxCross = h ? c.maxHeight() : c.maxWidth();
        float gaps = n > 1 ? flow.gap() * (n - 1) : 0;
        LayoutNode[] nodes = new LayoutNode[n];
        float used = gaps;
        float weights = 0;
        // A plot or icon grid loses its meaning if the last cells disappear.
        if (narrow && h && Float.isFinite(maxMain)) {
            boolean icons = n > 1 && kids.stream().allMatch(k -> k instanceof Element.ItemIcon
                    || k instanceof Element.Stack || k instanceof Element.Spacer);
            if (gaps > maxMain || icons && flow(flow, Constraints.UNBOUNDED).width() > maxMain) return OMIT;
            LayoutNode lines = buttonLines(flow, c);
            if (lines != null) return lines;
            LayoutNode two = NarrowRows.twoLines(this, measurer, flow, c);
            if (two != null) return two;
        }

        int omitted = 0;
        // With too little room a badge waits for the texts beside it: a number counts more. Not for a row or a
        // column, which takes all it is given and wraps its own words.
        boolean badgesLast = narrow && h && Float.isFinite(maxMain) && n > 1 && Ui.isChip(kids.getFirst())
                && kids.stream().skip(1).noneMatch(k -> k instanceof Element.Flow
                        || k instanceof Element.Flex f && f.child() instanceof Element.Flow);
        Constraints room = null;
        for (int step = 0; step < n; step++) {
            int i = badgesLast ? (step + 1) % n : step;
            float weight = weight(flow, i, maxMain);
            if (weight > 0) {
                weights += weight;
                continue;
            }
            float left = Math.max(0, maxMain - used);
            // Without a limit the room is the same for every child.
            if (room == null || (h ? room.maxWidth() : room.maxHeight()) != left) {
                room = h ? Constraints.loose(left, maxCross) : Constraints.loose(maxCross, left);
            }
            nodes[i] = child(kids.get(i), room, grid);
            if (nodes[i] == OMIT) {
                // A badge without room goes alone; the words beside it stay.
                if (h && !(n > 1 && Ui.isChip(kids.get(i)))) return OMIT;
                omitted++;
                used = Math.max(0, used - flow.gap());
                continue;
            }
            used += h ? nodes[i].width() : nodes[i].height();
        }
        if (narrow && n > 0 && omitted == n && flow.cross() == Align.STRETCH) return OMIT;
        // Flexible children share the rest, or take their natural size when the axis is unbounded.
        float free = Float.isFinite(maxMain) ? Math.max(0, maxMain - used) : 0;
        for (int i = 0; i < n; i++) {
            Element flex = kids.get(i);
            float weight = weight(flow, i, maxMain);
            if (weight > 0) {
                if (Float.isFinite(maxMain)) {
                    float share = free * weight / weights;
                    nodes[i] = layout(flex, h ? new Constraints(share, share, 0, maxCross)
                            : new Constraints(0, maxCross, share, share));
                } else {
                    nodes[i] = layout(flex, h ? Constraints.loose(Float.POSITIVE_INFINITY, maxCross)
                            : Constraints.loose(maxCross, Float.POSITIVE_INFINITY));
                }
                used += h ? nodes[i].width() : nodes[i].height();
            }
        }
        if (h && weights > 0 && !Float.isFinite(maxMain) && used < c.minWidth()) {
            // Asked to be at least this wide, with no limit: the flexible children take the rest.
            return flow(flow, new Constraints(c.minWidth(), c.minWidth(), c.minHeight(), c.maxHeight()), grid);
        }
        float cross = 0;
        for (LayoutNode node : nodes) {
            cross = Math.max(cross, h ? node.height() : node.width());
        }
        cross = h ? c.clampHeight(cross) : c.clampWidth(cross);
        if (flow.cross() == Align.STRETCH) {
            for (int i = 0; i < n; i++) {
                if (nodes[i] == OMIT || !h && Ui.isChip(kids.get(i))) {
                    continue; // a badge is as wide as its words
                }
                if (simple(kids.get(i)) && (h ? nodes[i].height() : nodes[i].width()) == cross) {
                    continue; // it has that size already: a line of text is measured once
                }
                float main = h ? nodes[i].width() : nodes[i].height();
                if (nodes[i].children().isEmpty() && (h ? nodes[i].height() : nodes[i].width()) == cross
                        && !(kids.get(i) instanceof Element.Flow || kids.get(i) instanceof Element.Stack)) {
                    continue; // a text or an icon that already fits
                }
                nodes[i] = child(kids.get(i), h ? Constraints.tight(main, cross) : Constraints.tight(cross, main), grid);
            }
        }
        float[] xs = new float[n];
        float[] ys = new float[n];
        float pos = 0;
        for (int i = 0; i < n; i++) {
            if (nodes[i] == OMIT) continue;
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

    /** Its layout is its size alone, whatever the constraints were. */
    private static boolean simple(Element e) {
        return e instanceof Element.Text || e instanceof Element.Spacer || e instanceof Element.Bar;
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
        if (stack.alignment() == Anchor.TOP_LEFT && !nodes.isEmpty() && nodes.getFirst().width() < w
                && w == c.minWidth()) {
            // Made wider than its content (a card lined up with its stack): the lowest layer is the
            // ground the others stand on, so it reaches the edge.
            nodes.set(0, layout(stack.children().getFirst(), new Constraints(w, w, 0, c.maxHeight())));
        }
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

    /**
     * Records the tree without the root box's own fill and edge, its children drawn as on a
     * surface when {@code onSurface}: a HUD card that shares one panel with the cards stacked on
     * it (round 3, joined stacks). Anything but a box is recorded as {@link #paint} does.
     */
    public void paintContent(LayoutNode node, float x, float y, Theme theme, DrawList out, boolean onSurface) {
        if (!(node.element() instanceof Element.Box)) {
            paint(node, x, y, theme, out, onSurface);
            return;
        }
        List<LayoutNode> children = node.children();
        for (int i = 0; i < children.size(); i++) {
            paint(children.get(i), x + node.childX()[i], y + node.childY()[i], theme, out, onSurface);
        }
    }

    /** A box's corner radius in pixels: its own, or the theme's when it asks for a theme radius. */
    public static float radius(BoxStyle style, Theme theme) {
        return Surfaces.round(theme, styledRadius(style, theme));
    }

    private static float styledRadius(BoxStyle style, Theme theme) {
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
            return Surfaces.hudRadius(theme);
        }
        return theme.number(ThemeTokens.RADIUS, 0);
    }

    private void paint(LayoutNode node, float x, float y, Theme theme, DrawList out, boolean onSurface) {
        boolean surface = onSurface;
        switch (node.element()) {
            case Element.Text t when !node.children().isEmpty() -> {
                // Wrapped: its lines are its children.
            }
            case Element.Text t -> {
                float cx = x;
                int base = theme.color(t.color());
                TextShadow shadow = t.shadow() == TextShadow.SHADOW && onSurface
                        && theme.number(ThemeTokens.SURFACE_TEXT_SHADOW, 1) == 0 ? TextShadow.NONE : t.shadow();
                for (Span span : narrow ? fitted(t, node.width()) : t.spans()) {
                    int color = span.color() != null ? theme.color(span.color()) : base;
                    TextStyle style = TextStyle.of(t.scale(), span.bold());
                    out.text(span.text(), cx, y, gameFont ? style.inGameFont() : style, color, shadow);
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
                // Square since round 8 (a theme that rounds gets round ends); the track is a small well, with a shade
                // half a pixel deep along its top (one device pixel at GUI scale 2).
                float r = theme.number(ThemeTokens.RADIUS_SMALL, 0) > 0 ? node.height() / 2 : 0;
                if (b.progress() >= 1 && b.fill().equals(b.track()) && !ThemeTokens.ACCENT.equals(b.fill())) {
                    // A plain square of a map, not a meter: one fill without the well's shade, which would
                    // stripe a picture, as strong as the two fills of a full meter.
                    int color = theme.color(b.fill()), clear = 255 - (color >>> 24);
                    out.fillRect(x, y, node.width(), node.height(), 0, Colors.withAlpha(color, 255 - clear * clear / 255));
                    return;
                }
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
                    out.gauge();
                    if (ThemeTokens.ACCENT.equals(b.fill())) {
                        Surfaces.signatureFill(out, theme, x, y, filled, node.height(), fr);
                    } else {
                        out.fillRect(x, y, filled, node.height(), fr, theme.color(b.fill()));
                    }
                }
            }
            case Element.Pixels p -> {
                for (int i = 0; i < p.runs().size(); i++) {
                    var run = p.runs().get(i);
                    out.fillRect(x + run.x(), y + run.y(), run.width(), run.height(), 0, theme.color(run.color()));
                }
            }
            case Element.Ring r -> ring(out, x, y, r, theme.color(r.fill()), theme.color(r.track()));
            case Element.ItemIcon i when i.lands() -> out.landing(i.landingItem(), x, y, node.width(), i.landingColor());
            case Element.ItemIcon i -> out.item(i.itemId(), x, y, node.width(), i.opacity());
            case Element.Reveal r -> out.reveal(RevealPlan.of(r, theme, measurer, gameFont), x, y);
            case Element.WornSet s -> out.worn(s.pieces(), x, y, node.width(), node.height());
            default -> {
            }
        }
        List<LayoutNode> children = node.children();
        for (int i = 0; i < children.size(); i++) {
            paint(children.get(i), x + node.childX()[i], y + node.childY()[i], theme, out, surface);
        }
    }

    // Shorten only the painted spans. Part providers still see the original element by identity.
    private List<Span> fitted(Element.Text text, float width) {
        float total = 0;
        for (Span span : text.spans()) {
            total += measurer.width(span.text(), TextStyle.of(text.scale(), span.bold()));
        }
        if (total <= width + NarrowRows.SLACK) return text.spans();
        List<Span> result = new ArrayList<>();
        for (Span span : text.spans()) {
            TextStyle style = TextStyle.of(text.scale(), span.bold());
            String run = span.text();
            float full = measurer.width(run, style);
            if (full + measurer.width("…", style) <= width) {
                result.add(span);
                width -= full;
                continue;
            }
            int low = 0;
            int high = run.codePointCount(0, run.length());
            while (low < high) {
                int mid = (low + high + 1) / 2;
                String prefix = run.substring(0, run.offsetByCodePoints(0, mid));
                if (measurer.width(prefix + "…", style) <= width) low = mid;
                else high = mid - 1;
            }
            String shortened = run.substring(0, run.offsetByCodePoints(0, low)) + "…";
            if (measurer.width(shortened, style) <= width) {
                result.add(new Span(shortened, span.color(), span.bold()));
            } else if (!result.isEmpty()) {
                Span last = result.removeLast();
                result.add(new Span(last.text() + "…", last.color(), last.bold()));
            }
            break;
        }
        return result;
    }

    /** How thick a ring is, in GUI pixels. */
    private static final float RING = 3;

    /** A ring of whole-pixel cells, each row's equal neighbours drawn as one run. */
    private static void ring(DrawList out, float x, float y, Element.Ring ring, int fill, int track) {
        int cells = Math.round(ring.size());
        float middle = cells / 2f;
        for (int row = 0; row < cells; row++) {
            int from = 0;
            int color = 0;
            for (int column = 0; column <= cells; column++) {
                int here = column == cells ? 0 : ringCell(column + 0.5f - middle, row + 0.5f - middle, middle,
                        ring.progress(), fill, track);
                if (here != color) {
                    if (color != 0) {
                        out.fillRect(x + from, y + row, column - from, 1, 0, color);
                    }
                    from = column;
                    color = here;
                }
            }
        }
    }

    private static int ringCell(float dx, float dy, float radius, float progress, int fill, int track) {
        double far = Math.hypot(dx, dy);
        if (far > radius || far < radius - RING) {
            return 0;
        }
        double turn = Math.atan2(dx, -dy) / (2 * Math.PI);
        return (turn < 0 ? turn + 1 : turn) < progress ? fill : track;
    }
}
