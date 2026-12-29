package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

/**
 * How a row fits into less width than it asks for. The name always wins: a name and a value that do not fit side by
 * side stand under each other, the value at the right edge, and a text too long for a whole line wraps at its words.
 * Only a single word wider than the card, or a fifth line, is cut with an ellipsis.
 */
final class NarrowRows {
    /** Widths are sums of fractions, so a text measured twice may differ in the last digits. */
    static final float SLACK = 0.01f;
    private static final int MAX_LINES = 4;
    /** Less than this holds no word: such a text is cut, not wrapped. */
    private static final float MIN_WRAP = 40;
    /** A name and its value may come this close before the value moves down. */
    private static final float MIN_GAP = 4;

    private NarrowRows() {
    }

    static float width(TextMeasurer measurer, Element.Text text) {
        float w = 0;
        for (Span span : text.spans()) {
            w += measurer.width(span.text(), style(text, span.bold()));
        }
        return w;
    }

    /** The style of a run. The number of a stack is written in the game's own letters in every look. */
    static TextStyle style(Element.Text text, boolean bold) {
        TextStyle style = TextStyle.of(text.scale(), bold);
        return text.shadow() == TextShadow.QUIET ? style.inGameFont() : style;
    }

    private static float width(TextMeasurer measurer, List<Span> spans, float scale) {
        float w = 0;
        for (Span span : spans) {
            w += measurer.width(span.text(), TextStyle.of(scale, span.bold()));
        }
        return w;
    }

    /** The text on a few lines, each a child of its node, or null when it stays on one. */
    static LayoutNode wrap(TextMeasurer measurer, Element.Text text, Constraints c, boolean right) {
        float max = c.maxWidth();
        if (max < MIN_WRAP) return null;
        List<List<Span>> lines = lines(measurer, text, max);
        int n = lines.size();
        if (n < 2) return null;
        List<LayoutNode> nodes = new ArrayList<>(n);
        float[] xs = new float[n];
        float[] ys = new float[n];
        float height = measurer.lineHeight(TextStyle.of(text.scale(), false));
        float widest = 0;
        for (int i = 0; i < n; i++) {
            float w = Math.min(max, width(measurer, lines.get(i), text.scale()));
            nodes.add(LayoutNode.leaf(new Element.Text(lines.get(i), text.color(), text.shadow(), text.scale()), w, height));
            xs[i] = right ? max - w : 0;
            ys[i] = i * height;
            widest = Math.max(widest, w);
        }
        return new LayoutNode(text, right ? max : c.clampWidth(widest), c.clampHeight(n * height), nodes, xs, ys);
    }

    private static List<List<Span>> lines(TextMeasurer measurer, Element.Text text, float max) {
        List<List<Span>> lines = new ArrayList<>();
        List<Span> line = new ArrayList<>();
        float used = 0;
        for (Span span : text.spans()) {
            TextStyle style = TextStyle.of(text.scale(), span.bold());
            String run = span.text();
            for (int from = 0; from < run.length();) {
                int to = run.indexOf(' ', from);
                // A word brings the space before it, so a line never ends in one that counts.
                if (to == from) to = run.indexOf(' ', from + 1);
                if (to < 0) to = run.length();
                String word = run.substring(from, to);
                float w = measurer.width(word, style);
                if (used + w > max + SLACK && !line.isEmpty()
                        && (word.startsWith(" ") || line.getLast().text().endsWith(" ")) && lines.size() < MAX_LINES - 1) {
                    lines.add(ended(line));
                    line = new ArrayList<>();
                    word = word.stripLeading();
                    if (word.equals("\u00b7")) word = "";
                    used = 0;
                }
                if (line.isEmpty()) {
                    word = word.stripLeading();
                    w = measurer.width(word, style);
                }
                if (!word.isEmpty()) {
                    add(line, word, span);
                    used += w;
                }
                from = to;
            }
        }
        if (!line.isEmpty()) lines.add(line);
        return lines;
    }

    /** A dot between two facts is not needed where the line breaks. */
    private static List<Span> ended(List<Span> line) {
        Span last = line.getLast();
        String text = last.text().stripTrailing();
        if (text.endsWith(" \u00b7")) text = text.substring(0, text.length() - 2);
        if (text.isEmpty() && line.size() > 1) line.removeLast();
        else if (!text.equals(last.text())) line.set(line.size() - 1, new Span(text, last.color(), last.bold()));
        return line;
    }

    private static void add(List<Span> line, String word, Span like) {
        if (!line.isEmpty()) {
            Span last = line.getLast();
            if (last.bold() == like.bold() && java.util.Objects.equals(last.color(), like.color())) {
                line.set(line.size() - 1, new Span(last.text() + word, last.color(), last.bold()));
                return;
            }
        }
        line.add(new Span(word, like.color(), like.bold()));
    }

    /** Children {@code from} to {@code to} of a row beside each other. */
    private record Group(List<LayoutNode> nodes, float width, float height) {
        /** Whether no word is cut. */
        boolean whole(TextMeasurer measurer) {
            for (LayoutNode node : nodes) {
                for (LayoutNode line : node.children().isEmpty() ? List.of(node) : node.children()) {
                    if (line.element() instanceof Element.Text text
                            && NarrowRows.width(measurer, text) > line.width() + SLACK) return false;
                }
            }
            return true;
        }

        void place(float x, float y, float gap, float[] xs, float[] ys, int at) {
            for (int i = 0; i < nodes.size(); i++) {
                xs[at + i] = x;
                ys[at + i] = y + (height - nodes.get(i).height()) / 2;
                x += nodes.get(i).width() + gap;
            }
        }
    }

    /** The name and the value of a row that is too wide for one line, or null when it fits or is no such row. */
    static LayoutNode twoLines(ElementLayout layout, TextMeasurer measurer, Element.Flow row, Constraints c) {
        List<Element> kids = row.children();
        int n = kids.size();
        int at = -1;
        int from = 0;
        for (int i = 0; i < n; i++) {
            if (kids.get(i) instanceof Element.Flex flex) {
                boolean space = flex.child() instanceof Element.Spacer;
                if (at >= 0 || !space && !(flex.child() instanceof Element.Text)) return null;
                at = i;
                // A name that takes the rest of the row, after pictures: it moves down with what follows it.
                from = space ? i + 1 : i;
            }
        }
        if (at < 1 || from > n - 1) return null;
        float max = c.maxWidth();
        float gap = row.gap();
        Group name = group(layout, measurer, kids.subList(0, at), gap, Float.POSITIVE_INFINITY, false);
        Group value = group(layout, measurer, kids.subList(from, n), gap, Float.POSITIVE_INFINITY, false);
        float between = Math.max(MIN_GAP, 2 * gap);
        if (name.width + between + value.width <= max + SLACK) return null;
        boolean beside = false;
        if (name.width > max + SLACK) {
            float room = max - between - value.width;
            // The name needs a second line anyway: a short value stands at its end, unless it takes a third.
            Group full = group(layout, measurer, kids.subList(0, at), gap, max, false);
            if (room >= max / 2) {
                name = group(layout, measurer, kids.subList(0, at), gap, room, false);
                beside = name.height <= full.height && name.whole(measurer);
            }
            if (!beside) name = full;
        }
        if (value.width > max + SLACK) {
            value = group(layout, measurer, kids.subList(from, n), gap, max, true);
        }
        // A value that goes on under the line before has no name: it leaves no empty line.
        boolean unnamed = name.width <= SLACK;
        float height = beside || unnamed ? Math.max(name.height, value.height) : name.height + value.height;
        List<LayoutNode> nodes = new ArrayList<>(n);
        nodes.addAll(name.nodes);
        if (from > at) nodes.add(LayoutNode.leaf(kids.get(at), 0, 0));
        nodes.addAll(value.nodes);
        float[] xs = new float[n];
        float[] ys = new float[n];
        name.place(0, 0, gap, xs, ys, 0);
        value.place(max - value.width, height - value.height, gap, xs, ys, from);
        return new LayoutNode(row, max, c.clampHeight(height), nodes, xs, ys);
    }

    private static Group group(ElementLayout layout, TextMeasurer measurer, List<Element> kids, float gap, float max,
                               boolean right) {
        LayoutNode[] nodes = new LayoutNode[kids.size()];
        float used = gap * (kids.size() - 1);
        // Icons and badges first: the words share what they leave. Before a value a badge waits: the number counts more.
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < nodes.length; i++) {
                int turn = kids.get(i) instanceof Element.Text ? 1
                        : kids.get(i) instanceof Element.Flex || right && Ui.isChip(kids.get(i)) ? 2 : 0;
                if (turn != pass) continue;
                Constraints left = Constraints.loose(Math.max(0, max - used), Float.POSITIVE_INFINITY);
                LayoutNode node = null;
                if (right && kids.get(i) instanceof Element.Text text && width(measurer, text) > left.maxWidth() + SLACK) {
                    node = wrap(measurer, text, left, true);
                }
                nodes[i] = node != null ? node : layout.layout(kids.get(i), left);
                used += nodes[i].width();
            }
        }
        float height = 0;
        for (LayoutNode node : nodes) height = Math.max(height, node.height());
        return new Group(List.of(nodes), used, height);
    }
}
