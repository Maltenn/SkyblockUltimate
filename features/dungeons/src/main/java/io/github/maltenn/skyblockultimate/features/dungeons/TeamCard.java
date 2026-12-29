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
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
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
                .activity(SIZE, ALIVE, DEAD, LOW, TEAM_DEATHS).happening(TeamCard::needed)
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

    /** Somebody to revive or heal, or a class to fix before the start: then the card stays, for a Healer too. */
    private static boolean needed(ValueReader values) {
        if (values.get(KEY).filter(TeamCard::unfit).isPresent()) return true;
        // The map says who is dead or low, and where everybody is.
        return !values.get(TeamJobs.SHOWN).orElse(false) && (values.get(DEAD).orElse(0L) > 0 || values.get(LOW).orElse(0L) > 0);
    }

    private boolean unfit() { return !missing.isEmpty() || !doubled.isEmpty(); }

    static Element render(ValueReader values) {
        // Read so that the HUD watches them from the start: a change wakes the card for a moment.
        for (var key : List.of(SIZE, ALIVE, DEAD, LOW, TEAM_DEATHS)) values.get(key);
        boolean told = values.get(TeamJobs.SHOWN).orElse(false) && !values.get(HudWidget.EXPANDED).orElse(false);
        return values.get(KEY).filter(card -> !told || card.unfit()).map(card -> card.card(values.get(TeamSight.SEEN)
                .map(TeamSight.Seen::metres).orElse(Map.of()), values.get(TeamJobs.Cleared.KEY)
                .map(TeamJobs.Cleared::rooms).orElse(Map.of()))).orElse(Element.EMPTY);
    }

    private Element card(Map<String, Integer> metres, Map<String, Integer> cleared) {
        // Plain loops: the card is made again with every step of a teammate.
        int alive = 0, shown = 0;
        Tone tone = Tone.NEUTRAL;
        boolean roles = false, away = false, notes = false, badges = chips;
        for (Mate m : mates) {
            if (m.living()) alive++;
            if (m.state() == State.DEAD) tone = Tone.DANGER;
            else if (m.state() == State.LOW && tone != Tone.DANGER) tone = Tone.WARNING;
            if (m.self() && !showSelf) continue;
            shown++;
            boolean badge = chips && m.cls().isPresent();
            roles |= !badge || levels && m.level().isPresent();
            badges &= badge;
            away |= metres.getOrDefault(m.name(), -1) >= 0;
            notes |= noted(m) || cleared.containsKey(m.name());
        }
        var rows = new ArrayList<Element>();
        if (!missing.isEmpty()) rows.add(Ui.hint("Missing: " + missing));
        if (!doubled.isEmpty()) rows.add(Ui.hint("Twice: " + doubled));
        if (shown > 1 && (roles || away || notes)) rows.add(names(roles, badges, away, notes));
        for (int i = 0; i < mates.size(); i++) {
            Mate m = mates.get(i);
            if (m.self() && !showSelf) continue;
            rows.add(row(m, ages.get(i), metres.getOrDefault(m.name(), -1), roles, away, notes,
                    cleared.getOrDefault(m.name(), 0)));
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

    /** The class, unless the badge in front already names it, and its level. */
    private String role(Mate m) {
        String level = levels && m.level().isPresent() ? Integer.toString(m.level().getAsInt()) : "";
        if (chips && m.cls().isPresent()) return level;
        return m.cls().map(c -> c.display).orElse("Unknown") + (level.isEmpty() ? "" : " " + level);
    }

    private static Element names(boolean roles, boolean badges, boolean away, boolean notes) {
        return NAMES.computeIfAbsent((roles ? 1 : 0) | (badges ? 2 : 0) | (away ? 4 : 0) | (notes ? 8 : 0), ignored -> {
            var names = new ArrayList<String>();
            if (roles) names.add(badges ? "level" : "class");
            names.add("health");
            if (away) names.add("away");
            if (notes) names.add("");
            return Ui.columnNames(names.toArray(String[]::new));
        });
    }

    /** The names over the columns, one row for each choice of columns. */
    private static final Map<Integer, Element> NAMES = new ConcurrentHashMap<>();

    private boolean noted(Mate m) {
        return deaths && m.deaths() > 0 || m.revives() > 0 || m.ult().isPresent() && !notes(m, 0).isEmpty();
    }

    /** What only some teammates have. */
    private String notes(Mate m, int cleared) {
        if (cleared == 0 && !(deaths && m.deaths() > 0) && m.revives() == 0 && m.ult().isEmpty()) return "";
        var facts = new StringJoiner(" · ");
        if (cleared > 0) facts.add(cleared + (cleared == 1 ? " room" : " rooms"));
        if (deaths && m.deaths() > 0) facts.add(m.deaths() + (m.deaths() == 1 ? " death" : " deaths"));
        if (m.revives() > 0) facts.add(m.revives() + (m.revives() == 1 ? " revive" : " revives"));
        m.ult().filter(left -> ready(m) || left.endsWith("s"))
                .ifPresent(left -> facts.add(ready(m) ? "Ultimate ready" : "Ultimate in " + left));
        return facts.toString();
    }

    private static boolean ready(Mate m) {
        return m.ult().filter("ready"::equalsIgnoreCase).isPresent();
    }

    private Element row(Mate m, long age, int metres, boolean roles, boolean away, boolean notes, int cleared) {
        var cells = new ArrayList<Element>(4);
        if (roles) cells.add(Ui.value(role(m)));
        if (m.state() == State.DEAD) {
            cells.add(Ui.value("Dead" + (age < 0 ? "" : " " + age + "s"), Tone.DANGER));
        } else if (m.state() == State.OFFLINE) {
            cells.add(Ui.value("Offline"));
        } else if (m.health().isPresent()) {
            // The percentage says enough beside a distance; both would make the widest card of a dungeon wider.
            String amount = m.percent().isPresent() ? m.percent().getAsInt() + "%" : "";
            if (amount.isEmpty() || !away) {
                amount = ShortNumber.of(m.health().getAsLong()) + " HP" + (amount.isEmpty() ? "" : " · " + amount);
            }
            cells.add(Ui.value(amount, m.state() == State.LOW ? Tone.WARNING : Tone.NEUTRAL));
        } else {
            cells.add(Ui.value("–"));
        }
        if (away) cells.add(Ui.value(m.self() ? "you" : metres < 0 ? "–" : metres + " m"));
        if (notes) cells.add(Ui.value(notes(m, cleared), ready(m) ? Tone.SUCCESS : Tone.NEUTRAL));
        Element name = Ui.hint(m.name() + (m.self() && !away ? " (you)" : ""));
        return Ui.columns(chips ? Element.row(Ui.ROW_GAP, Ui.chip(m.cls().map(c -> c.letter).orElse("?"), Tone.ACCENT), name)
                : name, cells);
    }
}
