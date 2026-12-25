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
        if (s.fresh().orElse(false)) return "new";
        if (s.attribute().isEmpty()) return "";
        var shard = s.attribute().get();
        if (shard.maxed()) return "maxed · sell";
        String level = "level " + shard.level();
        if (shard.need().isEmpty()) return level;
        long remaining = shard.need().getAsInt() - s.owned().orElseThrow() - gain;
        return level + (remaining <= 0 ? " · ready to level" : " · need " + number(remaining) + " for next");
    }

    private static Tone status(FusionPlan.Stock s, int gain) {
        if (s.fresh().orElse(false)) return Tone.INFO;
        return s.attribute().filter(a -> a.ready(s.owned().orElseThrow() + gain)).isPresent()
                ? Tone.SUCCESS : Tone.NEUTRAL;
    }

    private static Element coins(String title, long n) {
        return Ui.row(title, n < 0 ? "-" + number(-n) : number(n),
                n < 0 ? Tone.DANGER : n > 0 ? Tone.SUCCESS : Tone.NEUTRAL);
    }

    static Element confirm(FusionPlan plan, FusionPlan.Preview p) {
        var lines = new ArrayList<Element>();
        var hints = new LinkedHashSet<String>();
        for (var i : p.inputs()) {
            var s = i.stock();
            var owned = s.owned();
            boolean shortfall = owned.orElse(Long.MAX_VALUE) < i.required();
            String text = number(i.required()) + (owned.isEmpty() ? " needed" : " of " + amount(owned)
                    + (shortfall ? "" : " · " + number(owned.getAsLong() - i.required()) + " left"));
            lines.add(Ui.row(s.icon().name(), text, shortfall ? Tone.DANGER : Tone.NEUTRAL));
            if (!s.age().isEmpty()) hints.add(s.age());
            if (owned.isEmpty() && plan.noBox) hints.add("Open your Hunting Box to count shards");
        }
        p.output().ifPresentOrElse(s -> {
            String progress = progress(s, p.gain());
            // What you have already decides whether you want another one.
            String have = s.owned().isEmpty() ? "x" + p.gain()
                    : (p.gain() > 1 ? "x" + p.gain() + " · " : "") + amount(s.owned()) + " owned";
            lines.add(Ui.row(s.icon().name(), have + (progress.isEmpty() ? "" : " · " + progress), status(s, p.gain())));
            if (p.makes() == 0 && plan.pricing) hints.add("Counts one until you fuse it once");
            if (!s.age().isEmpty()) hints.add(s.age());
        }, () -> hints.add("Result not read yet"));
        if (plan.noMarket) hints.add("No Bazaar on this profile");
        if (!p.value().missing().isEmpty()) hints.add("No price: " + p.value().missing());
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
        return out.toString();
    }

    private static Element again(FusionPlan plan, FusionPlan.Preview p) {
        var made = p.output().orElseThrow();
        String times = "×" + amount(p.repeats());
        String progress = progress(made, p.gain());
        return Ui.row(made.icon().name(), plan.pricing ? times + " · +" + amount(p.all())
                : progress.isEmpty() ? times : times + " · " + progress, Tone.SUCCESS);
    }

    /** What this shard can make with fusions the player already knows. */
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
        lines.add(Ui.row("Owned", amount(s.owned())));
        String progress = progress(s, 0);
        if (!progress.isEmpty()) lines.add(Ui.chip(progress, status(s, 0)));
        if (!s.age().isEmpty()) lines.add(Ui.hint(s.age()));
        if (plan.noMarket) lines.add(Ui.hint("No Bazaar on this profile"));
        return Ui.card(Ui.header(s.icon().name(), plan.pricing ? Ui.value(s.unit().isPresent() ? amount(s.unit()) : "no price") : Element.EMPTY), lines);
    }

    /** The shard last made in this visit, with what the box holds now. */
    static List<Element> made(FusionPlan.Stock s, long doubled) {
        var lines = new ArrayList<Element>();
        String progress = progress(s, 0);
        lines.add(Ui.row(s.icon().name(), (s.owned().isEmpty() ? "made" : amount(s.owned()) + " owned")
                + (progress.isEmpty() || progress.equals("new") ? "" : " · " + progress), status(s, 0)));
        if (doubled > 0) lines.add(Ui.row("Pure Reptile", "×" + number(doubled), Tone.ACCENT));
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
                lines.add(Ui.row(label, !plan.pricing ? amount(s.owned()) + " owned"
                        : s.unit().isPresent() ? amount(s.unit()) : "no price",
                        fresh ? Tone.INFO : Tone.NEUTRAL));
            }
        }
        if (box && unknown > 0) hints.add(unknown + " with no known fusion cost yet");
        if (plan.noMarket) hints.add("No Bazaar on this profile");
        if (!hints.isEmpty()) lines.add(Ui.hint(String.join(" · ", hints)));
        if (lines.isEmpty()) return Element.EMPTY;
        return Ui.card(box ? Ui.header("Fusion") : Ui.header("Results", Ui.value("On this page")), lines);
    }
}
