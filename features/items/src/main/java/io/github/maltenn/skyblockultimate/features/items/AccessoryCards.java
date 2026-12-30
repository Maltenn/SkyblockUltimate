package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryAdvice.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class AccessoryCards {
    private AccessoryCards() {}

    /**
     * @param strip the switch between kinds, empty when there is only one kind
     * @param start first row to list
     * @param parts filled with what each row answers to under the pointer
     */
    record Listing(Filter filter, int start, Element strip, Map<Element, Object> parts) {}

    /** Under the pointer: the line that turns to the next rows, the enrichment count, and the button to the page. */
    enum Part { MORE, PLAIN, PAGE }

    static Element panel(AccessoryAdvice advice, AccessoryBook book, Optional<Plan> plan, int rows, boolean purse) {
        return panel(advice, book, plan, rows, purse, new Listing(Filter.ALL, 0, Element.EMPTY, new IdentityHashMap<>()));
    }

    static Element panel(AccessoryAdvice advice, AccessoryBook book, Optional<Plan> plan, int rows, boolean purse,
                         Listing listing) {
        if (advice.ranked.isEmpty() && advice.duplicates.isEmpty()) return Element.EMPTY;
        var body = new ArrayList<Element>();
        var ranked = advice.ranked(listing.filter());
        if (listing.strip() != Element.EMPTY) body.add(listing.strip());
        int end = Math.min(listing.start() + rows, ranked.size());
        for (int i = listing.start(); i < end; i++) {
            var c = ranked.get(i);
            if (advice.waits(c) && (i == listing.start() || !advice.waits(ranked.get(i - 1)))) body.add(Ui.hint("Needs a slot"));
            var row = Ui.itemRow(c.kind() == Kind.RECOMB ? RECOMBOBULATOR : c.target(), c.label(),
                    "+" + c.gain() + " AP" + (c.coins().isPresent() ? " · " + Format.shortNumber(c.rate()) + "/AP" : ""));
            body.add(row);
            listing.parts().put(row, c);
            if (advice.npc && !c.hint().isEmpty()) hint(body, c.hint());
        }
        if (ranked.size() > rows) {
            var more = Ui.hint((listing.start() + 1) + "–" + end + " of " + ranked.size() + " · more");
            body.add(more);
            listing.parts().put(more, Part.MORE);
        }
        plan.filter(p -> p.steps().size() > 1).ifPresent(p -> body.add(Ui.row(purse ? "With your purse" : "With your budget",
                "+" + p.mp() + " AP · " + Format.shortNumber(p.coins()))));
        if (!advice.duplicates.isEmpty()) {
            double sale = 0;
            for (var item : advice.duplicates) sale += item.coins().orElse(Double.NaN);
            body.add(Ui.row("Duplicates", advice.duplicates.size() + (sale > 0 ? " · worth " + Format.shortNumber(sale) : "")));
        }
        if (!advice.plain.isEmpty()) {
            var row = Ui.row("Not enriched", Integer.toString(advice.plain.size()));
            body.add(row);
            listing.parts().put(row, Part.PLAIN);
        }
        if (!book.complete()) {
            body.add(Ui.hint("Open pages " + unread(book) + " to see all"));
        }
        if (advice.npc) body.add(Ui.hint("No market on this profile"));
        var page = Ui.chip("What to get next", Tone.ACCENT);
        body.add(page);
        listing.parts().put(page, Part.PAGE);
        return Ui.card(plan.isPresent() ? Ui.header("Accessories", Ui.value("+" + plan.get().mp() + " AP"))
                : Ui.header("Accessories"), body);
    }

    /** The pages of the bag that nobody opened yet, {@code 2–4, 6}. */
    static String unread(AccessoryBook book) {
        var ranges = new StringJoiner(", ");
        for (int n = 1; n <= book.count; n++) {
            if (book.pages.containsKey(n)) continue;
            int start = n;
            while (n < book.count && !book.pages.containsKey(n + 1)) n++;
            ranges.add(start == n ? Integer.toString(n) : start + "–" + n);
        }
        return ranges.toString();
    }

    /** Which accessories take an enrichment and have none. */
    static Element plain(AccessoryAdvice advice) {
        var body = new ArrayList<Element>();
        for (String name : advice.plain.values()) {
            if (body.size() == 10 && advice.plain.size() > 11) {
                body.add(Ui.hint("+" + (advice.plain.size() - 10) + " more"));
                break;
            }
            body.add(Ui.line(name));
        }
        return Ui.card(Ui.header("Not enriched"), body);
    }

    // Ui.hint is a single line. Keep the original wording within a chest-side card.
    private static void hint(List<Element> body, String text) {
        while (text.length() > 34) {
            int split = text.lastIndexOf(' ', 34);
            if (split <= 0) break;
            body.add(Ui.hint(text.substring(0, split)));
            text = text.substring(split + 1);
        }
        body.add(Ui.hint(text));
    }

    static Element hover(List<Candidate> choices, Optional<Long> total) {
        if (choices == null) return Element.EMPTY;
        var body = new ArrayList<Element>();
        for (var c : choices) {
            if (c.gain() <= 0) continue;
            body.add(Ui.row(c.label(), "+" + c.gain() + " AP" + (c.coins().isPresent()
                    ? " · " + Format.shortNumber(c.coins().getAsDouble()) + " · " + Format.shortNumber(c.rate()) + "/AP" : "")));
        }
        String hint = choices.getFirst().hint();
        if (!hint.isEmpty()) hint(body, hint);
        if (body.isEmpty()) return Element.EMPTY;
        return Ui.card(total.isPresent() ? Ui.header("Accessories", Ui.value(total.get() + " AP"))
                : Ui.header("Accessories"), body);
    }

    static Map<Integer, SlotDecoration> marks(AccessoryAdvice advice, int page, int limit) {
        return marks(advice, page, limit, Filter.ALL);
    }

    static Map<Integer, SlotDecoration> marks(AccessoryAdvice advice, int page, int limit, Filter filter) {
        var ranked = advice.ranked(filter).stream().filter(c -> !advice.waits(c)).toList();
        if (limit == 0) return Map.of();
        var result = new HashMap<Integer, SlotDecoration>();
        for (int i = 0; i < Math.min(limit, ranked.size()); i++) {
            var pos = ranked.get(i).position();
            if (pos.page() == page) result.put(pos.slot(), SlotDecoration.text(Integer.toString(i + 1), SlotText.AQUA));
        }
        for (var c : advice.duplicates) {
            if (c.position().page() == page) result.put(c.position().slot(), SlotDecoration.text("×", TooltipLine.GRAY));
        }
        return result;
    }

    static List<TooltipLine> tooltip(AccessoryAdvice advice, SkyblockItem item) {
        if (advice == null || !(item.type().contains("ACCESSORY") || item.type().contains("HATCESSORY"))) return List.of();
        String id = item.id();
        if (advice.owned.containsKey(id)) return List.of(new TooltipLine("Already owned", TooltipLine.GRAY));
        var chains = AccessoryChains.bundled();
        if (!Collections.disjoint(chains.higher(id), advice.owned.keySet())) {
            return List.of(new TooltipLine("You own a higher tier", TooltipLine.GRAY));
        }
        int gain = item.rarity().map(r -> AccessoryPower.of(r, id).orElse(0)).orElse(0);
        if (gain == 0) return List.of();
        int current = -1;
        for (String other : chains.family(id)) {
            var lower = advice.owned.get(other);
            if (lower != null && chains.higher(other).contains(id)) {
                current = Math.max(current, lower.mp());
            }
        }
        if (current < 0) return status(advice, id, gain, "New");
        if (gain <= current) return List.of(new TooltipLine("Upgrade", TooltipLine.GRAY));
        return status(advice, id, gain - current, "Upgrade");
    }

    private static List<TooltipLine> status(AccessoryAdvice advice, String id, int gain, String label) {
        var price = advice.buy(id);
        String rate = price.isPresent() ? " · " + Format.shortNumber(price.getAsDouble() / gain) + "/AP" : "";
        return List.of(new TooltipLine(label + " · +" + gain + " AP" + rate, TooltipLine.AQUA));
    }
}
