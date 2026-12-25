package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Who brought supplies and fuel, had Fresh Tools, broke a pod or died in this run, and your own arrows.
 * Shown on your own screen for a moment after it.
 */
final class KuudraRecap {
    /** The card stays this long after the run, in ticks. */
    private static final int SHOWN = 400;
    /** Fresh Tools lasts longer than this. */
    private static final long SAME_FRESH = 3_000;
    private static final String YOU = "You";
    /** From the Quiver feature. */
    private static final ValueKey<Long> ARROWS = ValueKey.of("quiver.arrows", Long.class);
    private static final ValueKey<String> ARROW_TYPE = ValueKey.of("quiver.arrow_type", String.class);
    private static final ValueKey<Lines> LINES = ValueKey.of("combat.kuudra_recap", Lines.class);

    private static final class Player {
        int supplies, fuel, fresh, pods, deaths;
        long arrows, freshAt = Long.MIN_VALUE / 2;

        String text() {
            var parts = new ArrayList<String>(6);
            if (supplies > 0) parts.add(supplies + (supplies == 1 ? " supply" : " supplies"));
            if (fuel > 0) parts.add(fuel + " fuel");
            if (fresh > 0) parts.add(fresh + " fresh");
            if (pods > 0) parts.add(pods == 1 ? "pod" : pods + " pods");
            if (arrows > 0) parts.add(ShortNumber.of(arrows) + (arrows == 1 ? " arrow" : " arrows"));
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
    private final InstantSource clock;
    private boolean over;
    /** Arrows in the quiver when last read, -1 before that. */
    private long quiver = -1;
    private String kind = "";

    KuudraRecap(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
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
        context.own(chat.on(id, KuudraFreshPatterns.SELF, m -> fresh(YOU)));
        context.own(chat.on(id, KuudraFreshPatterns.PARTY, m -> fresh(m.group("player"))));
        context.own(values.observe(ARROWS, left -> arrows(left.orElse(-1L))));
        context.own(settings.onChange(KuudraOverview.RECAP, on -> {
            if (!on) clear();
        }));
    }

    private Player player(String name) {
        boolean self = party.localName().or(() -> values.get(KuudraSupplies.SELF)).filter(name::equalsIgnoreCase).isPresent();
        return players.computeIfAbsent(self ? YOU : name, ignored -> new Player());
    }

    /** Your own perk line and your call in party chat are about the same one. */
    private void fresh(String name) {
        if (over) return;
        var player = name.equals(YOU) ? players.computeIfAbsent(YOU, ignored -> new Player()) : player(name);
        long now = clock.millis();
        if (now - player.freshAt < SAME_FRESH) return;
        player.freshAt = now;
        player.fresh++;
    }

    /** Only what leaves the quiver counts, so a refill in between does not hide shots. */
    private void arrows(long left) {
        String now = values.get(ARROW_TYPE).orElse("");
        // Another kind of arrow has a count of its own.
        if (!over && now.equals(kind) && quiver > left && left >= 0) {
            players.computeIfAbsent(YOU, ignored -> new Player()).arrows += quiver - left;
        }
        quiver = left;
        kind = now;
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
                rows.add(Ui.row(line.name(), line.text(), line.name().equals(YOU) ? Tone.ACCENT : Tone.NEUTRAL));
            }
            return Ui.card(Ui.header("Who did what"), rows);
        }).orElse(Element.EMPTY);
    }
}
