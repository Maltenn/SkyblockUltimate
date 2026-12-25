package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.pack.Pack;
import io.github.maltenn.skyblockultimate.core.pack.PackPlan;
import io.github.maltenn.skyblockultimate.core.studio.ShareFacts.Fact;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/** What a pack holds and changes, part by part, in words a player reads before adding it. Nothing is left out. */
final class PackFacts {
    private PackFacts() {
    }

    /** What adding it changes here. */
    static List<Fact> of(PackPlan plan, Pack.Part part, String look, Names names) {
        var out = new ArrayList<Fact>();
        switch (part) {
            case SETTINGS -> {
                switches(out, "Turns off", plan, false);
                switches(out, "Turns on", plan, true);
                for (var value : plan.values()) {
                    if (!value.toggle()) out.add(new Fact(value.feature(), value.name() + ": " + text(value.from()) + " to " + text(value.to()), false));
                }
            }
            case LOOK -> plan.look().ifPresent(code -> out.add(new Fact("Look", look + ". Yours stays in /sbu style", false)));
            case HUD -> plan.hud().ifPresent(hud -> {
                out.add(new Fact("Cards", hud.base().size() + " with a place of their own", false));
                var hides = new HashSet<Id>();
                hud.base().forEach((id, w) -> {
                    if (w.hidden()) hides.add(id);
                });
                hud.overrides().values().forEach(layer -> layer.forEach((id, w) -> {
                    if (w.hidden()) hides.add(id);
                }));
                int hidden = hides.size();
                if (hidden > 0) out.add(new Fact("Hides", hidden + (hidden == 1 ? " card" : " cards"), true));
                if (!hud.overrides().isEmpty()) out.add(new Fact("Islands", hud.overrides().size() + " with other places", false));
                out.add(new Fact("Size", Math.round(hud.hudScale() * 100) + "%", false));
            });
            case WIDGETS -> plan.widgets().forEach(w -> {
                out.add(new Fact("Widget", w.widget().title() + (w.replaces() ? ", in place of yours" : ""), w.replaces()));
                ShareFacts.of(w.widget(), names).forEach(out::add);
                if (w.widget().lines().size() <= 4) {
                    for (int i = 0; i < w.widget().lines().size(); i++) out.add(new Fact("Line " + (i + 1), w.widget().lines().get(i).source(), false));
                }
            });
            case RULES -> plan.rules().forEach(r -> {
                out.add(new Fact("Rule", r.rule().name() + (r.rule().enabled() ? "" : ", off") + (r.replaces() ? ", in place of yours" : ""),
                        r.replaces()));
                out.addAll(ShareFacts.of(r.rule(), names));
            });
            case PLACES -> plan.moves().forEach((island, moves) -> {
                String here = island.replace('_', ' ');
                if (!moves.added().isEmpty()) out.add(new Fact(here, String.join(", ", moves.added()), false));
                if (!moves.replaced().isEmpty()) out.add(new Fact(here, "In place of yours: " + String.join(", ", moves.replaced()), true));
                if (!moves.gone().isEmpty()) out.add(new Fact(here, "Yours go: " + String.join(", ", moves.gone()), true));
            });
        }
        return out;
    }

    private static void switches(List<Fact> out, String label, PackPlan plan, boolean on) {
        String all = plan.values().stream().filter(v -> v.toggle() && v.to().equals(on)).map(PackPlan.Value::feature)
                .collect(Collectors.joining(", "));
        if (!all.isEmpty()) out.add(new Fact(label, all, !on));
    }

    /** What the player gives away. */
    static List<Fact> of(Pack pack, Pack.Part part, String look) {
        var out = new ArrayList<Fact>();
        switch (part) {
            case SETTINGS -> out.add(new Fact("Settings", pack.settings().size() + " you changed. Not your texts, keys or online settings", false));
            case LOOK -> out.add(new Fact("Look", look, false));
            case HUD -> out.add(new Fact("Cards", pack.size(part) + " with a place of their own", false));
            // Their text is the player's own, so what a friend will read stands here.
            case WIDGETS -> pack.widgets().forEach(w -> out.add(new Fact("Widget", w.title() + ": "
                    + w.lines().stream().map(Template::source).collect(Collectors.joining(" / ")), false)));
            case RULES -> pack.rules().forEach(r -> out.add(new Fact("Rule", r.describe(), false)));
            case PLACES -> pack.places().forEach((island, points) -> out.add(places(island, points)));
        }
        return out;
    }

    private static Fact places(String island, List<Waypoint> points) {
        return new Fact(island.replace('_', ' '), points.stream().map(Waypoint::name).collect(Collectors.joining(", ")), false);
    }

    private static String text(Object value) {
        return value instanceof Boolean on ? on ? "On" : "Off" : value.toString().isEmpty() ? "None" : value.toString().replace('_', ' ');
    }
}
