package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearPatterns.*;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/**
 * Permanent Magic Find and Tracking that no gear slot shows: skills, pets, perks, accessories. The Flat Bonuses pages
 * say what the player has. What a page never said is unknown, not missing.
 */
final class DianaSources {
    record Source(String stat, String id, String name, List<String> match, double full, String price, String how) {
        String key() { return stat + "/" + id; }
        boolean perk() { return match.getFirst().startsWith("perk/"); }
        /** Costs nothing at all, as our own hint says. Without a price is not the same: a skill level costs time. */
        boolean free() { return how.startsWith("free"); }
    }

    /** One source below its full amount. The price is for the whole item, so only when nothing of it is there. */
    record Step(Source source, double have, Long cost) {
        double missing() { return source.full() - have; }

        double perPoint() { return cost == null ? Double.POSITIVE_INFINITY : cost / missing(); }

        Element row() {
            String way = cost != null ? DianaCrownCard.compact(cost) : have > 0 || source.price().isEmpty() ? source.how() : "";
            return Ui.row(source.name(), "+" + DianaGearCard.number(missing()) + (way.isEmpty() ? "" : " · " + way), Tone.ACCENT);
        }
    }

    static final List<Source> ALL = load();
    static final int ROWS = 8;
    private static final String ATTRIBUTE = "MAGIC_FIND_ATTRIBUTE";
    private static final String LABEL = "sources1";
    /** Amount by {@link Source#key()}, 0 when the page was read without it. No entry: never read. */
    private final Map<String, Double> have = new TreeMap<>();
    /** The pages of one stat so far. Every page has to be seen before anything is called missing. */
    private final Map<Integer, Map<String, Double>> pages = new HashMap<>();
    private String reading = "";

    void closed() {
        pages.clear();
        reading = "";
    }

    /** Whether this says something new. Not to be asked in the Rift, which has its own stats. */
    boolean read(Menu menu, Map<String, Double> facts) {
        boolean changed = false;
        for (var source : ALL) {
            if (!source.perk()) continue;
            Double level = facts.get(source.match().getFirst());
            var perk = DianaGearTable.DATA.get(source.id()).getFirst();
            if (level != null) changed |= put(source, source.full() * level / Character.digit(perk.per().charAt(0), 10));
        }
        var title = LineMatch.of(TITLE, menu.title());
        if (title == null) return changed;
        String stat = title.group(1);
        int page = 1, total = 1;
        if (menu.title().startsWith("(")) {
            String[] part = menu.title().substring(1, menu.title().indexOf(')')).split("/");
            page = Integer.parseInt(part[0]);
            total = Integer.parseInt(part[1]);
        }
        // The last row arrives last. A page cut short says nothing about what is missing.
        if (menu.items().stream().noneMatch(i -> i.slot() >= menu.slots() - 9 && !i.name().isBlank())) return changed;
        var found = new HashMap<String, Double>();
        for (var item : menu.items()) for (String line : item.lore()) {
            if (MORE.compiled().matcher(line).matches()) return changed;
            var value = FLAT.compiled().matcher(line);
            var part = PART.compiled().matcher(line);
            // Two sources are both called "Magic Find": the category tells them apart, on either layout.
            if (value.matches()) found.put(item.name() + "/" + item.lore().getFirst().strip(), number(value.group("amount")));
            else if (part.matches()) found.put(part.group("name") + "/" + item.name(), number(part.group("amount")));
        }
        if (found.isEmpty()) return changed;
        String layout = stat + "/" + total;
        if (!layout.equals(reading) || page == 1 && pages.containsKey(1) && !found.equals(pages.get(1))) pages.clear();
        reading = layout;
        pages.put(page, found);
        if (pages.size() < total) return changed;
        for (var source : ALL) {
            if (source.perk() || !source.stat().equals(stat)) continue;
            double amount = 0;
            for (var seen : pages.values()) for (var entry : seen.entrySet())
                if (source.match().stream().anyMatch(entry.getKey()::contains)) amount += entry.getValue();
            changed |= put(source, amount);
        }
        return changed;
    }

    private boolean put(Source source, double amount) {
        return !Objects.equals(have.put(source.key(), amount), amount);
    }

    private static double number(String text) { return Double.parseDouble(text.replace(",", "")); }

    /** What is below its full amount, the most first. */
    List<Step> steps(String stat, Set<String> hide, Function<String, Optional<CraftQuote>> quotes) {
        return ALL.stream().filter(s -> s.stat().equals(stat) && !hide.contains(s.id()) && have.containsKey(s.key()))
                .filter(s -> s.full() - have.get(s.key()) > .01)
                .map(s -> new Step(s, have.get(s.key()), have.get(s.key()) > 0 || s.price().isEmpty() ? null
                        : quotes.apply(s.price()).map(CraftQuote::unitCost).filter(c -> Double.isFinite(c) && c > 0)
                                .map(Math::round).orElse(null)))
                .sorted(Comparator.comparingDouble((Step s) -> -s.missing())).toList();
    }

    /** Whether the page of this stat was read in full. */
    boolean known(String stat) {
        return ALL.stream().anyMatch(s -> s.stat().equals(stat) && !s.perk() && have.containsKey(s.key()));
    }

    /** The line on the gear panel: where to look, or how much is left. */
    String hint(Set<String> hide) {
        var parts = new ArrayList<String>();
        for (String stat : List.of("Magic Find", "Tracking")) {
            if (!known(stat)) return "Other sources: open " + stat + " ➜ Flat Bonuses";
            // The attribute stands in the gear panel's own list already.
            double left = steps(stat, hide, id -> Optional.empty()).stream()
                    .filter(s -> !s.source().id().equals(ATTRIBUTE)).mapToDouble(Step::missing).sum();
            if (left > .01) parts.add("+" + DianaGearCard.number(Math.round(left * 10) / 10d) + " " + stat);
        }
        return parts.isEmpty() ? "" : "Not from gear: " + String.join(", ", parts) + " left";
    }

    /** The card beside one stat's own page. Empty when nothing is missing or the page was not read in full. */
    Element panel(Menu menu, Set<String> hide, Function<String, Optional<CraftQuote>> quotes) {
        var title = LineMatch.of(TITLE, menu.title());
        if (title == null || !known(title.group(1))) return Element.EMPTY;
        String stat = title.group(1);
        var steps = steps(stat, hide, quotes);
        var rows = new ArrayList<Element>();
        for (var step : steps.stream().limit(ROWS).toList()) rows.add(step.row());
        if (steps.size() > ROWS) rows.add(Ui.hint("+" + (steps.size() - ROWS) + " more"));
        for (var source : ALL) if (source.perk() && source.stat().equals(stat) && !hide.contains(source.id())
                && !have.containsKey(source.key())) rows.add(Ui.hint(source.name() + "? Open Tasks ➜ Event"));
        return card(stat, rows);
    }

    /** Without Diana: only Magic Find, without her own perks. What is free first, then the fewest coins for a point. */
    Element anyDay(Menu menu, Set<String> hide, Function<String, Optional<CraftQuote>> quotes) {
        var title = LineMatch.of(TITLE, menu.title());
        if (title == null || !title.group(1).equals("Magic Find") || !known("Magic Find")) return Element.EMPTY;
        var steps = steps("Magic Find", hide, quotes).stream().filter(step -> !step.source().perk())
                .sorted(Comparator.comparing((Step step) -> !step.source().free()).thenComparingDouble(Step::perPoint)).toList();
        var rows = new ArrayList<Element>();
        for (var step : steps.stream().limit(ROWS).toList()) rows.add(step.row());
        if (steps.size() > ROWS) rows.add(Ui.hint("+" + (steps.size() - ROWS) + " more"));
        return card("Magic Find", rows);
    }

    private static Element card(String stat, List<Element> rows) {
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header(stat, Ui.chip("Still missing", Tone.ACCENT)), rows);
    }

    void save(Tracker tracker) {
        if (have.isEmpty()) return;
        var text = new StringJoiner(",");
        have.forEach((key, amount) -> text.add(key + ":" + amount));
        tracker.setLabel(LABEL, text.toString());
    }

    static DianaSources load(Tracker tracker) {
        var sources = new DianaSources();
        tracker.label(LABEL).ifPresent(text -> {
            for (String part : text.split(",")) {
                int colon = part.indexOf(':');
                try {
                    double amount = colon < 0 ? -1 : Double.parseDouble(part.substring(colon + 1));
                    if (amount >= 0 && amount < 1000 && ALL.stream().anyMatch(s -> s.key().equals(part.substring(0, colon))))
                        sources.have.put(part.substring(0, colon), amount);
                } catch (NumberFormatException ignored) {
                    // The next look at the page repairs it.
                }
            }
        });
        return sources;
    }

    private static List<Source> load() {
        try (var in = DianaSources.class.getResourceAsStream("/data/world/diana_sources.csv")) {
            return new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.startsWith("#")).skip(1).map(line -> line.split(",", -1))
                    .map(f -> new Source(f[0], f[1], f[2], List.of(f[3].split("\\|")), Double.parseDouble(f[4]), f[5], f[6]))
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
