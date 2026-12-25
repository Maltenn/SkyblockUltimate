package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Makes a column of cards as tall as the room it has: the tallest cards give up rows first, and end with how many are
 * missing. The first row (a card's title) always stays, and a warning is kept ahead of a quiet row
 * (design-language.md 9.11). A card moved down with the wheel shows the rows from there on instead.
 */
final class PanelFold {
    /** A folded card: its place among all cards of the column, and how far its rows can move. */
    record Folded(int card, Element element, int furthest) {
    }

    record Result(List<Element> panels, List<Folded> folded) {
    }

    /** One card, measured. Rows are lines with the meters below them. */
    private static final class Card {
        private final Element.Box box;
        private final Element.Flow flow;
        private final float width;
        private final float height;
        private final List<List<Element>> rows = new ArrayList<>();
        private final List<Float> heights = new ArrayList<>();
        private float content;
        private float room = Float.POSITIVE_INFINITY;

        private Card(Element.Box box, Element.Flow flow, LayoutNode node) {
            this.box = box;
            this.flow = flow;
            this.width = node.width();
            this.height = node.height();
            List<LayoutNode> kids = node.children().getFirst().children();
            for (int i = 0; i < kids.size(); i++) {
                Element element = flow.children().get(i);
                float h = kids.get(i).height() + flow.gap();
                if (rows.isEmpty() || ElementLayout.isLine(element)) {
                    rows.add(new ArrayList<>());
                    heights.add(0f);
                }
                rows.getLast().add(element);
                heights.set(heights.size() - 1, heights.getLast() + h);
                content += h;
            }
        }

        /** Title, one row and the hint: less says nothing. */
        private float least(float hint) {
            return height - content + heights.getFirst() + (rows.size() > 1 ? heights.get(1) : 0) + hint + flow.gap();
        }
    }

    private PanelFold() {
    }

    /**
     * @param column the laid-out column of {@code panels}
     * @param hint the height of the line that says how many rows are missing
     * @param moved how many rows a card was moved, by its number
     * @param wheel whether the wheel moves the rows, which the hint then says
     */
    static Result fold(List<Element> panels, LayoutNode column, float gap, float max, float hint, IntUnaryOperator moved,
                       boolean wheel) {
        List<Card> cards = new ArrayList<>();
        for (int i = 0; i < panels.size(); i++) {
            find(panels.get(i), column.children().get(i), cards);
        }
        float over = column.height() - max;
        // The tallest cards come down to one common height until the column fits.
        float low = 0;
        float high = 0;
        for (Card card : cards) high = Math.max(high, card.height);
        for (int step = 0; step < 24; step++) {
            float cap = (low + high) / 2;
            float saved = 0;
            for (Card card : cards) saved += Math.max(0, card.height - Math.max(cap, card.least(hint)));
            if (saved >= over) low = cap;
            else high = cap;
        }
        float saved = 0;
        for (Card card : cards) {
            float height = Math.max(low, card.least(hint));
            if (height < card.height) {
                card.room = height;
                saved += card.height - height;
            }
        }
        List<Folded> folded = new ArrayList<>();
        List<Element> out = new ArrayList<>();
        int[] number = {0};
        for (Element panel : panels) out.add(replace(panel, cards, number, hint, moved, wheel, folded));
        // Not even that fits: the last panels wait, the first stays.
        for (int i = panels.size() - 1; i > 0 && saved < over; i--) {
            LayoutNode node = column.children().get(i);
            float gone = node.height() + gap;
            List<Card> inside = new ArrayList<>();
            find(panels.get(i), node, inside);
            for (Card card : inside) gone -= Math.max(0, card.height - Math.max(low, card.least(hint)));
            saved += gone;
            out.set(i, Element.EMPTY);
        }
        return new Result(out, folded);
    }

    private static boolean isCard(Element element) {
        return element instanceof Element.Box box && box.style().background() != null
                && box.child() instanceof Element.Flow flow && !flow.horizontal() && flow.children().size() > 2;
    }

    private static void find(Element element, LayoutNode node, List<Card> cards) {
        if (node.children().isEmpty()) return;
        if (isCard(element)) {
            Element.Box box = (Element.Box) element;
            cards.add(new Card(box, (Element.Flow) box.child(), node));
        } else if (element instanceof Element.Flow flow && !flow.horizontal()) {
            for (int i = 0; i < flow.children().size(); i++) find(flow.children().get(i), node.children().get(i), cards);
        }
    }

    private static Element replace(Element element, List<Card> cards, int[] number, float hint, IntUnaryOperator moved,
                                   boolean wheel, List<Folded> folded) {
        if (number[0] < cards.size() && cards.get(number[0]).box == element) {
            int card = number[0]++;
            return cut(cards.get(card), card, hint, moved.applyAsInt(card), wheel, folded);
        }
        if (element instanceof Element.Flow flow && !flow.horizontal()) {
            List<Element> kids = new ArrayList<>(flow.children().size());
            for (Element kid : flow.children()) kids.add(replace(kid, cards, number, hint, moved, wheel, folded));
            return new Element.Flow(false, kids, flow.gap(), flow.cross());
        }
        return element;
    }

    private static Element cut(Card card, int number, float hint, int moved, boolean wheel, List<Folded> folded) {
        if (card.room >= card.height) return card.box;
        int n = card.rows.size();
        float room = card.room - (card.height - card.content) - card.heights.getFirst();
        // From here on every row fits without a hint.
        int furthest = n - 1;
        float used = 0;
        for (int i = n - 1; i > 0 && used + card.heights.get(i) <= room; i--) {
            used += card.heights.get(i);
            furthest = i - 1;
        }
        furthest = Math.min(furthest, n - 2); // one row always shows
        int from = Math.clamp(moved, 0, furthest);
        boolean[] keep = new boolean[n];
        keep[0] = true;
        int left = n - 1 - from;
        float free = from == furthest ? room : room - hint - card.flow.gap();
        for (int pass = from == 0 ? 0 : 1; pass < 2; pass++) {
            for (int i = 1 + from; i < n; i++) {
                if (keep[i]) continue;
                if (pass == 0 && card.rows.get(i).stream().noneMatch(ElementLayout::warns)) continue;
                boolean first = left == n - 1 - from;
                if (card.heights.get(i) > free && !(pass == 1 && first)) {
                    if (pass == 0) continue;
                    break;
                }
                keep[i] = true;
                free -= card.heights.get(i);
                left--;
            }
        }
        List<Element> rows = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (keep[i]) rows.addAll(card.rows.get(i));
        }
        if (left > 0) rows.add(Ui.hint("+" + left + " more" + (wheel ? " \u00b7 scroll" : "")));
        // As wide as with all its rows, so it does not change size while they move.
        BoxStyle style = card.box.style();
        style = new BoxStyle(style.background(), style.border(), style.borderWidth(), style.radius(), style.padding(),
                card.width, style.minHeight(), style.elevation());
        Element.Box box = new Element.Box(new Element.Flow(false, rows, card.flow.gap(), card.flow.cross()), style);
        folded.add(new Folded(number, box, furthest));
        return box;
    }
}
