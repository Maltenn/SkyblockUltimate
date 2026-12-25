package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Teammates.*;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Mate;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.Collectors;

record TeamCard(List<Mate> mates, List<Long> ages, String missing, String doubled,
                boolean chips, boolean levels, boolean meters, boolean showSelf, boolean deaths) {
    static final ValueKey<TeamCard> KEY = ValueKey.of("dungeon.team_card", TeamCard.class);

    static TeamCard snapshot(List<Mate> mates, TeamBook book, boolean started, Settings settings, long now) {
        boolean hints = settings.get(CLASS_HINT) && !started && !book.seenHealth();
        String missing = hints ? book.missingClasses().stream().map(c -> c.display)
                .collect(Collectors.joining(", ")) : "";
        String doubled = hints ? book.duplicateClasses().stream().map(c -> c.display + " ×" + book.count(c))
                .collect(Collectors.joining(", ")) : "";
        boolean timer = settings.get(DEATH_TIMER);
        var ages = new ArrayList<Long>(mates.size());
        for (var m : mates) {
            ages.add(timer && m.deadSince().isPresent() ? Math.max(0, now - m.deadSince().getAsLong()) / 1000 : -1L);
        }
        return new TeamCard(mates, List.copyOf(ages), missing, doubled, settings.get(CHIPS), settings.get(LEVELS),
                settings.get(METERS), settings.get(SHOW_SELF), settings.get(DEATHS));
    }

    static HudWidget widget() {
        var preview = new TeamCard(List.of(
                sample("Juniper", DungeonClass.HEALER, 42, 31200, 100, State.ALIVE),
                sample("Dusk", DungeonClass.TANK, 38, 52000, 88, State.ALIVE),
                sample("Frost_9", DungeonClass.MAGE, 45, 9100, 22, State.LOW),
                sample("Ash", DungeonClass.ARCHER, 40, 0, 0, State.DEAD)),
                List.of(-1L, -1L, -1L, 14L), "", "", true, true, false, true, true);
        return HudWidget.builder("dungeons.teammates").name("Dungeon teammates")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_LEFT, Anchor.TOP_RIGHT, -6, 0, 1f))
                .content(TeamCard::render).preview(KEY, preview)
                // Not the card itself: health moves all run long and a teammate walking about is no reason to show it.
                .activity(SIZE, ALIVE, DEAD, LOW, TEAM_DEATHS, MISSING_CLASSES, MY_CLASS).happening(TeamCard::needed)
                .preview(TeamSight.SEEN, new TeamSight.Seen(Map.of("Dusk", 9, "Frost_9", 23)))
                .preview(SIZE, 4L).preview(ALIVE, 3L).preview(DEAD, 1L).preview(LOW, 1L)
                .preview(LOWEST, "Frost_9").preview(LOWEST_PERCENT, 22L).preview(TEAM_DEATHS, 1L)
                .preview(MISSING_CLASSES, "berserk").preview(MY_CLASS, "healer").build();
    }

    private static Mate sample(String name, DungeonClass cls, int level, long hp, int percent, State state) {
        boolean dead = state == State.DEAD;
        return new Mate(name, Optional.of(cls), OptionalInt.of(level), cls == DungeonClass.HEALER, state,
                dead ? OptionalLong.empty() : OptionalLong.of(hp), OptionalLong.empty(),
                dead ? OptionalInt.empty() : OptionalInt.of(percent), dead ? OptionalLong.of(0) : OptionalLong.empty(),
                dead ? 1 : 0, 0, Optional.empty(), OptionalInt.empty());
    }

    /** Somebody to revive or heal, a class to fix before the start, or the player heals: then the card stays. */
    private static boolean needed(ValueReader values) {
        return values.get(KEY).filter(card -> !card.missing.isEmpty() || !card.doubled.isEmpty()).isPresent()
                || values.get(DEAD).orElse(0L) > 0 || values.get(LOW).orElse(0L) > 0
                || values.get(MY_CLASS).orElse("").equals(DungeonClass.HEALER.id);
    }

    static Element render(ValueReader values) {
        // Read so that the HUD watches them from the start: a change wakes the card for a moment.
        for (var key : List.of(SIZE, ALIVE, DEAD, LOW, TEAM_DEATHS)) values.get(key);
        values.get(MISSING_CLASSES);
        values.get(MY_CLASS);
        return values.get(KEY).map(card -> card.card(values.get(TeamSight.SEEN)
                .map(TeamSight.Seen::metres).orElse(Map.of()))).orElse(Element.EMPTY);
    }

    private Element card(Map<String, Integer> metres) {
        long alive = mates.stream().filter(Mate::living).count();
        Tone tone = mates.stream().anyMatch(m -> m.state() == State.DEAD) ? Tone.DANGER
                : mates.stream().anyMatch(m -> m.state() == State.LOW) ? Tone.WARNING : Tone.NEUTRAL;
        var rows = new ArrayList<Element>();
        if (!missing.isEmpty()) rows.add(Ui.hint("Missing: " + missing));
        if (!doubled.isEmpty()) rows.add(Ui.hint("Twice: " + doubled));
        for (int i = 0; i < mates.size(); i++) {
            Mate m = mates.get(i);
            if (m.self() && !showSelf) continue;
            rows.add(row(m, ages.get(i), metres.getOrDefault(m.name(), -1)));
            if (meters && m.living() && m.percent().isPresent()) {
                rows.add(Ui.meter(m.percent().getAsInt() / 100f, m.state() == State.LOW ? Tone.WARNING : Tone.ACCENT));
            }
        }
        return Ui.card(Ui.header("Team", Ui.value(alive + "/" + mates.size() + " alive", tone)), rows);
    }

    /** The facts of a row, without the separator in front of the first. */
    static Span[] joined(List<Span> facts) {
        if (facts.isEmpty()) return new Span[] {Span.of("")};
        Span first = facts.getFirst();
        facts.set(0, Span.of(first.text().substring(" · ".length()), first.color()));
        return facts.toArray(Span[]::new);
    }

    private Element row(Mate m, long age, int metres) {
        var spans = new ArrayList<Span>();
        // The badge in front already names the class.
        boolean badge = chips && m.cls().isPresent();
        String role = badge ? "" : m.cls().map(c -> c.display).orElse("Class unknown");
        if (levels && m.level().isPresent()) role += (badge ? "Lv " : " ") + m.level().getAsInt();
        if (!role.isEmpty()) spans.add(Span.of(" · " + role, Tone.NEUTRAL.text()));
        if (m.state() == State.DEAD) {
            spans.add(Span.of(" · Dead" + (age < 0 ? "" : " " + age + "s"), Tone.DANGER.text()));
        } else if (m.state() == State.OFFLINE) {
            spans.add(Span.of(" · Offline", Tone.NEUTRAL.text()));
        } else if (m.health().isPresent()) {
            long hp = m.health().getAsLong();
            String amount = ShortNumber.of(hp);
            amount += " HP";
            // The percentage says enough beside a distance; both would make the widest card of a dungeon wider.
            if (m.percent().isPresent()) amount = (metres < 0 ? amount + " · " : "") + m.percent().getAsInt() + "%" + (metres < 0 ? "" : " HP");
            spans.add(Span.of(" · " + amount, (m.state() == State.LOW ? Tone.WARNING : Tone.NEUTRAL).text()));
        }
        if (metres >= 0) spans.add(Span.of(" · " + metres + " m", Tone.NEUTRAL.text()));
        if (deaths && m.deaths() > 0) spans.add(Span.of(" · " + m.deaths() + (m.deaths() == 1 ? " death" : " deaths"), Tone.NEUTRAL.text()));
        if (m.revives() > 0) spans.add(Span.of(" · " + m.revives() + (m.revives() == 1 ? " revive" : " revives"), Tone.NEUTRAL.text()));
        if (m.ult().filter("ready"::equalsIgnoreCase).isPresent()) spans.add(Span.of(" · Ultimate ready", Tone.SUCCESS.text()));
        m.ult().filter(left -> left.endsWith("s")).ifPresent(left -> spans.add(Span.of(" · Ultimate in " + left, Tone.NEUTRAL.text())));
        if (m.self()) spans.add(Span.of(" · you", Tone.NEUTRAL.text()));
        Element row = Ui.row(m.name(), joined(spans));
        return chips ? Element.row(Ui.ROW_GAP, Ui.chip(m.cls().map(c -> c.letter).orElse("?"), Tone.ACCENT), row) : row;
    }
}
