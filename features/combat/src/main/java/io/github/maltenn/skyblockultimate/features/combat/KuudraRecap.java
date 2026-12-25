package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Who brought supplies and fuel, broke a pod or died in this run. Shown on your own screen for a moment after it. */
final class KuudraRecap {
    /** The card stays this long after the run, in ticks. */
    private static final int SHOWN = 400;
    private static final String YOU = "You";
    private static final ValueKey<Lines> LINES = ValueKey.of("combat.kuudra_recap", Lines.class);

    private static final class Player {
        int supplies, fuel, pods, deaths;

        String text() {
            var parts = new ArrayList<String>(4);
            if (supplies > 0) parts.add(supplies + (supplies == 1 ? " supply" : " supplies"));
            if (fuel > 0) parts.add(fuel + " fuel");
            if (pods > 0) parts.add(pods == 1 ? "pod" : pods + " pods");
            if (deaths > 0) parts.add(deaths + (deaths == 1 ? " death" : " deaths"));
            return String.join(" · ", parts);
        }
    }

    record Line(String name, String text) {}

    record Lines(List<Line> all) {}

    private final Values values;
    private final Party party;
    private final Settings settings;
    private final Scheduler scheduler;
    private final ValuePublisher<Lines> lines;
    private final Map<String, Player> players = new LinkedHashMap<>();
    private Subscription hide;
    private boolean over;

    KuudraRecap(FeatureContext context) {
        values = context.service(Values.class);
        party = context.service(Party.class);
        settings = context.service(Settings.class);
        scheduler = context.scheduler();
        lines = context.own(values.publish(LINES));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, KuudraPatterns.RECOVERED, m -> player(m.group("player")).supplies++));
        context.own(chat.on(id, KuudraPatterns.FUEL, m -> player(m.group("player")).fuel++));
        context.own(chat.on(id, KuudraPatterns.POD, m -> player(m.group("player")).pods++));
        context.own(chat.on(id, KuudraPatterns.DEATH, m -> {
            // Falling into the lava on the way out is not part of the run.
            if (!over) player(m.group("player")).deaths++;
        }));
        context.own(settings.onChange(KuudraOverview.RECAP, on -> {
            if (!on) clear();
        }));
    }

    private Player player(String name) {
        boolean self = party.localName().or(() -> values.get(KuudraSupplies.SELF)).filter(name::equalsIgnoreCase).isPresent();
        return players.computeIfAbsent(self ? YOU : name, ignored -> new Player());
    }

    void step(String step) {
        if (step.equals("pre")) {
            players.clear();
            over = false;
            clear();
        } else if (step.equals("done") && !over) {
            over = true;
            show();
        }
    }

    private void show() {
        if (!settings.get(KuudraOverview.RECAP) || players.isEmpty()) return;
        var all = new ArrayList<Line>();
        Player own = players.get(YOU);
        if (own != null) all.add(new Line(YOU, own.text()));
        players.forEach((name, player) -> {
            if (player != own) all.add(new Line(name, player.text()));
        });
        lines.set(new Lines(List.copyOf(all)));
        hide = scheduler.after(SHOWN, this::clear);
    }

    private void clear() {
        if (hide != null) hide.close();
        hide = null;
        lines.clear();
    }

    static Element content(ValueReader values) {
        return values.get(LINES).map(lines -> {
            var rows = new ArrayList<Element>();
            for (Line line : lines.all()) {
                rows.add(Ui.row(line.name(), line.text(), line.name().equals(YOU) ? Tone.SUCCESS : Tone.NEUTRAL));
            }
            return Ui.card(Ui.header("Who did what"), rows);
        }).orElse(Element.EMPTY);
    }
}
