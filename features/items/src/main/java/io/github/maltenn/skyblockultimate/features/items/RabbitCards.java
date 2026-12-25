package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;
import static io.github.maltenn.skyblockultimate.features.items.HoppityRabbits.*;

final class RabbitCards {
    private RabbitCards() {}

    private static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    static Optional<SlotDecoration> mark(MenuItem item, Menu menu, HitmanState state, boolean highlight, boolean text) {
        if (menu.type().equals("chocolate_factory")) {
            if (text && state != null && state.purchased() > 0 && state.eggs() >= 0
                    && RabbitPatterns.HITMAN_TITLE.compiled().matcher(item.name().strip()).matches()) {
                long eggs = state.eggsNow();
                String label = eggs + (state.purchased() == state.max() ? "" : "/" + state.purchased());
                return Optional.of(SlotDecoration.text(label, eggs == state.purchased() ? SlotText.GOLD : SlotText.WHITE));
            }
            if (highlight) {
                var seen = StrayWatch.stray(item);
                if (seen != null) return tint(seen.golden() ? SlotText.GOLD : SlotText.GREEN);
            }
        } else if (highlight && ItemMatches.matches(RabbitPatterns.MILESTONE_TITLE, menu.title(), "Milestones")
                && MilestoneBook.goal(item).filter(MilestoneBook.Goal::claimable).isPresent()) {
            return tint(SlotText.GREEN);
        }
        return Optional.empty();
    }

    private static Optional<SlotDecoration> tint(int rgb) {
        return Optional.of(SlotDecoration.highlight((96 << 24) | rgb));
    }

    private static Element card(String title, List<Element> lines) {
        return lines.isEmpty() ? Element.EMPTY : Ui.card(Ui.header(title), lines);
    }

    private static void eggs(ValueReader r, List<Element> lines) {
        r.get(EGGS).ifPresent(n -> lines.add(Ui.row("Hitman", n + " to claim"
                + r.get(OPEN).map(o -> " · " + o + (o == 1 ? " free slot" : " free slots")).orElse(""), Tone.NEUTRAL)));
    }

    static Element hud(ValueReader r) {
        var lines = new ArrayList<Element>();
        eggs(r, lines);
        r.get(ALL_SLOTS).ifPresent(s -> lines.add(Ui.row("Slots ready in", time(s), Tone.INFO)));
        r.get(ETA).ifPresent(s -> lines.add(Ui.row("Milestone in", time(s), Tone.ACCENT)));
        return card("Hoppity", lines);
    }

    private static Element waitRow(long seconds) {
        return Ui.row("Next stray within", seconds < 10 ? "0:0" + seconds : "0:" + seconds, Tone.INFO);
    }

    static Element waitOnly(ValueReader r) {
        return r.get(WAIT).map(s -> card("Hoppity", List.of(waitRow(s)))).orElse(Element.EMPTY);
    }

    static Element factory(ValueReader r, Tracker tracker) {
        var lines = new ArrayList<Element>();
        r.get(WAIT).ifPresent(s -> lines.add(waitRow(s)));
        long caught = r.get(STRAYS).orElse(0L);
        long escaped = r.get(ESCAPED).orElse(0L);
        if (caught + escaped > 0) lines.add(Ui.row("Strays", caught + " · " + escaped + " missed", Tone.NEUTRAL));
        r.get(CHOCOLATE).filter(n -> n > 0).ifPresent(n -> lines.add(Ui.row("From strays", Format.shortNumber(n) + " chocolate"
                + r.get(SECONDS).filter(s -> s > 0).map(s -> " · " + time(s) + " of production").orElse(""), Tone.SUCCESS)));
        String kinds = tracker.sessionCounters().stream().filter(k -> k.startsWith("golden_")).sorted()
                .map(k -> k.substring(7).replace('_', ' ') + " " + (long) tracker.session(k))
                .collect(Collectors.joining(" · "));
        if (!kinds.isEmpty()) lines.add(Ui.row("Golden", kinds, Tone.ACCENT));
        eggs(r, lines);
        r.get(NEXT_SLOT).ifPresent(s -> lines.add(Ui.row("Next slot", time(s), Tone.INFO)));
        r.get(NEXT).ifPresent(n -> lines.add(Ui.row("Next milestone", Format.shortNumber(n) + " chocolate"
                + r.get(ETA).map(s -> " · " + time(s)).orElse(""), Tone.ACCENT)));
        return card("Hoppity", lines);
    }

    static Element hitman(HitmanState state) {
        if (state == null || state.purchased() >= 0 && state.purchased() == state.max()) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        if (state.purchased() >= 0) lines.add(Ui.row("Slots", state.purchased() + "/" + state.max(), Tone.NEUTRAL));
        if (!state.slotCosts().isEmpty()) {
            lines.add(Ui.row("Next slot costs", Format.coins(state.nextCost()) + " coins", Tone.INFO));
            lines.add(Ui.row("All slots cost", Format.coins(state.costLeft()) + " coins", Tone.ACCENT));
        }
        return card("Rabbit Hitman", lines);
    }
}
