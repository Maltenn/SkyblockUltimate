package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;
import java.util.function.ToLongFunction;

final class FusionCard {
    private FusionCard() {}

    private static String amount(OptionalLong n) {
        return n.isPresent() ? number(n.getAsLong()) : "unknown";
    }

    private static String progress(FusionPlan.Stock s, int gain) {
        if (s.fresh().orElse(false)) return "New";
        if (s.attribute().isEmpty()) return "";
        var shard = s.attribute().get();
        if (shard.maxed()) return "Maxed · sell";
        String level = "level " + shard.level();
        if (shard.need().isEmpty()) return level;
        long remaining = shard.need().getAsInt() - s.owned().orElseThrow() - gain;
        if (remaining <= 0 && s.hunting() > 0) return level + " · needs Hunting " + s.hunting();
        return level + (remaining <= 0 ? " · ready to level" : " · need " + number(remaining) + " for next");
    }

    private static Tone status(FusionPlan.Stock s, int gain) {
        if (s.fresh().orElse(false)) return Tone.NEUTRAL;
        return s.hunting() == 0 && s.attribute().filter(a -> a.ready(s.owned().orElseThrow() + gain)).isPresent()
                ? Tone.SUCCESS : Tone.NEUTRAL;
    }

    private static Element coins(String title, long n) {
        return Ui.row(title, n < 0 ? "−" + number(-n) : number(n),
                n < 0 ? Tone.DANGER : n > 0 ? Tone.SUCCESS : Tone.NEUTRAL);
    }

    /** Said once, in the order found. A set for two or three lines costs more than looking through them. */
    private static void hint(List<String> hints, String text) {
        if (!hints.contains(text)) hints.add(text);
    }

    static Element confirm(FusionPlan plan, FusionPlan.Preview p) {
        var lines = new ArrayList<Element>();
        var hints = new ArrayList<String>(3);
        for (var i : p.inputs()) {
            var s = i.stock();
            var owned = s.owned();
            boolean shortfall = owned.orElse(Long.MAX_VALUE) < i.required();
            String text = number(i.required()) + (owned.isEmpty() ? "" : " of " + amount(owned)
                    + (shortfall ? "" : " · " + number(owned.getAsLong() - i.required()) + " left"));
            lines.add(Ui.row(s.icon().name(), text, shortfall ? Tone.DANGER : Tone.NEUTRAL));
            if (!s.age().isEmpty()) hint(hints, s.age());
            if (owned.isEmpty() && plan.noBox) hint(hints, "Open your Hunting Box to count shards");
        }
        p.output().ifPresentOrElse(s -> {
            String progress = progress(s, p.gain());
            // What you have already decides whether you want another one.
            String have = s.owned().isEmpty() ? "×" + p.gain()
                    : (p.gain() > 1 ? "×" + p.gain() + " · " : "") + amount(s.owned()) + " owned";
            lines.add(Ui.row(s.icon().name(), have + (progress.isEmpty() ? "" : " · " + progress), status(s, p.gain())));
            if (p.makes() == 0 && plan.pricing) hint(hints, "Counts one until you fuse it once");
            if (!s.age().isEmpty()) hint(hints, s.age());
        }, () -> hint(hints, "Result not read yet"));
        if (plan.noMarket) hint(hints, "No Bazaar on this profile");
        if (!p.value().missing().isEmpty()) hint(hints, "No price: " + p.value().missing());
        p.value().used().ifPresent(n -> lines.add(Ui.row("Shards used", number(n) + " coins")));
        p.value().made().ifPresent(n -> lines.add(Ui.row("Shard made", number(n) + " coins")));
        p.value().profit().ifPresent(n -> lines.add(coins("Profit", n)));
        p.repeats().ifPresent(n -> lines.add(Ui.row("Can repeat", number(n) + (n == 1 ? " time" : " times"))));
        p.all().ifPresent(n -> {
            if (!hints.isEmpty() && lines.size() == 7) {
                lines.removeLast();
                lines.add(coins("Profit from all " + amount(p.repeats()), n));
            } else lines.add(coins("Profit from all", n));
        });
        if (!hints.isEmpty()) lines.add(Ui.hint(String.join(" · ", hints)));
        return Ui.card(Ui.header("Fusion", Ui.value(p.output().map(s -> s.icon().name()).orElse(""))), lines);
    }

    private static String recipe(FusionPlan.Preview p) {
        var out = new StringBuilder(48);
        for (var i : p.inputs()) {
            if (!out.isEmpty()) out.append(" + ");
            out.append(i.required()).append(' ').append(i.stock().icon().name());
        }
        if (p.listed()) out.append(" · not tried yet");
        return out.toString();
    }

    private static Element again(FusionPlan plan, FusionPlan.Preview p) {
        var made = p.output().orElseThrow();
        String times = "×" + amount(p.repeats());
        String progress = progress(made, p.gain());
        return Ui.row(made.icon().name(), plan.pricing ? times + " · +" + amount(p.all())
                : progress.isEmpty() ? times : times + " · " + progress, Tone.SUCCESS);
    }

    /** What this shard can make now: fusions the player did, and those of the list. */
    static Element uses(FusionPlan plan, String name, List<FusionPlan.Preview> fusions) {
        var lines = new ArrayList<Element>();
        for (var p : fusions.stream().limit(3).toList()) {
            lines.add(again(plan, p));
            lines.add(Ui.hint(recipe(p)));
        }
        return Ui.card(Ui.header(name), lines);
    }

    static Element hover(FusionPlan plan, FusionPlan.Stock s) {
        var lines = new ArrayList<Element>();
        if (s.owned().isPresent()) lines.add(Ui.row("Owned", amount(s.owned())));
        String progress = progress(s, 0);
        if (!progress.isEmpty()) lines.add(Ui.chip(progress, status(s, 0)));
        if (!s.age().isEmpty()) lines.add(Ui.hint(s.age()));
        if (plan.noMarket) lines.add(Ui.hint("No Bazaar on this profile"));
        return Ui.card(Ui.header(s.icon().name(), plan.pricing && s.unit().isPresent() ? Ui.value(amount(s.unit())) : Element.EMPTY), lines);
    }

    /** The shard last made in this visit, with what the box holds now. */
    static List<Element> made(FusionPlan.Stock s, long doubled) {
        var lines = new ArrayList<Element>();
        String progress = progress(s, 0);
        lines.add(Ui.row(s.icon().name(), (s.owned().isEmpty() ? "made" : amount(s.owned()) + " owned")
                + (progress.isEmpty() || progress.equals("New") ? "" : " · " + progress), status(s, 0)));
        if (doubled > 0) lines.add(Ui.row("Pure Reptile", "×" + number(doubled), Tone.NEUTRAL));
        return lines;
    }

    /**
     * @param made lines about the shard just made, on top
     * @param known fusions that can be repeated now, best first, two lines each
     */
    static Element page(FusionPlan plan, List<Element> made, List<FusionPlan.Ingredient> items,
                        List<FusionPlan.Preview> known, boolean box, long rows) {
        var lines = new ArrayList<>(made);
        int shown = (int) Math.min(Math.min(3, known.size()), (rows + 1) / 2);
        for (var p : known.subList(0, shown)) {
            lines.add(again(plan, p));
            lines.add(Ui.hint(recipe(p)));
        }
        long limit = Math.max(0, rows - 2L * shown);
        var hints = new LinkedHashSet<String>();
        ToLongFunction<FusionPlan.Ingredient> rank = i -> box ? i.repeats().orElse(0) : i.stock().unit().orElse(-1);
        var ranked = new ArrayList<FusionPlan.Ingredient>(items.size());
        int unknown = 0;
        for (var i : items) {
            if (limit > 0 && (!box || rank.applyAsLong(i) > 0)) ranked.add(i);
            if (i.required() == 0) unknown++;
        }
        ranked.sort((a, b) -> {
            int order = Long.compare(rank.applyAsLong(b), rank.applyAsLong(a));
            return order != 0 ? order : a.stock().icon().name().compareTo(b.stock().icon().name());
        });
        for (int n = 0; n < Math.min(limit, ranked.size()); n++) {
            var i = ranked.get(n);
            var s = i.stock();
            if (box) {
                var set = plan.setValue(i);
                lines.add(Ui.row(s.icon().name(), "×" + amount(i.repeats())
                        + (set.isPresent() ? " · " + amount(set) : "")));
                if (!s.age().isEmpty()) hints.add(s.age());
            } else {
                if (!plan.pricing && !s.age().isEmpty()) hints.add(s.age());
                boolean fresh = s.fresh().orElse(false);
                String label = s.icon().name() + (fresh ? " · new" : "");
                String value = plan.pricing ? s.unit().isPresent() ? amount(s.unit()) : "No price"
                        : s.owned().isPresent() ? amount(s.owned()) + " owned" : "";
                lines.add(Ui.row(label, value, Tone.NEUTRAL));
            }
        }
        if (box && unknown > 0 && !lines.isEmpty()) hints.add(unknown + " with no known fusion cost yet");
        if (plan.noMarket) hints.add("No Bazaar on this profile");
        if (!hints.isEmpty()) lines.add(Ui.hint(String.join(" · ", hints)));
        if (lines.isEmpty()) return Element.EMPTY;
        return Ui.card(box ? Ui.header("Fusion") : Ui.header("Results", Ui.value("On this page")), lines);
    }
}
